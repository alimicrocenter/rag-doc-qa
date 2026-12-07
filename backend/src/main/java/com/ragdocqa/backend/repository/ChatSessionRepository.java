package com.ragdocqa.backend.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.ragdocqa.backend.model.ChatSession;

public interface ChatSessionRepository extends JpaRepository<ChatSession, Long>{
    
}
