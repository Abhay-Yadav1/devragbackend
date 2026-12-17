package com.example.ragcorebackend.service;

import com.example.ragcorebackend.mapper.RepositoryMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class RepoKafkaService {

    private static final Logger log = LoggerFactory.getLogger(RepoKafkaService.class);

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final RepositoryMapper repositoryMapper;

    @Value("${app.kafka.ingest-request-topic}")
    private String requestTopic;

    public RepoKafkaService(
            KafkaTemplate<String, String> kafkaTemplate,
            ObjectMapper objectMapper,
            RepositoryMapper repositoryMapper) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.repositoryMapper = repositoryMapper;
    }

    /**
     * Spring Boot -> Kafka (`repo.ingest.requested`) -> Python Worker.
     * Key = repoId bhejne se ek hi repo ke saare events same partition mein ordered rehte hain.
     */
    public void publishIngestRequest(String repoId, String repoUrl) {
        try {
            String payload = objectMapper.writeValueAsString(Map.of(
                    "repo_id", repoId,
                    "repo_url", repoUrl
            ));
            kafkaTemplate.send(requestTopic, repoId, payload);
            log.info("[Kafka Producer] Sent ingest request for repoId={} to topic={}", repoId, requestTopic);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to publish Kafka ingest event", ex);
        }
    }

    /**
     * Python Worker -> Kafka (`repo.ingest.status`) -> Spring Boot -> MySQL `core_db.repositories`.
     */
    @KafkaListener(
            topics = "${app.kafka.ingest-status-topic}",
            groupId = "${spring.kafka.consumer.group-id}"
    )
    public void onIngestStatusUpdate(String rawJson) {
        try {
            JsonNode node = objectMapper.readTree(rawJson);
            String repoId = node.path("repo_id").asText("");
            String status = node.path("status").asText("FAILED");
            int filesIndexed = node.path("files_indexed").asInt(0);
            int chunksIndexed = node.path("chunks_indexed").asInt(0);
            String errorMsg = node.hasNonNull("error") ? node.get("error").asText() : null;

            if (repoId.isBlank()) {
                log.warn("[Kafka Consumer] Ignoring status event with empty repo_id: {}", rawJson);
                return;
            }

            repositoryMapper.updateIngestionStatus(repoId, status, filesIndexed, chunksIndexed, errorMsg);
            log.info("[Kafka Consumer] Updated repoId={} -> status={}, files={}, chunks={}",
                    repoId, status, filesIndexed, chunksIndexed);
        } catch (Exception ex) {
            log.error("[Kafka Consumer] Failed to process status message: {}", rawJson, ex);
        }
    }
}