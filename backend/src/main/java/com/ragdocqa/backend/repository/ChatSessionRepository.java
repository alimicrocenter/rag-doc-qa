package com.ragdocqa.backend.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.ragdocqa.backend.model.ChatSession;

public interface ChatSessionRepository extends JpaRepository<ChatSession, Long>{
    List<ChatSession> findByUserIdOrderByUpdatedAtDescIdDesc(Long userId);

    Optional<ChatSession> findByIdAndUserId(Long id, Long userId);
}
