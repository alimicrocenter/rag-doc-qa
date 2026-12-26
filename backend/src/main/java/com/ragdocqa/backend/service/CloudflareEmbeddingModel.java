package com.ragdocqa.backend.service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.core.retry.RetryPolicy;
import org.springframework.core.retry.RetryTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service 
@Profile("prod")
public class CloudflareEmbeddingModel implements EmbeddingModel{
    private static final int MAX_TEXTS = 100;

    private final RestClient cloudflare;

    private final RetryTemplate retry = new RetryTemplate(RetryPolicy.builder()
    .maxRetries(3).delay(Duration.ofSeconds(1)).multiplier(2).timeout(Duration.ofMinutes(1)).build());

    public CloudflareEmbeddingModel(RestClient.Builder builder, @Value("${spring.ai.openai.base-url}") String url, @Value("${spring.ai.openai.api-key}") String token) {  
        this.cloudflare = builder.baseUrl(url).defaultHeader("Authorization", "Bearer " + token).build();
    }

    @Override
    public EmbeddingResponse call(EmbeddingRequest request) {  
        List<String> texts = request.getInstructions();
        List<Embedding> vectors = new ArrayList<>();

        for(int i =0; i < texts.size(); i+= MAX_TEXTS) {  
            List<String> part = texts.subList(i, Math.min( i + MAX_TEXTS, texts.size()));
            Reply reply = retry.invoke(() -> cloudflare.post().uri("/embeddings")
            .body(Map.of("model", "@cf/baai/bge-m3", "input", part))
            .retrieve().body(Reply.class));
            reply.data().forEach(item -> vectors.add(new Embedding(item.embedding(), vectors.size())));
        }
        return new EmbeddingResponse(vectors);
    }

    @Override 
    public float[] embed(Document document) {  
        return embed(document.getText());
    }

    private record Reply(List<Item>data){}

    private record Item(float[] embedding) {}
}
