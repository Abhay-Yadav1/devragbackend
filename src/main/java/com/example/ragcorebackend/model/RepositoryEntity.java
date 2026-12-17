package com.example.ragcorebackend.model;

import java.time.LocalDateTime;

public class RepositoryEntity {
    private String id;
    private Long userId;
    private String name;
    private String repoUrl;
    private String status;          // INDEXING | READY | FAILED
    private Integer filesIndexed;
    private Integer chunksIndexed;
    private String errorMessage;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getRepoUrl() { return repoUrl; }
    public void setRepoUrl(String repoUrl) { this.repoUrl = repoUrl; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Integer getFilesIndexed() { return filesIndexed; }
    public void setFilesIndexed(Integer filesIndexed) { this.filesIndexed = filesIndexed; }

    public Integer getChunksIndexed() { return chunksIndexed; }
    public void setChunksIndexed(Integer chunksIndexed) { this.chunksIndexed = chunksIndexed; }

    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}