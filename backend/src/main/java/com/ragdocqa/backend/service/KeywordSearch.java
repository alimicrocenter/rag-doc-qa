package com.ragdocqa.backend.service;

import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import com.ragdocqa.backend.dto.SearchResult;

@Component
public class KeywordSearch {
    private static final String SQL = """
    With question AS (  
    SELECT DISTINCT plainto_tsquery('english', unnest(:question)) AS word),
    hits AS (  
    SELECT id, content, metadata, count(*) OVER (PARTITION by word) AS found_in
    FROM question JOIN vector_store ON words @@ word
    WHERE (metadata->>'userId')::bigint = :userId
    AND (:documentId::bigint IS NULL OR (metadata->>'documentId')::bigint = :documentId)
    )
     SELECT id AS chunk_id, content AS text, NULL::float8 AS score,
                   (metadata->>'documentId')::bigint AS document_id,
                   metadata->>'filename' AS filename, (metadata->>'page')::int AS page
            FROM hits
            WHERE found_in <= 5
            GROUP BY id, content, metadata
            ORDER BY sum(1.0 / found_in) DESC
            LIMIT :topK
    """;

    private final JdbcClient jdbc;

    public KeywordSearch(JdbcClient jdbc) {  
        this.jdbc = jdbc;
    }

    public List<SearchResult> search(Long userId, String question, int topK, Long documentId) {  
        return jdbc.sql(SQL) 
        .param("userId", userId) 
        .param("question", question.replaceAll("\\p{Mn}", "").split("\\s+"))
        .param("topK",topK)
        .param("documentId", documentId)
        .query(SearchResult.class)
        .list();
    }
}
