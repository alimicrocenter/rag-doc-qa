package com.ragdocqa.backend.service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.Filter;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import com.ragdocqa.backend.exception.DocumentInProgressException;
import com.ragdocqa.backend.exception.DocumentNotFoundException;
import com.ragdocqa.backend.exception.InvalidFileException;
import com.ragdocqa.backend.model.Document;
import com.ragdocqa.backend.model.DocumentStatus;
import com.ragdocqa.backend.repository.DocumentRepository;

import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class DocumentService {

    private final FileStorage fileStorage;

    private static final byte[] PDF_MAGIC = "%PDF-".getBytes(StandardCharsets.US_ASCII);

    private static final List<DocumentStatus> IN_PROGRESS = List.of(DocumentStatus.UPLOADED, DocumentStatus.PROCESSING);

    private final DocumentRepository documentRepository;
    private final DocumentProcessor documentProcessor;
    private final VectorStore vectorStore;
    private final TransactionTemplate transactionTemplate;

    public DocumentService(DocumentRepository documentRepository, DocumentProcessor documentProcessor, VectorStore vectorStore, TransactionTemplate transactionTemplate, FileStorage fileStorage) {
        this.documentRepository = documentRepository;
        this.documentProcessor = documentProcessor;
        this.vectorStore = vectorStore;
        this.transactionTemplate = transactionTemplate;
        this.fileStorage = fileStorage;
    }

    public Document upload(Long userId, MultipartFile file) throws IOException {

        if (file.isEmpty()) {
            throw new InvalidFileException("File is empty");
        }

        if (!isPdf(file)) {
            throw new InvalidFileException("Only PDF files are allowed");
        }

        String filename = file.getOriginalFilename() != null ? file.getOriginalFilename() : "unnamed.pdf";
        if(filename.length() > 255) {  
            throw new InvalidFileException("File name is too long (255 characters at most)");
        }


        Document doc = new Document();
        doc.setFilename(filename);
        doc.setStatus(DocumentStatus.UPLOADED);
        doc.setUserId(userId);
        doc = documentRepository.save(doc);
        try {
            fileStorage.save(doc.getId(), file.getResource());
        } catch (RuntimeException e) {
            documentRepository.delete(doc);
            throw new IOException("could not save the PDF in supabase Storage", e);

        }

        documentProcessor.process(doc.getId());
        return doc;
    }

    public void delete(Long userId, Long id) {
        transactionTemplate.executeWithoutResult(status -> {
            Document doc = documentRepository.findByIdAndUserId(id, userId)
                    .orElseThrow(() -> new DocumentNotFoundException(id));

            if (IN_PROGRESS.contains(doc.getStatus())) {
                throw new DocumentInProgressException(id);
            }

            vectorStore.delete(chunksOf(id));
            documentRepository.delete(doc);
        });

        try {
            fileStorage.delete(id);
            log.info("Document {} deleted with its chunks and file", id);
        } catch (RuntimeException e) {
            log.warn("Document {} deleted, but its file could not be removed", id, e);
        }
        

    }

   @Scheduled(initialDelay = 2, timeUnit = TimeUnit.MINUTES)
    public void failInterruptedDocuments() {
        Instant start = Instant.now().minus(Duration.ofMinutes(2));
        for (Document doc : documentRepository.findByStatusInAndUploadedAtBefore(IN_PROGRESS, start)) {
            vectorStore.delete(chunksOf(doc.getId())); // chunks saved before the stop, if any
            log.warn("Document {} was {} when the server stopped. Marking it FAILED", doc.getId(), doc.getStatus());
            doc.setStatus(DocumentStatus.FAILED);
            doc.setErrorMessage("Processing was interrupted because the server stopped. Delete it and upload it again");
            documentRepository.save(doc);
        }
    }

    private Filter.Expression chunksOf(Long documentId) {
        return new FilterExpressionBuilder().eq("documentId", documentId).build();
    }

    private boolean isPdf(MultipartFile file) throws IOException {
        try (InputStream in = file.getInputStream()) {
            return Arrays.equals(in.readNBytes(PDF_MAGIC.length), PDF_MAGIC);
        }
    }

}
