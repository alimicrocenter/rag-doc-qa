package com.ragdocqa.backend.dto;

import java.util.Set;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChatRequest(@NotBlank @Size (max = 2000) String question,@Size(max=4) Set<Long> documentIds, Long sessionId) {}
