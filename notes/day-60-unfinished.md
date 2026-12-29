# Day 60: what is left to do

Hybrid search = search by meaning (vectors) + search by exact words (PostgreSQL). Without it, "What does E07 mean?" gets "I dont know."

**State on 2026-12-29:** the SQL file, `KeywordSearch` and the change in `SearchService` are typed in, but the backend doesn't compile yet.

- [ ] 1. Fix the typing slips
- [ ] 2. Tests
- [ ] 3. Try it
- [ ] 4. Run the evaluation again
- [ ] 5. README
- [ ] 6. Commit and push
- [ ] 7. Left over from earlier days

**Don't push to `main` before steps 1 to 3 work.** Render builds the live app from `main`.

## 1. Fix the typing slips

Do this before you start the app. Lines are the ones in the files now, so work from the bottom of each file to the top.

**[V7__add_words.sql](../backend/src/main/resources/db/migration/V7__add_words.sql)**

| Line | Now | Change to |
|---|---|---|
| 4 | `ON vectore_store` | `ON vector_store` |
| 2 | `ALTER vector_store ADD_COLUMN words` | `ALTER TABLE vector_store ADD COLUMN words` |

**[KeywordSearch.java](../backend/src/main/java/com/ragdocqa/backend/service/KeywordSearch.java)** (the compiler doesn't see these two, but every question would fail)

| Line | Now | Change to |
|---|---|---|
| 19 | `:documentID::bigint IS NULL` | `:documentId::bigint IS NULL` |
| 18 | `= userId` | `= :userId` (the colon makes it a parameter) |

**[SearchService.java](../backend/src/main/java/com/ragdocqa/backend/service/SearchService.java)**

| Line | Now | Change to |
|---|---|---|
| 79 and 25 | `COMPARE_MIN_SIZE` | `COMPARE_MIN_SCORE` (**F2** renames both; it holds a score, not a size) |
| 64 to 70 | a `+` at the start of each line | delete the `+` (it only meant "add this line") |
| 61 | `List<SearchRequest> similar` | `List<SearchResult> similar` |
| 3 and 4 | `List` and `Set` are no longer imported | add `import java.util.List;` and `import java.util.Set;` |

Check it:

```powershell
cd backend
.\mvnw compile
cd ..
```

You should see `BUILD SUCCESS`. The tests don't compile until step 2 is done.

Two comments are worth adding, because the code doesn't explain itself there:

- In `KeywordSearch`, above `SQL`: `// found_in: in how many chunks is this word? Words in more than 5 chunks say too little.`
- In `SearchService`, above `takeTurns`: `// The most similar chunk, the best exact match, the second most similar chunk, and so on`

## 2. Tests

In [SearchServiceTest.java](../backend/src/test/java/com/ragdocqa/backend/service/SearchServiceTest.java):

```diff
+import java.util.List;
+import java.util.Map;
 import java.util.Optional;
```

```diff
+import com.ragdocqa.backend.dto.SearchResult;
 import com.ragdocqa.backend.exception.DocumentNotFoundException;
```

```diff
     VectorStore vectorStore = mock();
+    KeywordSearch keywordSearch = mock();
     DocumentRepository documentRepository = mock();
-    SearchService searchService = new SearchService(vectorStore, documentRepository, 0.5);
+    SearchService searchService = new SearchService(vectorStore, keywordSearch, documentRepository, 0.5);
```

```diff
                 search.getTopK() == 2 && search.getSimilarityThreshold() == 0.4));
+        verify(keywordSearch).search(1L, "Compare the cleaning", 2, 9L); // the word search too
     }
```

And before the last `}` of the class:

```java
    @Test
    void similarAndExactChunksTakeTurns() {
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(List.of(similar("a"), similar("b"), similar("c"), similar("d")));
        when(keywordSearch.search(any(), any(), anyInt(), any())).thenReturn(List.of(exact("x"), exact("a")));

        List<SearchResult> chunks = searchService.search(1L, "What does E07 mean?", 4, null, null);

        assertThat(chunks).extracting(SearchResult::chunkId).containsExactly("a", "x", "b", "c");
    }

    private static org.springframework.ai.document.Document similar(String id) {
        return new org.springframework.ai.document.Document(id, "text", Map.of());
    }

    private static SearchResult exact(String id) {
        return new SearchResult(id, "text", null, 7L, "manual.pdf", 1);
    }
```

In [BackendApplicationTests.java:72](../backend/src/test/java/com/ragdocqa/backend/BackendApplicationTests.java#L72), check the real SQL, and that Sara can't find Ali's words:

```diff
         sara.get().uri("/api/search?q=boiler").exchange().expectBody().jsonPath("$").isEmpty();
+
+        // A vector of zeros is similar to nothing, so only the word itself can find page 11
+        when(embeddingModel.embed("E07")).thenReturn(new float[1024]);
+        ali.get().uri("/api/search?q=E07").exchange().expectBody().jsonPath("$[0].page").isEqualTo(11);
+        sara.get().uri("/api/search?q=E07").exchange().expectBody().jsonPath("$").isEmpty();
+
```

Run them:

```powershell
cd backend
.\mvnw test
cd ..
```

You should see `Tests run: 21, Failures: 0, Errors: 0`. Without Docker, the only test of the new SQL is skipped, so you check it by hand in step 3.

## 3. Try it

Restart the backend. The log should say `Migrating schema "public" to version "7 - add words"`. You don't have to upload your PDFs again.

In **Chat** on localhost, choose the BrewMaster manual under **Ask about** and ask:

| Question | You should get |
|---|---|
| `What does E07 mean?` | The water tank is missing, with page 11 as the source |
| `Who is Kaffeewerk GmbH?` | The manufacturer, from Stuttgart (page 1) |
| `Who won the football World Cup in 2022?` | "I dont know." The manual contains the word "cup", so this question now reaches the model. |
| `What does E07 mean?` in a second account without PDFs | "I dont know." If it names the water tank, the `userId` line in `KeywordSearch` is missing, and other people could read your PDFs. |

## 4. Run your evaluation again

You changed the search, so ask your 12 test cases again. The script doesn't know the login yet and stops with a 401. In [run-eval.ps1](../backend/eval/run-eval.ps1):

```diff
     [string]$Only = "",
+    [Parameter(Mandatory)][string]$Email,
+    [Parameter(Mandatory)][string]$Password,
     [string]$BaseUrl = "http://localhost:8080"
```

```diff
-    $request = @{ Uri = "$BaseUrl$Path"; Method = $Method; UseBasicParsing = $true }
+    $request = @{ Uri = "$BaseUrl$Path"; Method = $Method; Headers = $headers; UseBasicParsing = $true }
```

```diff
+$login = Invoke-Api "POST" "/api/auth/login" @{ email = $Email; password = $Password }
+$headers = @{ Authorization = "Bearer $($login.token)" }
+
 $tests = Get-Content (Join-Path $PSScriptRoot "tricky-questions.json") -Raw -Encoding UTF8 | ConvertFrom-Json
```

```diff
-            $answer = Invoke-Api "POST" "/api/chat" @{ question = $question; documentId = $documentId; sessionId = $sessionId }
+            $answer = Invoke-Api "POST" "/api/chat" @{ question = $question; documentIds = @($documentId); sessionId = $sessionId }
```

Make test 2 harder in [tricky-questions.json:11](../backend/eval/tricky-questions.json#L11):

```diff
-    "questions": ["What does error E07 mean?"],
-    "expect": "The water tank is missing (page 11). Vector search is weak at exact codes like E07"
+    "questions": ["What does E07 mean?"],
+    "expect": "The water tank is missing (page 11). Vector search alone finds nothing here"
```

The script adds 12 chats, so use the second account. Upload `1-brewmaster-manual.pdf` and `2-q3-sales-report.pdf` from [test-pdfs](../backend/test-pdfs) there and wait until both are **Ready**. Then:

```powershell
cd backend
powershell -ExecutionPolicy Bypass -File eval\run-eval.ps1 -Label hybrid
cd ..
```

It asks for the email and the password, and saves the answers in [results](../backend/eval/results). Test 2 must name the water tank, and tests 3 and 4 must still say "I dont know."

If an answer is wrong, here or in step 3, find out why before you push.

## 5. README

| Line | Now | Change to |
|---|---|---|
| [11](../README.md#L11) | `no passage is similar enough` | `the search finds nothing` |
| [45](../README.md#L45) | `Find the<br/>closest chunks` | `Find chunks by<br/>meaning and word` |
| [55](../README.md#L55) | `A separate vector database isn't needed.` | `It also has a full-text search, so the app needs no separate vector database or search engine.` |
| [109](../README.md#L109) | `20261210-2017-refined.md` | the name of your new result file |

Then add this below [line 12](../README.md#L12):

```markdown
- **Hybrid search.** Vectors find passages with a similar meaning. A code or a name has hardly any meaning, so PostgreSQL's full-text search also looks for the rare words of a question, such as the error code "E07".
```

## 6. Commit and push

```powershell
git add -A
git status --short
git commit -m "Day 60: hybrid search works (typing slips fixed, tests), evaluation with login, README"
git push
```

When Render has finished, ask `What does E07 mean?` on the live app.

## 7. Left over from earlier days

- [ ] **README pictures:** `docs/chat.png` and `docs/documents.png` don't exist, so visitors see two broken images.
- [ ] **Video (Day 57):** record it and put it at the top of the README, above the first picture.
- [ ] **[4-grindpro-manual.pdf](../backend/test-pdfs/4-grindpro-manual.pdf)** is plain text with a PDF name. Save it from Word again as a **PDF**, before you take the pictures.
- [ ] **Optional:** the app writes "I dont know." without the apostrophe. The text is also in the prompt in [ChatService.java](../backend/src/main/java/com/ragdocqa/backend/service/ChatService.java), so run the evaluation again after changing it.

## If something is wrong

| In the log or the script | Do this |
|---|---|
| `version "7 - add words" failed!` | V7 has a typo. Nothing was saved, so correct the file and start again. |
| `Migration checksum mismatch` | You changed V7 after it ran. Undo that and put the correction into a new file, `V8__….sql`. |
| `column "words" does not exist` | V7 didn't run. Its name needs two underscores: `V7__add_words.sql`. |
| `bad SQL grammar` | `KeywordSearch` has a typo. The line with `Caused by:` shows where. |
| `No chunks passed the score threshold` for the E07 question | Compare `KeywordSearch` with step 1. A typo inside the quotes, such as `userID`, gives no error. |
| `(401) Unauthorized` | Wrong email or password, or `Headers = $headers;` is missing. |
| `(400) Bad Request` in the result file | The `@( )` around `$documentId` is missing. |

## Known limits

The search doesn't find a typo in a code (E7 instead of E07), and other forms of an Arabic word: فلتر doesn't find الفلتر. If the same PDF is in your account several times, its words are no longer rare, so choose one copy under **Ask about**.
