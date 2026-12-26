package com.ragdocqa.backend.repository;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.ragdocqa.backend.model.Document;
import com.ragdocqa.backend.model.DocumentStatus;



public interface DocumentRepository extends JpaRepository<Document, Long>{

    
    List<Document> findByUserIdOrderByUploadedAtDescIdDesc(Long userId);

    Optional<Document> findByIdAndUserId(Long id, Long userId);

    List<Document> findByStatusInAndUploadedAtBefore(Collection<DocumentStatus> statuses, Instant time);

    
}
