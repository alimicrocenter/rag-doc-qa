package com.ragdocqa.backend.service;

import java.util.List;

import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.ragdocqa.backend.dto.SearchResult;
import com.ragdocqa.backend.exception.DocumentNotFoundException;
import com.ragdocqa.backend.repository.DocumentRepository;

@Service
public class SearchService {

    private final VectorStore vectorStore;
    private final DocumentRepository documentRepository;
    private final double defaultMinScore;

    public SearchService(VectorStore vectorStore, DocumentRepository documentRepository,
            @Value("${app.search.min-score}") double defaultMinScore) {
        this.vectorStore = vectorStore;
        this.documentRepository = documentRepository;
        this.defaultMinScore = defaultMinScore;
    }

    // score = cosine similarity (1 - cosine distance); chunks below minScore are dropped.
    // minScore null -> app.search.min-score, documentId null -> search all documents.
    public List<SearchResult> search(Long userId, String query, int topK, Double minScore, Long documentId) {
       
        FilterExpressionBuilder b = new FilterExpressionBuilder();
        FilterExpressionBuilder.Op filter = b.eq("userId", userId);

        if (documentId != null) {
            if (!documentRepository.findByIdAndUserId(documentId, userId).isEmpty()) {
                throw new DocumentNotFoundException(documentId);
            }
          filter = b.and(filter, b.eq("documentId", documentId));
        }

       SearchRequest request = SearchRequest.builder()
                .query(query)
                .topK(topK)
                .similarityThreshold(minScore != null ? minScore : defaultMinScore)
                .filterExpression(filter.build())
                .build();

        return vectorStore.similaritySearch(request).stream().map(SearchResult::from).toList();
    }
}