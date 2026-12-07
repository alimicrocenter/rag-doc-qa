package com.ragdocqa.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChatRequest(@NotBlank @Size (max = 2000) String question, Long documentId, Long sessionId) {}
