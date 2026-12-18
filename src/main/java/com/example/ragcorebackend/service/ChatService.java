package com.example.ragcorebackend.service;

import com.example.ragcorebackend.dto.AskRequest;
import com.example.ragcorebackend.dto.AskResponse;
import com.example.ragcorebackend.mapper.ChatMessageMapper;
import com.example.ragcorebackend.model.ChatMessageEntity;
import com.example.ragcorebackend.model.RepositoryEntity;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
public class ChatService {

    private static final Logger log = LoggerFactory.getLogger(ChatService.class);

    private final RepoService repoService;
    private final RateLimitService rateLimitService;
    private final RestClient aiRestClient;
    private final ChatMessageMapper chatMessageMapper;
    private final ObjectMapper objectMapper;

    public ChatService(
            RepoService repoService,
            RateLimitService rateLimitService,
            RestClient aiRestClient,
            ChatMessageMapper chatMessageMapper,
            ObjectMapper objectMapper) {
        this.repoService = repoService;
        this.rateLimitService = rateLimitService;
        this.aiRestClient = aiRestClient;
        this.chatMessageMapper = chatMessageMapper;
        this.objectMapper = objectMapper;
    }

    public AskResponse askQuestion(String repoId, Long userId, AskRequest req) {
        // 1. Cross-tenant ownership check (throws 404 if not owned by this user)
        RepositoryEntity repo = repoService.getOwnedRepo(repoId, userId);

        // 2. Ensure repo indexing is complete before charging quota or calling FastAPI
        if (!"READY".equalsIgnoreCase(repo.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Repository is not ready for Q&A yet. Current status: " + repo.getStatus()
            );
        }

        // 3. Enforce Redis daily rate limit (throws 429 if exceeded)
        long remainingQuota = rateLimitService.consumeAskQuota(userId);

        // 4. Call internal Python FastAPI microservice (with X-API-Key header)
        String cleanQuestion = req.question().trim();
        JsonNode aiResponse = callFastApiAsk(repoId, cleanQuestion);

        String answer = aiResponse.path("answer").asText("No answer returned by AI service.");
        JsonNode sourcesNode = aiResponse.has("sources") && !aiResponse.get("sources").isNull()
                ? aiResponse.get("sources")
                : objectMapper.createArrayNode();
        boolean cached = aiResponse.path("cached").asBoolean(
                aiResponse.path("cache_hit").asBoolean(false)
        );

        // 5. Persist Q&A + citations in core_db.chat_messages
        ChatMessageEntity entity = new ChatMessageEntity();
        entity.setRepoId(repoId);
        entity.setUserId(userId);
        entity.setQuestion(cleanQuestion);
        entity.setAnswer(answer);
        entity.setSourcesJson(sourcesNode.toString());
        entity.setCached(cached);

        chatMessageMapper.insertMessage(entity);

        return new AskResponse(
                entity.getId(),
                repoId,
                cleanQuestion,
                answer,
                sourcesNode,
                cached,
                remainingQuota,
                LocalDateTime.now()
        );
    }

    public List<AskResponse> getChatHistory(String repoId, Long userId) {
        // Ownership check first
        repoService.getOwnedRepo(repoId, userId);

        return chatMessageMapper.findByRepoIdAndUserId(repoId, userId)
                .stream()
                .map(msg -> new AskResponse(
                        msg.getId(),
                        msg.getRepoId(),
                        msg.getQuestion(),
                        msg.getAnswer(),
                        parseSourcesSafe(msg.getSourcesJson()),
                        msg.isCached(),
                        null,
                        msg.getCreatedAt()
                ))
                .toList();
    }

    private JsonNode callFastApiAsk(String repoId, String question) {
        try {
            String rawJson = aiRestClient.post()
                    .uri("/ask")
                    .body(Map.of(
                            "repo_id", repoId,
                            "question", question
                    ))
                    .retrieve()
                    .body(String.class);

            if (rawJson == null || rawJson.isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Empty response from AI service");
            }
            return objectMapper.readTree(rawJson);
        } catch (RestClientResponseException ex) {
            log.error("[AI RestClient] FastAPI returned {}: {}", ex.getStatusCode(), ex.getResponseBodyAsString());
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "AI service error (" + ex.getStatusCode().value() + "): " + ex.getResponseBodyAsString()
            );
        } catch (RestClientException ex) {
            log.error("[AI RestClient] Failed to reach FastAPI service", ex);
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "AI service is unreachable: " + ex.getMessage()
            );
        } catch (Exception ex) {
            log.error("[AI RestClient] Failed to parse AI service response", ex);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Invalid JSON from AI service");
        }
    }

    private JsonNode parseSourcesSafe(String sourcesJson) {
        try {
            if (sourcesJson == null || sourcesJson.isBlank()) {
                return objectMapper.createArrayNode();
            }
            return objectMapper.readTree(sourcesJson);
        } catch (Exception ex) {
            return objectMapper.createArrayNode();
        }
    }
}