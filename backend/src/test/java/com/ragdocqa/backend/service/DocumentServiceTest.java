package com.ragdocqa.backend.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.io.IOException;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.ragdocqa.backend.exception.DocumentInProgressException;
import com.ragdocqa.backend.exception.DocumentNotFoundException;
import com.ragdocqa.backend.exception.InvalidFileException;
import com.ragdocqa.backend.model.Document;
import com.ragdocqa.backend.model.DocumentStatus;
import com.ragdocqa.backend.repository.DocumentRepository;

@ExtendWith(MockitoExtension.class)
class DocumentServiceTest {

    @Mock DocumentRepository documentRepository;
    @Mock DocumentProcessor documentProcessor;
    @Mock VectorStore vectorStore;
    @Mock PlatformTransactionManager transactionManager; // a fake TransactionTemplate would not run the delete code
    @Mock FileStorage fileStorage; // a new folder for each test, deleted afterwards

    DocumentService documentService;

    @BeforeEach
    void setUp() {
        documentService = new DocumentService(documentRepository, documentProcessor, vectorStore,
                new TransactionTemplate(transactionManager), fileStorage);
    }

    @Test
    void uploadSavesTheFileAndStartsProcessing() throws IOException {
        Document saved = new Document();
        saved.setId(7L); // normally the database does this
        when(documentRepository.save(any())).thenReturn(saved);

        documentService.upload(1L, file("manual.pdf", "%PDF-1.7"));

        verify(fileStorage).save(eq(7L), any());
        verify(documentProcessor).process(7L);
    }

    @Test 
    void aFailedUploadedLeavesNoDocument() {  
        Document saved = new Document(); 
        when(documentRepository.save(any())).thenReturn(saved);
        doThrow(new RuntimeException("Supabase is down")).when(fileStorage).save(any(), any());

        assertThatThrownBy(() -> documentService.upload(1L, file("manual.pdf", "%PDF-1.7"))).isInstanceOf(IOException.class);
        verify(documentRepository).delete(saved);
    }

    @Test
    void uploadRefusesAFileThatIsNotAPdf() {
        assertThatThrownBy(() -> documentService.upload(1L, file("fake.pdf", "just text")))
                .isInstanceOf(InvalidFileException.class);
        verifyNoInteractions(documentRepository, documentProcessor);
    }

    @Test
    void deleteRefusesAnotherUsersDocument() {
        when(documentRepository.findByIdAndUserId(7L, 2L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> documentService.delete(2L, 7L)).isInstanceOf(DocumentNotFoundException.class);
        verifyNoInteractions(vectorStore, fileStorage);
    }

    @Test
    void deleteRefusesADocumentThatIsStillProcessing() {
        Document doc = new Document();
        doc.setStatus(DocumentStatus.PROCESSING);
        when(documentRepository.findByIdAndUserId(7L, 1L)).thenReturn(Optional.of(doc));

        assertThatThrownBy(() -> documentService.delete(1L, 7L)).isInstanceOf(DocumentInProgressException.class);
        verify(documentRepository, never()).delete(any());
    }

    private static MockMultipartFile file(String name, String content) {
        return new MockMultipartFile("file", name, "application/pdf", content.getBytes());
    }
}