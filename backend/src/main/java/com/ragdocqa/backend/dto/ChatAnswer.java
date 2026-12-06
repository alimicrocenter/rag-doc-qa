package com.ragdocqa.backend.dto;

public record ChatAnswer(  
    String answer,
    String model,
    int chunksUsed,
    long elapsedMs,
    long retrievalMs,
    Long loadMs,
    Integer promptTokens,
    Long promptMs,
    Integer generatedTokens,
    Double tokensPerSecond
) {

    public static ChatAnswer withoutModel(String answer, long elapsedMs){  
        return new ChatAnswer(answer, null, 0, elapsedMs, elapsedMs, null, null, null, null, null);
    }
}
