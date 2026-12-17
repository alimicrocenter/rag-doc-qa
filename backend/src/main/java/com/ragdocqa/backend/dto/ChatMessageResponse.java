package com.ragdocqa.backend.dto;

import java.util.List;
import java.util.Objects;

import com.ragdocqa.backend.model.ChatMessage;
import com.ragdocqa.backend.model.MessageRole;

public record ChatMessageResponse(MessageRole role, String content, List<Source> sources) {
   
    public static ChatMessageResponse from(ChatMessage message) {  
        return new ChatMessageResponse(message.getRole(), message.getContent(), Objects.requireNonNullElse(message.getSources(), List.of()));
    }
}
