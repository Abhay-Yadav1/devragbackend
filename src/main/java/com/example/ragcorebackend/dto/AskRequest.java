package com.example.ragcorebackend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AskRequest(
        @NotBlank(message = "Question cannot be empty")
        @Size(min = 2, max = 1000, message = "Question must be between 2 and 1000 characters")
        String question
) {}