package com.ragdocqa.backend;

import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

import java.util.Arrays;
import java.util.Collections;

import org.junit.jupiter.api.Test;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.core.io.FileSystemResource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.util.LinkedMultiValueMap;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import com.ragdocqa.backend.dto.ChatRequest;

import com.ragdocqa.backend.dto.AuthRequest;
import com.ragdocqa.backend.dto.AuthResponse;
import com.ragdocqa.backend.service.FileStorage;
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = {
        "app.jwt.secret=only-for-tests-only-for-tests-1234"})
        
@AutoConfigureRestTestClient
@Testcontainers(disabledWithoutDocker = true) // no Docker: skip this test
class BackendApplicationTests {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("pgvector/pgvector:pg17");
    @MockitoBean EmbeddingModel embeddingModel;
    @MockitoBean FileStorage fileStorage;
    @Autowired RestTestClient api;

    @Test
    void onlyTheOwnerFindsADocument() throws Exception{
        // Every text gets the same vector, so Ali's chunks match Sara's search too. Only the userId filter hides them.
        float[] vector = new float[1024];
        Arrays.fill(vector, 1f);
        when(embeddingModel.embed(anyString())).thenReturn(vector); // the search text
        when(embeddingModel.embed(anyList(), any(), any())) // the chunks: one vector each, 100 is plenty
                .thenReturn(Collections.nCopies(100, vector));
        when(fileStorage.load(1L)).thenReturn(new FileSystemResource("test-pdfs/1-brewmaster-manual.pdf").getContentAsByteArray());

        RestTestClient ali = logIn("ali@test.com");
        RestTestClient sara = logIn("sara@test.com");

                ali.post().uri("/api/chat").body(new ChatRequest("Hello?", null, null)).exchange().expectStatus().isOk(); // chat 1
        sara.get().uri("/api/chat/sessions").exchange().expectBody().jsonPath("$").isEmpty();
        sara.get().uri("/api/chat/sessions/1/messages").exchange().expectStatus().isNotFound();

        var form = new LinkedMultiValueMap<String, Object>();
        form.add("file", new FileSystemResource("test-pdfs/1-brewmaster-manual.pdf"));
        ali.post().uri("/api/documents").body(form).exchange().expectStatus().isAccepted();

        // The database is new, so this is document 1. Processing runs in the background: ask until it is READY.
        await().untilAsserted(() -> ali.get().uri("/api/documents/1").exchange()
                .expectBody().jsonPath("$.status").isEqualTo("READY"));

        ali.get().uri("/api/search?q=boiler").exchange()
                .expectBody().jsonPath("$[0].filename").isEqualTo("1-brewmaster-manual.pdf");
        sara.get().uri("/api/search?q=boiler").exchange().expectBody().jsonPath("$").isEmpty();
        when(embeddingModel.embed("E07")).thenReturn(new float[1024]);
        ali.get().uri("/api/search?q=E07").exchange().expectBody().jsonPath("$[0].page").isEqualTo(11);
        sara.get().uri("/api/search?q=E07").exchange().expectBody().jsonPath("$").isEmpty();
        sara.get().uri("/api/documents").exchange().expectBody().jsonPath("$").isEmpty(); // Sara's list
        sara.get().uri("/api/documents/1").exchange().expectStatus().isNotFound();
        api.get().uri("/api/documents/1").exchange().expectStatus().isUnauthorized(); // no token
    }

    // Registers, logs in, and returns a client that sends this user's token
    private RestTestClient logIn(String email) {
        AuthRequest user = new AuthRequest(email, "secret123");
        api.post().uri("/api/auth/register").body(user).exchange().expectStatus().isCreated();
        String token = api.post().uri("/api/auth/login").body(user).exchange()
                .expectBody(AuthResponse.class).returnResult().getResponseBody().token();
        return api.mutate().defaultHeader("Authorization", "Bearer " + token).build();
    }
}