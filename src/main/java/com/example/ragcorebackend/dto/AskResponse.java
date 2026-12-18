package com.example.ragcorebackend.dto;

import com.fasterxml.jackson.databind.JsonNode;

import java.time.LocalDateTime;

public record AskResponse(
        Long messageId,
        String repoId,
        String question,
        String answer,
        JsonNode sources,
        boolean cached,
        Long remainingQuota,
        LocalDateTime createdAt
) {}