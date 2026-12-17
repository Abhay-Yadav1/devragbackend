package com.example.ragcorebackend.service;

import com.example.ragcorebackend.dto.CreateRepoRequest;
import com.example.ragcorebackend.mapper.RepositoryMapper;
import com.example.ragcorebackend.model.RepositoryEntity;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@Service
public class RepoService {

    private final RepositoryMapper repositoryMapper;
    private final RepoKafkaService repoKafkaService;

    public RepoService(RepositoryMapper repositoryMapper, RepoKafkaService repoKafkaService) {
        this.repositoryMapper = repositoryMapper;
        this.repoKafkaService = repoKafkaService;
    }

    public RepositoryEntity registerAndTriggerIndexing(Long userId, CreateRepoRequest req) {
        // Chroma-safe unique ID: e.g. "repo_a1b2c3d4e5f6"
        String repoId = "repo_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);

        RepositoryEntity entity = new RepositoryEntity();
        entity.setId(repoId);
        entity.setUserId(userId);
        entity.setName(req.name().trim());
        entity.setRepoUrl(req.repoUrl().trim());
        entity.setStatus("INDEXING");
        entity.setFilesIndexed(0);
        entity.setChunksIndexed(0);

        // 1. Pehle MySQL mein INDEXING state save karo
        repositoryMapper.insertRepository(entity);

        // 2. Kafka event fire karo taaki Python worker background mein clone & embed kare
        repoKafkaService.publishIngestRequest(repoId, entity.getRepoUrl());

        return repositoryMapper.findByIdAndUserId(repoId, userId);
    }

    public List<RepositoryEntity> listUserRepos(Long userId) {
        return repositoryMapper.findByUserId(userId);
    }

    public RepositoryEntity getOwnedRepo(String repoId, Long userId) {
        RepositoryEntity repo = repositoryMapper.findByIdAndUserId(repoId, userId);
        if (repo == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Repository not found: " + repoId);
        }
        return repo;
    }

    public void deleteOwnedRepo(String repoId, Long userId) {
        int deleted = repositoryMapper.deleteByIdAndUserId(repoId, userId);
        if (deleted == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Repository not found: " + repoId);
        }
    }
}