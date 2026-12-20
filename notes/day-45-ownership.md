# Day 45: each user sees only their own documents, chats and chunks

**Plan, in 3 parts:**
1. **Store the owner.** Add a `user_id` column to `documents` and `chat_sessions`, and put `userId` in every chunk's metadata.
2. **Read the owner from the JWT.** Since Day 44 the token's subject is the user id, so one annotation, `@CurrentUserId Long userId`, gives it to any controller.
3. **Every read checks "and it's mine".** If the id belongs to someone else, the answer is **404**, not 403, so nobody can find out which ids exist.

**Rule for today:** every service method that touches user data takes `userId` as its **first** parameter.

**How it was checked:** in a scratch copy. Docker and Ollama were off, so it used a stand-in Postgres 19 with pgvector 0.8.7 (PGlite) and fake AI models in place of Ollama.
- **Migration:** a V5 database was filled with old documents, chats and chunks, then V6 ran. Everything went to the first account.
- **Two users, every endpoint:** user B gets 404 or an empty list for anything of user A's. A's streamed follow-up still works, and deleting a document removes its chunks.
- **Index check:** when Postgres uses the HNSW index, the `userId` filter returned **0 of 4** chunks. With the line in step 2 it returned **4**.
- **Review:** three independent reviewers found no way for one user to reach another's data. Their simplifications are already in the code below.

Your Docker database and Ollama were not tested. Steps 0 and 17 are the first run against them.

---

## 0. Before you start (Docker running)

```powershell
docker exec ragdocqa-db psql -U ragdocqa -c "SELECT id, email FROM users ORDER BY id;"
```

You need **at least one row**. The account with the lowest id becomes the owner of everything uploaded before today. If there are no rows, start the app as it is now (Day 44) and register once before step 1. Otherwise V6 fails and the app won't start.

## 1. `src/main/resources/db/migration/V6__add_owner.sql` (new)

```sql
-- Every document and chat now belongs to a user.
ALTER TABLE documents     ADD COLUMN user_id BIGINT REFERENCES users (id);
ALTER TABLE chat_sessions ADD COLUMN user_id BIGINT REFERENCES users (id);

-- Rows from before login go to the first account.
UPDATE documents     SET user_id = (SELECT MIN(id) FROM users);
UPDATE chat_sessions SET user_id = (SELECT MIN(id) FROM users);

-- Their chunks too, so vector search can filter by owner.
UPDATE vector_store SET metadata = metadata || jsonb_build_object('userId', (SELECT MIN(id) FROM users));

ALTER TABLE documents     ALTER COLUMN user_id SET NOT NULL;
ALTER TABLE chat_sessions ALTER COLUMN user_id SET NOT NULL;

-- Postgres doesn't index foreign keys by itself, and every list is now "WHERE user_id = ?".
CREATE INDEX documents_user_id_idx     ON documents (user_id);
CREATE INDEX chat_sessions_user_id_idx ON chat_sessions (user_id);
```

The column is added as nullable, filled in, and only then made `NOT NULL`. That's the usual safe order for adding a required column to a table that already has rows.

## 2. `src/main/resources/application.properties`: add at the end

```properties
# Filtered vector search (userId) must not lose results when Postgres uses the HNSW index (pgvector 0.8+)
spring.datasource.hikari.connection-init-sql=SET hnsw.iterative_scan = strict_order
```

Without this line, the HNSW index returns only the 40 chunks nearest to the question across all users. The `userId` filter is applied afterwards, so if those 40 all belong to someone else, you get nothing back. With small data Postgres doesn't use the index yet, but it will as data grows.

## 3. `config/CurrentUserId.java` (new)

```java
package com.ragdocqa.backend.config;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.springframework.security.core.annotation.AuthenticationPrincipal;

// Put it on a controller parameter to get the logged-in user's id: @CurrentUserId Long userId.
// The principal is the checked JWT, and its subject is the user id (AuthService.createToken).
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@AuthenticationPrincipal(expression = "T(Long).valueOf(subject)")
public @interface CurrentUserId {
}
```

The id always comes from the signed token, never from the request body or URL, so a client can't claim to be someone else.

## 4. `model/Document.java` and `model/ChatSession.java`

Add this field below the last field (`uploadedAt` in `Document`, `updatedAt` in `ChatSession`):

```java
    @Column(nullable = false, updatable = false)
    private Long userId;
```

It's a plain `Long`, not `@ManyToOne User`. We only ever need the id, and it comes straight from the token.

## 5. `repository/DocumentRepository.java`

```java
package com.ragdocqa.backend.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.ragdocqa.backend.model.Document;
import com.ragdocqa.backend.model.DocumentStatus;

public interface DocumentRepository extends JpaRepository<Document, Long> {

    List<Document> findByUserIdOrderByUploadedAtDescIdDesc(Long userId);

    // Someone else's document is "not found" for you.
    Optional<Document> findByIdAndUserId(Long id, Long userId);

    List<Document> findByStatusIn(Collection<DocumentStatus> statuses);
}
```

## 6. `repository/ChatSessionRepository.java`

```java
package com.ragdocqa.backend.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.ragdocqa.backend.model.ChatSession;

public interface ChatSessionRepository extends JpaRepository<ChatSession, Long> {

    List<ChatSession> findByUserIdOrderByUpdatedAtDescIdDesc(Long userId);

    Optional<ChatSession> findByIdAndUserId(Long id, Long userId);
}
```

## 7. `service/TextChunker.java`: 2 changes

```java
    public List<Document> chunk(Long userId, Long documentId, String filename, List<String> pages) {
```
```java
            Document page = new Document(text, Map.of(
                    "userId", userId,
                    "documentId", documentId,
                    "filename", filename,
                    "page", i + 1));
```

## 8. `service/DocumentProcessor.java`: 1 line

```java
            List<org.springframework.ai.document.Document> chunks = textChunker.chunk(doc.getUserId(), doc.getId(), doc.getFilename(), pages);
```

## 9. `service/DocumentService.java`: 3 changes

```java
    public Document upload(Long userId, MultipartFile file) throws IOException {
```
```java
        doc.setStatus(DocumentStatus.UPLOADED);
        doc.setUserId(userId);
```
```java
    public void delete(Long userId, Long id) {
        transactionTemplate.executeWithoutResult(status -> {
            Document doc = documentRepository.findByIdAndUserId(id, userId)
```

## 10. `service/SearchService.java`: replace `search()` (imports stay the same)

```java
    // score = cosine similarity (1 - cosine distance); chunks below minScore are dropped.
    // minScore null -> app.search.min-score, documentId null -> all of this user's documents.
    public List<SearchResult> search(Long userId, String query, int topK, Double minScore, Long documentId) {
        FilterExpressionBuilder b = new FilterExpressionBuilder();
        FilterExpressionBuilder.Op filter = b.eq("userId", userId); // never search other users' chunks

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

        return vectorStore.similaritySearch(request).stream().map(SearchResult::from).toList();
    }
```

The filter runs inside the database query, not afterwards in Java. That way topK means "my best 4", not "the best 4 overall, minus the ones that aren't mine".

## 11. `service/ChatHistoryService.java`: 4 methods change and 1 helper is new

```java
    @Transactional(readOnly = true)
    public List<ChatMessage> recentMessages(Long userId, Long sessionId) {
        if (sessionId == null || historySize <= 0) {
            return List.of();
        }
        checkOwner(userId, sessionId);
        List<ChatMessage> newestFirst = messageRepository.findBySessionIdOrderByIdDesc(sessionId, Limit.of(historySize));
        return newestFirst.reversed();
    }

    // sessionId null -> start a new session titled after the question.
    // Returns the id of the session the question was saved in.
    @Transactional
    public Long saveQuestion(Long userId, Long sessionId, String question) {
        ChatSession session;
        if (sessionId == null) {
            session = new ChatSession();
            session.setTitle(titleFrom(question));
            session.setUserId(userId);
            session = sessionRepository.save(session);
        } else {
            session = checkOwner(userId, sessionId);
            session.setUpdatedAt(Instant.now());
        }

        saveMessage(session, MessageRole.USER, question, null);
        return session.getId();
    }
```
```java
    @Transactional(readOnly = true)
    public List<ChatSessionResponse> sessions(Long userId) {
        return sessionRepository.findByUserIdOrderByUpdatedAtDescIdDesc(userId)
                .stream()
                .map(ChatSessionResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ChatMessageResponse> messages(Long userId, Long sessionId) {
        checkOwner(userId, sessionId);
        return messageRepository.findBySessionIdOrderByIdAsc(sessionId)
                .stream()
                .map(ChatMessageResponse::from)
                .toList();
    }

    // Someone else's chat is "not found" for you (404, not 403), so ids can't be probed.
    private ChatSession checkOwner(Long userId, Long sessionId) {
        return sessionRepository.findByIdAndUserId(sessionId, userId)
                .orElseThrow(() -> new ChatSessionNotFoundException(sessionId));
    }
```

## 12. `service/ChatService.java`: in both `ask` and `askStream`

```java
    public ChatAnswer ask(Long userId, String question, Long documentId, Long sessionId) {
```
```java
    public Flux<ServerSentEvent<Object>> askStream(Long userId, String question, Long documentId, Long sessionId) {
```

Change these 3 lines in **both** methods:

```java
        List<Message> pastMessages = toPromptMessages(history.recentMessages(userId, sessionId));
```
```java
        List<SearchResult> chunks = searchService.search(userId, searchQuery, topK, null, documentId);
```
```java
        Long sid = history.saveQuestion(userId, sessionId, question);
```

The history check runs first. So another user's `sessionId` is rejected before any search or model call, and their chat never ends up in your prompt.

## 13. `controller/DocumentController.java`

```java
package com.ragdocqa.backend.controller;

import java.io.IOException;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.ragdocqa.backend.config.CurrentUserId;
import com.ragdocqa.backend.dto.DocumentResponse;
import com.ragdocqa.backend.exception.DocumentNotFoundException;
import com.ragdocqa.backend.repository.DocumentRepository;
import com.ragdocqa.backend.service.DocumentService;

@RestController
@RequestMapping("api/documents")
public class DocumentController {

    private final DocumentRepository documentRepository;
    private final DocumentService documentService;

    public DocumentController(DocumentRepository documentRepository, DocumentService documentService) {
        this.documentRepository = documentRepository;
        this.documentService = documentService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.ACCEPTED)
    public DocumentResponse upload(@CurrentUserId Long userId, @RequestParam("file") MultipartFile file) throws IOException {
        return DocumentResponse.from(documentService.upload(userId, file));
    }

    @GetMapping
    public List<DocumentResponse> list(@CurrentUserId Long userId) {
        return documentRepository.findByUserIdOrderByUploadedAtDescIdDesc(userId)
                .stream()
                .map(DocumentResponse::from)
                .toList();
    }

    @GetMapping("/{id}")
    public DocumentResponse get(@CurrentUserId Long userId, @PathVariable Long id) {
        return documentRepository.findByIdAndUserId(id, userId)
                .map(DocumentResponse::from)
                .orElseThrow(() -> new DocumentNotFoundException(id));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@CurrentUserId Long userId, @PathVariable Long id) {
        documentService.delete(userId, id);
    }
}
```

## 14. `controller/ChatController.java`

```java
package com.ragdocqa.backend.controller;

import java.util.List;

import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.ragdocqa.backend.config.CurrentUserId;
import com.ragdocqa.backend.dto.ChatAnswer;
import com.ragdocqa.backend.dto.ChatMessageResponse;
import com.ragdocqa.backend.dto.ChatRequest;
import com.ragdocqa.backend.dto.ChatSessionResponse;
import com.ragdocqa.backend.service.ChatHistoryService;
import com.ragdocqa.backend.service.ChatService;

import jakarta.validation.Valid;
import reactor.core.publisher.Flux;

@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private final ChatService chatService;
    private final ChatHistoryService history;

    public ChatController(ChatService chatService, ChatHistoryService history) {
        this.chatService = chatService;
        this.history = history;
    }

    @PostMapping
    public ChatAnswer ask(@CurrentUserId Long userId, @Valid @RequestBody ChatRequest request) {
        return chatService.ask(userId, request.question(), request.documentId(), request.sessionId());
    }

    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<Object>> stream(@CurrentUserId Long userId, @Valid @RequestBody ChatRequest request) {
        return chatService.askStream(userId, request.question(), request.documentId(), request.sessionId());
    }

    @GetMapping("/sessions")
    public List<ChatSessionResponse> sessions(@CurrentUserId Long userId) {
        return history.sessions(userId);
    }

    @GetMapping("/sessions/{id}/messages")
    public List<ChatMessageResponse> messages(@CurrentUserId Long userId, @PathVariable Long id) {
        return history.messages(userId, id);
    }
}
```

This file also fixes `public final ChatService` to `private final`.

## 15. `controller/SearchController.java`: 1 import and 2 lines

```java
import com.ragdocqa.backend.config.CurrentUserId;
```
```java
    public List<SearchResult> search(
        @CurrentUserId Long userId,
        @RequestParam @NotBlank String q,
```
```java
            return searchService.search(userId, q, topK, minScore, documentId);
```

## 16. `src/test/java/com/ragdocqa/backend/service/TextChunkerTest.java`

Add `9L, ` as the first argument of all 7 `chunker.chunk(` calls, for example `chunker.chunk(9L, 42L, "manual.pdf",`. Then in the first test add:

```java
        assertThat(chunk.getMetadata())
                .containsEntry("userId", 9L)
                .containsEntry("documentId", 42L)
```

---

## 17. Test it

Start Docker, Ollama and the backend. The startup log should show `Migrating schema "public" to version "6 - add owner"`. Then run these from the repo root in PowerShell:

```powershell
$api = "http://localhost:8080"; $json = @{ "Content-Type" = "application/json" }
$a = (Invoke-RestMethod -Method Post "$api/api/auth/register" -Headers $json -Body '{"email":"a45@test.com","password":"secret123"}').token
$b = (Invoke-RestMethod -Method Post "$api/api/auth/register" -Headers $json -Body '{"email":"b45@test.com","password":"secret123"}').token
$A = @{ Authorization = "Bearer $a" }; $B = @{ Authorization = "Bearer $b" }

# Documents: A uploads, B sees nothing
$doc = curl.exe -s -H "Authorization: Bearer $a" -F "file=@backend/test-pdfs/1-brewmaster-manual.pdf" "$api/api/documents" | ConvertFrom-Json
Invoke-RestMethod "$api/api/documents/$($doc.id)" -Headers $A                  # repeat until status is READY
Invoke-RestMethod "$api/api/documents" -Headers $A                             # the manual
Invoke-RestMethod "$api/api/documents" -Headers $B                             # nothing
Invoke-RestMethod "$api/api/documents/$($doc.id)" -Headers $B                  # 404
Invoke-RestMethod -Method Delete "$api/api/documents/$($doc.id)" -Headers $B   # 404

# Search
Invoke-RestMethod "$api/api/search?q=brew%20temperature&minScore=0" -Headers $A                     # A's chunks
Invoke-RestMethod "$api/api/search?q=brew%20temperature&minScore=0" -Headers $B                     # nothing
Invoke-RestMethod "$api/api/search?q=brew%20temperature&documentId=$($doc.id)" -Headers $B          # 404

# Chat
$chat = Invoke-RestMethod -Method Post "$api/api/chat" -Headers ($A + $json) -Body '{"question":"What is the ideal brew temperature?"}'
$chat.answer                                                                                         # 93 °C with a citation
Invoke-RestMethod "$api/api/chat/sessions" -Headers $B                                               # nothing
Invoke-RestMethod "$api/api/chat/sessions/$($chat.sessionId)/messages" -Headers $B                   # 404
Invoke-RestMethod -Method Post "$api/api/chat" -Headers ($B + $json) -Body "{`"question`":`"and the pressure?`",`"sessionId`":$($chat.sessionId)}"   # 404

# Database: every document and chunk has an owner
docker exec ragdocqa-db psql -U ragdocqa -c "SELECT id, filename, user_id FROM documents ORDER BY id;"
docker exec ragdocqa-db psql -U ragdocqa -c "SELECT metadata->>'userId' AS owner, count(*) FROM vector_store GROUP BY 1;"
```

- If you run it again, use `/api/auth/login` instead of `/register`, because register returns 409 for an existing email.
- A 404 shows up as a red PowerShell error. That's the expected result.
- Then run `.\mvnw test`. `contextLoads` uses your Docker database, so keep Docker up.
- The React app still gets 401 everywhere until Day 46 adds the login page and sends the token. That's expected today.

**Suggested commit:**
`Day 45: documents, chats and chunks belong to their owner (V6 gives old rows to the first account), @CurrentUserId from the JWT, 404 for other users' data, vector search filtered by userId with HNSW iterative scan`
