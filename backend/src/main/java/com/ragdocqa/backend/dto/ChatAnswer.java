package com.ragdocqa.backend.dto;

public record ChatAnswer(  
    String answer,
    String model,
    long elapsedMs,
    Long loadMs,
    Integer generatedTokens,
    Double tokensPerSecond
) {}
