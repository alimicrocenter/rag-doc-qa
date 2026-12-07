package com.ragdocqa.backend.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.ragdocqa.backend.model.ChatMessage;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long>{
    
}
