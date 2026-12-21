# Day 47: validate input, enforce file limits, config from environment variables

**Plan, in 3 parts:**
1. **Config from the environment.** Secrets (`DB_PASSWORD`, `JWT_SECRET`) have **no default**. Other settings default to your local values. Locally they come from `backend/.env`, which git ignores.
2. **Validation errors name the field.** Before today they only said "Invalid request content."
3. **File limits that hold:**
   - A file just under 20 MB got **413**. Fixed.
   - A file name over 255 characters gave a **500**. Now it's a 400.
   - New limit: at most 300 pages.

**How it was checked:** in a scratch copy, with a stand-in Postgres 19 + pgvector (PGlite) and fake AI models in place of Ollama.
- **Startup:** no `.env`, a missing `JWT_SECRET`, a short `JWT_SECRET`, and an OS environment variable overriding `.env`.
- **Requests:** bad JSON fields, uploads of 20 MB minus 50 bytes, exactly 20 MB and 25 MB, a 256-character file name, and PDFs of 13 and 32,000 pages.
- **Browser:** the register page and the Documents page, in Chrome.
- **Review:** three independent reviewers, then a fourth that tried to disprove what they found. Their fixes are already in the code below.

Your Docker database and Ollama were not tested. Step 10 is the first run against them.

---

## 0. Before today: 6 slips from Days 45–46 (the app doesn't start without them)

Each one was confirmed on a fresh clone of commit `5596618`.

1. **`CurrentUserId` file name.** Windows ignores letter case, so git still stores `currentUserId.java`. A fresh clone fails to compile, and so would Render later. Run this from the repo root:
   ```powershell
   git mv backend/src/main/java/com/ragdocqa/backend/config/currentUserId.java backend/src/main/java/com/ragdocqa/backend/config/CurrentUserId.java
   ```
2. **`V6__add_owner.sql`**: add `;` at the end of both `CREATE INDEX` lines. Without it Flyway fails with `syntax error at or near "CREATE"`.
3. **`ChatSessionRepository.java`** and the call in **`ChatHistoryService.java`**: change `findByUserIdOrderByUploadedAtDescIdDesc` to `findByUserIdOrderByUpdatedAtDescIdDesc`. A chat session has `updatedAt`, not `uploadedAt`, so startup fails with `No property 'uploadedAt' found for type 'ChatSession'`.
4. **`AuthResponse` type.** `npm run build` fails with `Cannot find name 'AuthResponse'`; `npm run dev` doesn't type-check, so it hides this.
   - At the end of `frontend/src/api/types.ts`:
     ```ts
     export type AuthResponse = {
         token: string
         user: { id: number; email: string }
     }
     ```
   - In `frontend/src/api/auth.ts`, under the other imports: `import type { AuthResponse } from "./types"`
5. **`client.ts`** `logout()`: `window.location.replace('/login')`. It needs the leading `/`.
6. **`AuthPage.tsx`**:
   - Use `autoComplete={isLogin ? 'current-password' : 'new-password'}`. It said `autoCapitalize`.
   - Add a space at the end of the texts: `'No account yet? '` and `'Already have an account? '`. Without it the page shows "No account yet?Create one".

Check: `.\mvnw compile` in backend/ and `npm run build` in frontend/ both pass.

Commit: `Day 46 fixes: CurrentUserId file name in git, V6 semicolons, chat sessions ordered by updatedAt, AuthResponse type, logout to /login, autoComplete`

> V6 has probably never run on your Docker DB, so it runs on your next start. As in Day 45 step 0, if `documents` has rows, `users` needs at least one row.

---

## 1. Root `.gitignore`: add a line at the end

```
.env
```

A pattern without `/` matches in every folder, so `backend/.env` and any other `.env` are covered. `.env.example` is not.

## 2. `backend/.env.example` (new, committed)

```properties
# Copy this file to backend/.env and fill it in. .env is git-ignored: never commit it.
# On a server (Render, Railway) set the same names as environment variables instead.

# Required: the app won't start without them
# Local Docker database: must match POSTGRES_PASSWORD in docker-compose.yml
DB_PASSWORD=ragdocqa
# At least 32 characters. Make one with:
#   node -e "console.log(require('crypto').randomBytes(32).toString('base64'))"
JWT_SECRET=

# Optional: without them the app uses the local values in application.properties
# DB_URL=jdbc:postgresql://localhost:5433/ragdocqa
# DB_USERNAME=ragdocqa
# OLLAMA_BASE_URL=http://localhost:11434
# OLLAMA_CHAT_MODEL=qwen3.5:9b
# Must output 1024 numbers (vector_store, V3). Changing it means re-uploading every PDF.
# OLLAMA_EMBEDDING_MODEL=bge-m3
# CORS_ALLOWED_ORIGINS=http://localhost:5173
```

Then create your real `.env`. Use `Copy-Item` rather than Notepad, because Notepad can save it as `.env.txt`:

```powershell
Copy-Item backend/.env.example backend/.env
node -e "console.log(require('crypto').randomBytes(32).toString('base64'))"
```

Paste the generated value after `JWT_SECRET=` in `backend/.env`, with no quotes. Don't reuse the old `dev-only-secret…`: it's in your pushed git history.

## 3. `src/main/resources/application.properties`: edit in place

Under `spring.application.name=backend` add:

```properties

# Secrets and per-machine settings come from environment variables: ${NAME:local default}.
# Locally they are read from .env in the folder the app starts in (backend/). Secrets (DB_PASSWORD, JWT_SECRET) have no default.
spring.config.import=optional:file:.env[.properties]

```

Then change these lines. Everything else stays as it is.

```properties
spring.datasource.url=${DB_URL:jdbc:postgresql://localhost:5433/ragdocqa}
spring.datasource.username=${DB_USERNAME:ragdocqa}
spring.datasource.password=${DB_PASSWORD}

spring.servlet.multipart.max-file-size=20MB
# The request is the file plus a few hundred bytes of multipart headers, so its limit is a bit higher
spring.servlet.multipart.max-request-size=21MB
app.upload.max-pages=300

spring.ai.ollama.base-url=${OLLAMA_BASE_URL:http://localhost:11434}
spring.ai.ollama.embedding.model=${OLLAMA_EMBEDDING_MODEL:bge-m3}
spring.ai.ollama.chat.model=${OLLAMA_CHAT_MODEL:qwen3.5:9b}

app.jwt.secret=${JWT_SECRET}

app.cors.allowed-origins=${CORS_ALLOWED_ORIGINS:http://localhost:5173}
```

`${NAME:default}` reads the environment variable first, then `.env`, then the default. Only the first `:` separates the name from the default, so `qwen3.5:9b` is fine.

## 4. `config/SecurityConfig.java`: the constructor

```java
    public SecurityConfig(@Value("${app.jwt.secret}") String secret) {
        byte[] key = secret.getBytes(StandardCharsets.UTF_8);
        // HS256 needs a key of at least 256 bits. Fail at startup, not at the first login.
        if (key.length < 32) {
            throw new IllegalStateException("JWT_SECRET must be at least 32 characters");
        }
        this.jwtKey = new SecretKeySpec(key, "HmacSHA256");
    }
```

This also fixes a Day 44 slip: it said `UTF_16`. Everyone gets logged out once, which is expected.

## 5. `exception/GlobalExceptionHandler.java`

New imports:

```java
import java.util.stream.Collectors;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.context.request.WebRequest;
```

At the end of the class:

```java
    // @Valid on a request body failed (register, login, chat). Spring's own answer only says "Invalid request content."
    // This one names each field: "email: must be a well-formed email address; password: size must be between 8 and 72"
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String detail = ex.getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .sorted()
                .collect(Collectors.joining("; "));
        return ResponseEntity.badRequest().body(ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, detail));
    }
```

It's an `@Override`, not an `@ExceptionHandler`, because the parent class already handles this exception. Two handlers for the same exception would stop the app from starting.

`/api/search` (topK, minScore) still answers 400 "Validation failure". Only Postman calls it, so it isn't worth more code today.

## 6. `service/DocumentService.java` `upload()`: replace the `doc.setFilename(...)` line

```java
        // The name only shows in lists and sources: the file is saved as <id>.pdf.
        String filename = file.getOriginalFilename() != null ? file.getOriginalFilename() : "unnamed.pdf";
        if (filename.length() > 255) { // documents.filename is VARCHAR(255)
            throw new InvalidFileException("File name is too long (255 characters at most)");
        }

        Document doc = new Document();
        doc.setFilename(filename);
```

The file is stored as `<id>.pdf`, so a name like `../../x.pdf` can't write anywhere.

## 7. `service/PdfTextExtractor.java`

```java
// new import
import org.springframework.beans.factory.annotation.Value;

@Component
public class PdfTextExtractor {

    private final int maxPages;

    public PdfTextExtractor(@Value("${app.upload.max-pages}") int maxPages) {
        this.maxPages = maxPages;
    }

    public List<String> extractPages(Path pdfPath) throws IOException {
        try (PDDocument pdf = Loader.loadPDF(pdfPath.toFile())) {
            PDFTextStripper stripper = new PDFTextStripper();
            int pageCount = pdf.getNumberOfPages();
            // Check before reading any text: counting is instant, but reading 100,000 tiny pages takes hours
            // on the only processing thread. DocumentProcessor shows this message on the FAILED document.
            if (pageCount > maxPages) {
                throw new IllegalStateException("This PDF has " + pageCount + " pages. The limit is " + maxPages);
            }
            // ... the rest stays the same
```

Why here and not in `DocumentProcessor`: reading the text page by page gets slower the more pages there are. A 32,000-page PDF (2.9 MB) took over 2 minutes to read before a check in `DocumentProcessor` could reject it. Here it fails in about 1 second. `DocumentProcessor` already turns any `IllegalStateException` into FAILED with its message.

## 8. `service/DocumentProcessor.java`: one string

`...and the bge-m3 model is pulled` becomes `...and the embedding model is pulled`, because the model name can change now.

## 9. Frontend: show the limits before the upload

- `frontend/src/api/documents.ts`:
  ```ts
  // Same limits as the backend (application.properties)
  export const MAX_UPLOAD_MB = 20
  export const MAX_PAGES = 300
  ```
- `frontend/src/components/uploadDropzone.tsx`:
  - change the import to `import { MAX_PAGES, MAX_UPLOAD_MB } from '../api/documents'`
  - change the text to `PDF only, up to {MAX_UPLOAD_MB} MB and {MAX_PAGES} pages each`

---

## 10. Test it

Start Docker, Ollama, and the backend **from the backend/ folder**. Then, from the repo root in PowerShell:

```powershell
$api = "http://localhost:8080"; $json = @{ "Content-Type" = "application/json" }

git check-ignore -v backend/.env                  # .gitignore:NN:.env  backend/.env
git grep -n "dev-only-secret" -- backend/src      # nothing

# Validation names the field (a red PowerShell error is expected)
Invoke-RestMethod -Method Post "$api/api/auth/register" -Headers $json -Body '{"email":"nope","password":"short"}'
$t = (Invoke-RestMethod -Method Post "$api/api/auth/register" -Headers $json -Body '{"email":"a47@test.com","password":"secret123"}').token
$A = @{ Authorization = "Bearer $t" }
Invoke-RestMethod -Method Post "$api/api/chat" -Headers ($A + $json) -Body '{"question":" "}'    # question: must not be blank

# File limits
$long = ("a" * 252) + ".pdf"
curl.exe -s -H "Authorization: Bearer $t" -F "file=@backend/test-pdfs/1-brewmaster-manual.pdf;filename=$long" "$api/api/documents"   # 400 File name is too long
$bytes = New-Object byte[] (20MB - 1KB); [Text.Encoding]::ASCII.GetBytes("%PDF-").CopyTo($bytes, 0); [IO.File]::WriteAllBytes("$PWD\almost20.pdf", $bytes)
curl.exe -s -o NUL -w "%{http_code}\n" -H "Authorization: Bearer $t" -F "file=@almost20.pdf" "$api/api/documents"   # 202 (was 413)
Remove-Item almost20.pdf
```

- **almost20.pdf:** it then shows as Failed ("Could not read this PDF") because it's only zeros. Delete it in the UI.
- If you run it again, use `/api/auth/login` instead of `/register`, because register returns 409 for an existing email.
- **Page limit:** set `app.upload.max-pages=5` and restart. Upload the 13-page manual in the browser and you should see *Failed: "This PDF has 13 pages. The limit is 5"*. Set it back to 300.
- **In the UI:** the drop zone says "…20 MB and 300 pages each", and you have to log in again once.
- **Tests:** run `.\mvnw test` in backend/ with Docker up. `contextLoads` reads `backend/.env` too.

**If startup fails:**

| Message | Cause |
|---|---|
| `Could not resolve placeholder 'JWT_SECRET'` | The line is missing from `.env` |
| `JWT_SECRET must be at least 32 characters` | The secret is too short |
| `password authentication failed for user "ragdocqa"` | `.env` wasn't read. Spring keeps the text `${DB_PASSWORD}` as the password, so the error doesn't mention the file. Check that the file is `backend/.env` (not `.env.txt`) and that the app starts from backend/. VS Code's Run starts it from the repo root. |

**Suggested commit:**
`Day 47: config from environment variables (backend/.env locally, no defaults for secrets, JWT_SECRET at least 32 bytes), validation errors name the field, file limits (21MB request, 255-char name, 300 pages checked before reading text)`

---

## Left for later

Confirmed, but outside today's task:
- **Day 49 (buffer):** if you drop 52 or more PDFs at once, the extra ones return 500 and stay "Uploaded" until a restart. The processing queue holds 50.
- **Before deploying (Day 52):** turn off `logging.level.com.ragdocqa.backend.service.ChatService=DEBUG`. It writes the document text sent to the model into the logs.
