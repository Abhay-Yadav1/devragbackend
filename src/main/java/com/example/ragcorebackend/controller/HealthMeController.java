package com.example.ragcorebackend.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class HealthMeController {

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "ok", "service", "rag-core-backend");
    }

    @GetMapping("/me")
    public Map<String, Object> currentUser(@AuthenticationPrincipal Jwt jwt) {
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("subject", jwt.getSubject());
        info.put("userId", jwt.getClaim("user_id"));
        info.put("fullName", jwt.getClaim("full_name"));
        info.put("roles", jwt.getClaim("roles"));
        info.put("scopes", jwt.getClaim("scope"));
        return info;
    }
}