package com.example.ragcorebackend.controller;

import com.example.ragcorebackend.dto.CreateRepoRequest;
import com.example.ragcorebackend.model.RepositoryEntity;
import com.example.ragcorebackend.security.JwtUserExtractor;
import com.example.ragcorebackend.service.RepoService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/repos")
public class RepoController {

    private final RepoService repoService;
    private final JwtUserExtractor jwtUserExtractor;

    public RepoController(RepoService repoService, JwtUserExtractor jwtUserExtractor) {
        this.repoService = repoService;
        this.jwtUserExtractor = jwtUserExtractor;
    }

    /**
     * 202 Accepted: Async ingestion Kafka par trigger ho chuki hai; background worker status READY karega.
     */
    
    @PostMapping
    public ResponseEntity<RepositoryEntity> createRepo(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateRepoRequest req) {
        Long userId = jwtUserExtractor.requireUserId(jwt);
        RepositoryEntity created = repoService.registerAndTriggerIndexing(userId, req);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(created);
    }


    @GetMapping
    public List<RepositoryEntity> listRepos(@AuthenticationPrincipal Jwt jwt) {
        Long userId = jwtUserExtractor.requireUserId(jwt);
        return repoService.listUserRepos(userId);
    }

    @GetMapping("/{repoId}")
    public RepositoryEntity getRepo(@AuthenticationPrincipal Jwt jwt, @PathVariable String repoId) {
        Long userId = jwtUserExtractor.requireUserId(jwt);
        return repoService.getOwnedRepo(repoId, userId);
    }

    @DeleteMapping("/{repoId}")
    public Map<String, String> deleteRepo(@AuthenticationPrincipal Jwt jwt, @PathVariable String repoId) {
        Long userId = jwtUserExtractor.requireUserId(jwt);
        repoService.deleteOwnedRepo(repoId, userId);
        return Map.of("status", "deleted", "repoId", repoId);
    }
}