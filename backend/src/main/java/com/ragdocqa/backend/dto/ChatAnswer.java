package com.ragdocqa.backend.dto;

import java.util.List;

public record ChatAnswer(  
    Long sessionId,
    String answer,
    List<Source> sources,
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

    public static ChatAnswer withoutModel(Long sessionId, String answer, long elapsedMs){  
        return new ChatAnswer(sessionId, answer, List.of(), null, 0, elapsedMs, elapsedMs, null, null, null, null, null);
    }
}
