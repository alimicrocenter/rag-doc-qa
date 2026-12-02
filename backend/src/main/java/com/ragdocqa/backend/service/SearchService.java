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
    public List<SearchResult> search(String query, int topK, Double minScore, Long documentId) {
        SearchRequest.Builder request = SearchRequest.builder()
            .query(query)
            .topK(topK)
            .similarityThreshold(minScore != null ? minScore : defaultMinScore);

        if (documentId != null) {
            if (!documentRepository.existsById(documentId)) {
                throw new DocumentNotFoundException(documentId);
            }
            request.filterExpression(new FilterExpressionBuilder().eq("documentId", documentId).build());
        }

        return vectorStore.similaritySearch(request.build()).stream().map(SearchResult::from).toList();
    }
}