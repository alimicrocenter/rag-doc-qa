package com.ragdocqa.backend.dto;

import java.time.Instant;

import com.ragdocqa.backend.model.ChatSession;

public record ChatSessionResponse(Long id, String title, Instant updatedAt) {

    public static ChatSessionResponse from(ChatSession session) {
        return new ChatSessionResponse(session.getId(), session.getTitle(), session.getUpdatedAt());
    }
}