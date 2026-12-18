package com.example.ragcorebackend.controller;

import com.example.ragcorebackend.dto.AskRequest;
import com.example.ragcorebackend.dto.AskResponse;
import com.example.ragcorebackend.security.JwtUserExtractor;
import com.example.ragcorebackend.service.ChatService;
import com.example.ragcorebackend.service.RateLimitService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class ChatController {

    private final ChatService chatService;
    private final RateLimitService rateLimitService;
    private final JwtUserExtractor jwtUserExtractor;

    public ChatController(
            ChatService chatService,
            RateLimitService rateLimitService,
            JwtUserExtractor jwtUserExtractor) {
        this.chatService = chatService;
        this.rateLimitService = rateLimitService;
        this.jwtUserExtractor = jwtUserExtractor;
    }

    @PostMapping("/repos/{repoId}/ask")
    public AskResponse askRepo(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable String repoId,
            @Valid @RequestBody AskRequest req) {
        Long userId = jwtUserExtractor.requireUserId(jwt);
        return chatService.askQuestion(repoId, userId, req);
    }

    @GetMapping("/repos/{repoId}/messages")
    public List<AskResponse> getMessages(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable String repoId) {
        Long userId = jwtUserExtractor.requireUserId(jwt);
        return chatService.getChatHistory(repoId, userId);
    }

    @GetMapping("/quota")
    public Map<String, Object> getQuota(@AuthenticationPrincipal Jwt jwt) {
        Long userId = jwtUserExtractor.requireUserId(jwt);
        return rateLimitService.getQuotaStatus(userId);
    }
}