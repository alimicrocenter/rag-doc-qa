package com.ragdocqa.backend.repository;

import java.util.List;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

import com.ragdocqa.backend.model.ChatMessage;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long>{
    List<ChatMessage> findBySessionIdOrderByIdDesc(Long sessionId, Limit limit);

    List<ChatMessage> findBySessionIdOrderByIdAsc(Long sessionId);
}
