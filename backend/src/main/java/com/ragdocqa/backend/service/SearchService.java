package com.ragdocqa.backend.service;

import java.util.LinkedHashMap;
import java.util.Map;
 import java.util.List;
 import java.util.Set;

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
    private final KeywordSearch keywordSearch;
    private final DocumentRepository documentRepository;
    private final double defaultMinScore;

    private static final int MAX_CHUNKS = 8;
    private static final double COMPARE_MIN_SIZE = 0.4;

    public SearchService(VectorStore vectorStore, KeywordSearch keywordSearch,DocumentRepository documentRepository,
            @Value("${app.search.min-score}") double defaultMinScore) {
        this.vectorStore = vectorStore;
        this.keywordSearch = keywordSearch;
        this.documentRepository = documentRepository;
        this.defaultMinScore = defaultMinScore;
    }

    // score = cosine similarity (1 - cosine distance); chunks below minScore are dropped.
    // minScore null -> app.search.min-score, documentId null -> search all documents.
    public List<SearchResult> search(Long userId, String query, int topK, Double minScore, Long documentId) {
       
        FilterExpressionBuilder b = new FilterExpressionBuilder();
        FilterExpressionBuilder.Op filter = b.eq("userId", userId);

        if (documentId != null) {
            if (documentRepository.findByIdAndUserId(documentId, userId).isEmpty()) {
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

       List<SearchResult> similar = vectorStore.similaritySearch(request).stream().map(SearchResult::from).toList();
       List<SearchResult> exact = keywordSearch.search(userId, query, topK, documentId);
       return takeTurns(similar, exact, topK);
    }

    private static List<SearchResult> takeTurns(List<SearchResult> similar, List<SearchResult> exact, int topK) {
        Map<String, SearchResult> chunks = new LinkedHashMap<>(); // by id: a chunk in both lists comes only once
        for (int i = 0; i < topK; i++) {
            for (List<SearchResult> list : List.of(similar, exact)) {
                if (i < list.size()) {
                    chunks.putIfAbsent(list.get(i).chunkId(), list.get(i));                }
            }
        }
        return chunks.values().stream().limit(topK).toList();
     }

    public List<SearchResult> searchEach(Long userId, String query, int topK, Set<Long> documentIds) {  

        if(documentIds == null || documentIds.isEmpty()) {  
            return search(userId, query, topK, null, null);
        }
        int perDocument = Math.min(topK, MAX_CHUNKS / documentIds.size());
        Double minScore = documentIds.size() > 1 ? COMPARE_MIN_SIZE : null;
        return documentIds.stream()
        .flatMap(id -> search(userId, query, perDocument, minScore, id).stream())
        .toList();
    }
}