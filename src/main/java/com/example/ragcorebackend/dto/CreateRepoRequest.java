package com.example.ragcorebackend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateRepoRequest(
        @NotBlank(message = "Repository name is required")
        @Size(min = 2, max = 150)
        String name,

        @NotBlank(message = "Repository URL is required")
        @Size(max = 300)
        @Pattern(
                regexp = "^https://(github\\.com|gitlab\\.com|bitbucket\\.org)/.+",
                message = "Only public HTTPS GitHub, GitLab, or Bitbucket URLs are allowed"
        )
        String repoUrl
) {}