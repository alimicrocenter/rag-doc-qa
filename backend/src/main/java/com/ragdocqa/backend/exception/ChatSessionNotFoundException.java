package com.ragdocqa.backend.exception;

public class ChatSessionNotFoundException extends RuntimeException {
    public ChatSessionNotFoundException(Long id) {
        super("Chat session " + id + " not found");
    }
}
