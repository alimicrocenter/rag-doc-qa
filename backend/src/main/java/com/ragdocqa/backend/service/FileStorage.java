package com.ragdocqa.backend.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import org.springframework.core.io.Resource;


@Service
public class FileStorage {
    
    private static final String FILE= "/{id}.pdf";

    private final RestClient bucket;

    public FileStorage(RestClient.Builder builder, @Value("${app.storage.url}") String url, @Value("${app.storage.key}") String key) {  
        this.bucket = builder.baseUrl(url).defaultHeader("apikey", key).build();
    }

    public void save(Long documentId, Resource pdf) {  
        bucket.post().uri(FILE, documentId)
        .contentType(MediaType.APPLICATION_PDF)
        .header("x-upsert", "true")
        .body(pdf)
        .retrieve().toBodilessEntity();
    }

    public byte[] load(Long documentId) {  
        try {
            return bucket.get().uri(FILE, documentId).retrieve().body(byte[].class);
        }
        catch (RuntimeException e){
            throw new IllegalStateException("Could not download the PDF from storage. Delete it and upload it again", e);
        }
    }

    public void delete(Long documentId) {  
        bucket.delete().uri(FILE, documentId).retrieve().toBodilessEntity();
    }




}
