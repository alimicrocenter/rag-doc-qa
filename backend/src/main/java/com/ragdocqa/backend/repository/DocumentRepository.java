package com.ragdocqa.backend.repository;
import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.ragdocqa.backend.model.Document;
import com.ragdocqa.backend.model.DocumentStatus;



public interface DocumentRepository extends JpaRepository<Document, Long>{

    
    List<Document> findAllByOrderByUploadedAtDescIdDesc();

    List<Document> findByStatusIn(Collection<DocumentStatus> statuses);

    
}
