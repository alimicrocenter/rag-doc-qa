package com.ragdocqa.backend.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;

import com.ragdocqa.backend.exception.DocumentNotFoundException;
import com.ragdocqa.backend.model.Document;
import com.ragdocqa.backend.repository.DocumentRepository;

class SearchServiceTest {

    VectorStore vectorStore = mock();
    DocumentRepository documentRepository = mock();
    SearchService searchService = new SearchService(vectorStore, documentRepository, 0.5);

    @Test
    void everyChosenDocumentGetsItsOwnSearch() {
        when(documentRepository.findByIdAndUserId(any(), any())).thenReturn(Optional.of(new Document()));

        searchService.searchEach(1L, "Compare the cleaning", 4, Set.of(7L, 8L, 9L));

        // 3 searches, each for 2 chunks and with the lower limit
        verify(vectorStore, times(3)).similaritySearch(argThat((SearchRequest search) ->
                search.getTopK() == 2 && search.getSimilarityThreshold() == 0.4));
    }

    @Test
    void aDocumentOfAnotherUserIsNotFound() {
        // The mock repository finds no document 7 that belongs to user 1
        assertThatThrownBy(() -> searchService.searchEach(1L, "Compare the cleaning", 4, Set.of(7L)))
                .isInstanceOf(DocumentNotFoundException.class);
    }
}