# Day 33: Delete a document, with its chunks and its file

RAG Doc Q&A · Week 5 (React, part 1) · written 13 Dec 2026

> **Plan item:** Delete a document, including its file and vectors on the backend.

**What you'll build:** a Delete button on each row of the Documents page. One click and a confirm remove three things: the row in `documents`, all of the document's chunks in `vector_store`, and `backend/uploads/{id}.pdf`.

**Also today:** a fix for documents stuck in Uploaded or Processing. On 13 Dec 2026 your database had 6 of them (ids 2, 3, 4, 5, 7, 9, from early weeks). They're why the Documents page kept asking the server for the list every 2 s, non-stop, since Day 32. After today's changes you also couldn't delete them; Step 4 explains why.

**Already checked:** this code was built and tested in scratch copies of the backend and frontend before you got it. The details, and what still needs your real backend, are in the last section.

## How the pieces fit together

```text
DocumentsTable    Delete button (greyed out while Uploaded/Processing)
   │ onDelete(doc)
   ▼
DocumentsPage     confirm() → deleteDocument(id) → drop the row → reload()
   │
   ▼ DELETE /api/documents/{id}     (the browser sends an OPTIONS preflight first)
DocumentService.delete(id)
   ┌─ one transaction ──────────────────────────────┐
   │ find the row             → 404 if missing      │
   │ Uploaded or Processing?  → 409                 │
   │ vectorStore.delete(...)  → its chunks          │
   │ documentRepository.delete → the row            │
   └─ commit ───────────────────────────────────────┘
   then delete uploads/{id}.pdf                     → 204 No Content
```

| File | What changes |
| --- | --- |
| `frontend/src/components/uploadDropzone.tsx` | Step 0: a typo from Day 32 |
| `exception/DocumentInProgressException.java` | New: the "still processing" error |
| `exception/GlobalExceptionHandler.java` | Turns that error into a 409 |
| `repository/DocumentRepository.java` | Adds `findByStatusIn` |
| `service/DocumentService.java` | Adds `delete()` and the startup fix |
| `controller/DocumentController.java` | Adds `DELETE /api/documents/{id}` |
| `frontend/src/api/documents.ts` | Adds `deleteDocument()`; `isInProgress()` moves here |
| `frontend/src/components/DocumentsTable.tsx` | Adds a Delete column |
| `frontend/src/pages/DocumentsPages.tsx` | Handles the delete |

The Java files are under `backend/src/main/java/com/ragdocqa/backend/`.

---

## Step 0: Fix the Day 32 typo

`frontend/src/components/uploadDropzone.tsx`, line 44, has a space after `hover:`. It should be:

```tsx
(dragging ? 'border-teal-500 bg-teal-50' : 'border-gray-300 bg-white hover:border-gray-400')
```

With the space, Tailwind reads two classes: `hover:`, which does nothing, and `border-gray-400`, which is always on. So the border was always the darker gray and never changed on hover.

## Step 1: New file `exception/DocumentInProgressException.java`

```java
package com.ragdocqa.backend.exception;

public class DocumentInProgressException extends RuntimeException {
    public DocumentInProgressException(Long id) {
        super("Document " + id + " is still being processed. Delete it when it is ready or has failed");
    }
}
```

## Step 2: Add a 409 handler to `GlobalExceptionHandler.java`

Add this next to `handleInvalidFile`:

```java
@ExceptionHandler(DocumentInProgressException.class)
public ProblemDetail handleInProgress(DocumentInProgressException ex) {
    return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
}
```

409 Conflict means the request itself is fine, but the document's current state doesn't allow it. The same request can work later.

## Step 3: Add a query to `DocumentRepository.java`

```java
List<Document> findByStatusIn(Collection<DocumentStatus> statuses);
```

Add the imports `java.util.Collection` and `com.ragdocqa.backend.model.DocumentStatus`. Spring Data builds `WHERE status IN (...)` from the method name, the same way it built `findAllByOrderByUploadedAtDescIdDesc`.

## Step 4: Replace `service/DocumentService.java`

In `upload()`, the only change is `filePath(doc)` → `filePath(doc.getId())`. Everything else is new.

```java
package com.ragdocqa.backend.service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.Filter;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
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

    private static final byte[] PDF_MAGIC = "%PDF-".getBytes(StandardCharsets.US_ASCII);

    // The processor still has work to do on documents with these statuses
    private static final List<DocumentStatus> IN_PROGRESS = List.of(DocumentStatus.UPLOADED, DocumentStatus.PROCESSING);

    private final DocumentRepository documentRepository;
    private final Path uploadDir;
    private final DocumentProcessor documentProcessor;
    private final VectorStore vectorStore;
    private final TransactionTemplate transactionTemplate;

    public DocumentService(DocumentRepository documentRepository, DocumentProcessor documentProcessor,
            VectorStore vectorStore, TransactionTemplate transactionTemplate,
            @Value("${app.storage.upload-dir}") String uploadDir) {
        this.documentRepository = documentRepository;
        this.uploadDir = Path.of(uploadDir).toAbsolutePath().normalize();
        this.documentProcessor = documentProcessor;
        this.vectorStore = vectorStore;
        this.transactionTemplate = transactionTemplate;
    }

    public Document upload(MultipartFile file) throws IOException {
        if (file.isEmpty()) {
            throw new InvalidFileException("File is empty");
        }
        if (!isPdf(file)) {
            throw new InvalidFileException("Only PDF files are allowed");
        }

        Document doc = new Document();
        doc.setFilename(file.getOriginalFilename() != null ? file.getOriginalFilename() : "unnamed.pdf");
        doc.setStatus(DocumentStatus.UPLOADED);
        doc = documentRepository.save(doc);

        Files.createDirectories(uploadDir);
        try {
            file.transferTo(filePath(doc.getId()));
        } catch (IOException e) {
            documentRepository.delete(doc);
            throw e;
        }

        documentProcessor.process(doc.getId(), filePath(doc.getId()));
        return doc;
    }

    public void delete(Long id) {
        // vector_store and documents are tables in the same Postgres database, so one transaction
        // covers both deletes: if anything inside fails, both are rolled back
        transactionTemplate.executeWithoutResult(status -> {
            Document doc = documentRepository.findById(id)
                    .orElseThrow(() -> new DocumentNotFoundException(id));

            // The processor could still save chunks for it after we delete them, and they would stay behind
            if (IN_PROGRESS.contains(doc.getStatus())) {
                throw new DocumentInProgressException(id);
            }

            vectorStore.delete(chunksOf(id));
            documentRepository.delete(doc);
        });

        // The PDF is not in the database, so a rollback could not bring it back.
        // That's why it goes last, once the commit has succeeded.
        Path file = filePath(id);
        try {
            Files.deleteIfExists(file);
            log.info("Document {} deleted with its chunks and file", id);
        } catch (IOException e) {
            // The document is already gone for the user. A leftover file only wastes disk space.
            log.warn("Document {} deleted, but its file {} could not be removed", id, file, e);
        }
    }

    // The processing queue lives in memory, so a restart forgets it. Anything still UPLOADED or
    // PROCESSING at startup will never finish: mark it FAILED so it stops polling and can be deleted.
    @EventListener(ApplicationReadyEvent.class)
    public void failInterruptedDocuments() {
        for (Document doc : documentRepository.findByStatusIn(IN_PROGRESS)) {
            vectorStore.delete(chunksOf(doc.getId())); // chunks saved before the stop, if any
            log.warn("Document {} was {} when the server stopped. Marking it FAILED", doc.getId(), doc.getStatus());
            doc.setStatus(DocumentStatus.FAILED);
            doc.setErrorMessage("Processing was interrupted because the server stopped. Delete it and upload it again");
            documentRepository.save(doc);
        }
    }

    // Same filter as the search by documentId: TextChunker puts documentId in every chunk's metadata
    private Filter.Expression chunksOf(Long documentId) {
        return new FilterExpressionBuilder().eq("documentId", documentId).build();
    }

    private Path filePath(Long documentId) {
        return uploadDir.resolve(documentId + ".pdf");
    }

    private boolean isPdf(MultipartFile file) throws IOException {
        try (InputStream in = file.getInputStream()) {
            return Arrays.equals(in.readNBytes(PDF_MAGIC.length), PDF_MAGIC);
        }
    }
}
```

- **One transaction, two tables.** `vector_store` and `documents` are in the same Postgres database. `vectorStore.delete(...)` is plain SQL on the same connection: `DELETE FROM vector_store WHERE metadata::jsonb @@ '$.documentId == 95'::jsonpath`. So both deletes are saved together, or neither is.
- **Why `TransactionTemplate` and not `@Transactional`?** With `@Transactional`, the commit happens after the method returns, so the file would already be gone before the commit. Here, the code inside the lambda is the transaction, and the line after it runs only if the commit worked. Moving the file delete into a second method of the same class wouldn't help either: calls inside a class skip the proxy, the same trap as `@Async` on Day 18. Spring Boot creates the `TransactionTemplate` bean for you.
- **Why the file goes last.** A file can't be rolled back. If the file went first and the commit failed, you'd have a Ready document with no PDF. The other way round, the worst case is a leftover file nothing points to: wasted disk space, nothing broken.
- **Why 409 for Uploaded and Processing.** The processor reads the PDF, then spends a few seconds embedding before `vectorStore.add(chunks)`. Delete in that gap and the chunks are saved after everything else is gone. They'd belong to a document that no longer exists, yet a search across all documents would still find them, so the chat could quote a deleted PDF. Ready and Failed are final (the processor never touches them again), so those are safe to delete.
- **The startup method.** Without it, stuck documents would poll forever and, with the 409 rule, could never be deleted. The Day 32 notes parked this fix for the Day 35 buffer; the 409 rule makes it needed now.

## Step 5: Add the endpoint to `DocumentController.java`

```java
@DeleteMapping("/{id}")
@ResponseStatus(HttpStatus.NO_CONTENT)
public void delete(@PathVariable Long id) {
    documentService.delete(id);
}
```

Import `org.springframework.web.bind.annotation.DeleteMapping`. 204 No Content means "done, nothing to send back." CORS needs no change, because Day 30's `CorsConfig` already allows DELETE.

## Step 6: Test the backend

Restart the backend. There's no devtools, so code changes only load on a restart.

1. **Startup fix.** The log shows a line like `Document 2 was PROCESSING when the server stopped. Marking it FAILED` for each stuck document (6 on 13 Dec 2026).
2. **Pick a document that has chunks:**

   ```powershell
   docker exec ragdocqa-db psql -U ragdocqa -d ragdocqa -c "SELECT d.id, d.filename, d.status, count(v.id) AS chunks FROM documents d LEFT JOIN vector_store v ON (v.metadata->>'documentId')::bigint = d.id GROUP BY d.id ORDER BY d.id DESC LIMIT 8;"
   ```

   Documents with ids below 68 have 0 chunks, even the Ready ones (16 of them). They're from before Day 17, when chunks weren't saved yet.
3. **Delete it:**

   ```powershell
   $id = 95   # an id from the list
   curl.exe -i -X DELETE "http://localhost:8080/api/documents/$id"
   ```

   - [ ] You get `HTTP/1.1 204` and no body.
   - [ ] Run the SQL again: that id is gone, and the other documents' chunk counts are unchanged.
   - [ ] `Test-Path "backend\uploads\$id.pdf"` prints `False`.
   - [ ] The same curl again gives `404` with `"detail":"Document 95 not found"`.
   - [ ] `curl.exe -i -X DELETE http://localhost:8080/api/documents/abc` gives `400`.
4. **409.** Upload a PDF and delete it straight away:

   ```powershell
   $doc = curl.exe -s -F "file=@backend/test-pdfs/1-brewmaster-manual.pdf" http://localhost:8080/api/documents | ConvertFrom-Json
   curl.exe -i -X DELETE "http://localhost:8080/api/documents/$($doc.id)"
   ```

   - [ ] You get `409` with "is still being processed". Wait a few seconds and run the second line again: `204`.

## Step 7: Add two functions to `frontend/src/api/documents.ts`

Add these at the end of the file:

```ts
// The backend is still working on these: the page polls for them, and the server refuses to delete them (409)
export function isInProgress(doc: DocumentResponse): boolean {
  return doc.status === 'UPLOADED' || doc.status === 'PROCESSING'
}

// 204 No Content on success, so there's nothing to return
export async function deleteDocument(id: number): Promise<void> {
  await api.delete(`/api/documents/${id}`)
}
```

`isInProgress` moves here from the page so the page (polling) and the table (greying out Delete) share one rule, the same rule as the backend's `IN_PROGRESS`.

## Step 8: Replace `frontend/src/components/DocumentsTable.tsx`

```tsx
import { isInProgress } from '../api/documents'
import type { DocumentResponse } from '../api/types'
import { formatDateTime } from '../utils/format'
import StatusBadge from './StatusBadge'

type DocumentsTableProps = {
  documents: DocumentResponse[]
  deletingIds: ReadonlySet<number>
  onDelete: (doc: DocumentResponse) => void
}

export default function DocumentsTable({ documents, deletingIds, onDelete }: DocumentsTableProps) {
  return (
    <div className="mt-6 overflow-x-auto rounded-lg border border-gray-200 bg-white">
      <table className="w-full text-left text-sm">
        <thead className="border-b border-gray-200 bg-gray-50 text-xs uppercase tracking-wide text-gray-500">
          <tr>
            <th scope="col" className="px-4 py-3 font-medium">Name</th>
            <th scope="col" className="px-4 py-3 font-medium">Status</th>
            <th scope="col" className="px-4 py-3 text-right font-medium">Pages</th>
            <th scope="col" className="px-4 py-3 font-medium">Uploaded</th>
            <th scope="col" className="px-4 py-3">
              <span className="sr-only">Actions</span>
            </th>
          </tr>
        </thead>
        <tbody className="divide-y divide-gray-100">
          {documents.map((doc) => {
            const deleting = deletingIds.has(doc.id)
            const busy = isInProgress(doc)

            return (
              <tr key={doc.id} className="align-top hover:bg-gray-50">
                <td className="px-4 py-3">
                  <div className="max-w-xs">
                    <p className="truncate font-medium text-gray-900" title={doc.filename}>
                      {doc.filename}
                    </p>
                    {doc.status === 'FAILED' && doc.errorMessage && (
                      <p className="mt-1 text-xs text-red-700">{doc.errorMessage}</p>
                    )}
                  </div>
                </td>
                <td className="px-4 py-3">
                  <StatusBadge status={doc.status} />
                </td>
                <td className="px-4 py-3 text-right tabular-nums text-gray-700">
                  {doc.pageCount ?? '—'}
                </td>
                <td className="whitespace-nowrap px-4 py-3 text-gray-500">
                  <time dateTime={doc.uploadedAt}>{formatDateTime(doc.uploadedAt)}</time>
                </td>
                <td className="px-4 py-2 text-right">
                  <button
                    type="button"
                    onClick={() => onDelete(doc)}
                    disabled={busy || deleting}
                    title={busy ? 'You can delete it once processing has finished' : undefined}
                    className="cursor-pointer rounded-md px-2 py-1 text-sm font-medium text-red-700 hover:bg-red-50 disabled:cursor-not-allowed disabled:bg-transparent disabled:text-gray-400"
                  >
                    {deleting ? 'Deleting…' : 'Delete'}
                    <span className="sr-only"> {doc.filename}</span>
                  </button>
                </td>
              </tr>
            )
          })}
        </tbody>
      </table>
    </div>
  )
}
```

- **Disabled while Uploaded or Processing**, matching the 409 rule, so the button can't even be clicked. The `title` shows why when you hover over it.
- **`sr-only` filename:** a screen reader hears "Delete contract.pdf" instead of a column of identical "Delete" buttons. On screen it still just says Delete.
- **The table only reports the click** through `onDelete`. The page owns the list, so the page does the deleting.

## Step 9: Replace `frontend/src/pages/DocumentsPages.tsx`

```tsx
import { useEffect, useState } from 'react'
import { getErrorMessage } from '../api/client'
import { deleteDocument, isInProgress, listDocuments } from '../api/documents'
import type { DocumentResponse } from '../api/types'
import DocumentsTable from '../components/DocumentsTable'
import UploadPanel from '../components/UploadPanel'

// How long to wait before asking the backend again while a document is still being processed
const POLL_INTERVAL_MS = 2000

export default function DocumentsPage() {
  const [documents, setDocuments] = useState<DocumentResponse[] | null>(null)
  const [error, setError] = useState<string | null>(null)
  // Changing this number re-runs the effect below, which loads the list again
  const [reloadKey, setReloadKey] = useState(0)
  // Ids whose DELETE request hasn't finished yet. A Set, because you can delete several at once.
  const [deletingIds, setDeletingIds] = useState<ReadonlySet<number>>(new Set())
  const [deleteError, setDeleteError] = useState<string | null>(null)

  useEffect(() => {
    const controller = new AbortController()
    let timer: number | undefined

    function load() {
      listDocuments(controller.signal)
        .then((docs) => {
          setDocuments(docs)
          setError(null)
          // Still working on something? Ask again in a moment.
          if (docs.some(isInProgress)) {
            timer = window.setTimeout(load, POLL_INTERVAL_MS)
          }
        })
        .catch((err) => {
          if (!controller.signal.aborted) setError(getErrorMessage(err))
        })
    }

    load()

    // Runs when the page unmounts and before each reload: cancel the request and the next poll
    return () => {
      controller.abort()
      clearTimeout(timer)
    }
  }, [reloadKey])

  function reload() {
    setReloadKey((key) => key + 1)
  }

  async function handleDelete(doc: DocumentResponse) {
    // confirm() looks plain, but it already works with the keyboard and screen readers
    if (!window.confirm(`Delete "${doc.filename}"?\n\nIts file and chunks are removed too. This can't be undone.`)) {
      return
    }

    setDeleteError(null)
    setDeletingIds((current) => new Set(current).add(doc.id))
    try {
      await deleteDocument(doc.id)
      // Take the row away now instead of waiting for the reload below
      setDocuments((current) => current?.filter((d) => d.id !== doc.id) ?? null)
    } catch (err) {
      setDeleteError(`Could not delete "${doc.filename}": ${getErrorMessage(err)}`)
    } finally {
      setDeletingIds((current) => {
        const next = new Set(current)
        next.delete(doc.id)
        return next
      })
      // Success or not, ask the server what's really there now. This also cancels a poll
      // that was sent before the delete, which would otherwise bring the row back.
      reload()
    }
  }

  return (
    <>
      <div className="flex items-start justify-between gap-4">
        <div>
          <h1 className="text-2xl font-semibold">Documents</h1>
          <p className="mt-1 text-sm text-gray-500">Your PDFs and whether they're ready for questions.</p>
        </div>
        <button
          type="button"
          onClick={reload}
          className="cursor-pointer rounded-md border border-gray-300 bg-white px-3 py-1.5 text-sm font-medium text-gray-700 hover:bg-gray-50"
        >
          Refresh
        </button>
      </div>

      <UploadPanel onUploaded={reload} />

      {error && (
        <p role="alert" className="mt-6 rounded-md bg-red-50 p-3 text-sm text-red-700">
          {error}
        </p>
      )}

      {deleteError && (
        <div role="alert" className="mt-6 flex items-start justify-between gap-4 rounded-md bg-red-50 p-3 text-sm text-red-700">
          <p>{deleteError}</p>
          <button
            type="button"
            onClick={() => setDeleteError(null)}
            className="shrink-0 cursor-pointer font-medium hover:text-red-900"
          >
            Dismiss
          </button>
        </div>
      )}

      {documents === null && !error && (
        <p role="status" className="mt-6 text-sm text-gray-500">
          Loading documents…
        </p>
      )}

      {documents && documents.length === 0 && !error && (
        <div className="mt-6 rounded-lg border border-dashed border-gray-300 px-6 py-12 text-center">
          <p className="font-medium text-gray-900">No documents yet</p>
          <p className="mt-1 text-sm text-gray-500">Upload a PDF and it will show up here.</p>
        </div>
      )}

      {documents && documents.length > 0 && (
        <DocumentsTable documents={documents} deletingIds={deletingIds} onDelete={handleDelete} />
      )}
    </>
  )
}
```

- **Why `reload()` even after a successful delete:** while something is processing, the page polls. A GET sent just before your DELETE can arrive just after it, carrying the old list, and put the row back. `reload()` cancels that GET through the effect's cleanup, then loads a fresh list.
- **Why `deleteError` is separate from `error`:** every poll calls `setError(null)`, which would wipe a delete error within 2 s, before you could read it.
- **If the document is already gone** (deleted in another tab or with curl), you get "Could not delete …: Document N not found", and the reload removes the stale row.

## Step 10: Check and test the frontend

```powershell
cd frontend
npm run build
npm run lint
```

Your running dev server picks up the changes. Open http://localhost:5173/documents with DevTools → Network open.

- [ ] The old stuck documents now show Failed with "Processing was interrupted…", and Network is quiet: no more GET every 2 s.
- [ ] **Cancel:** click Delete, then Cancel. No request appears.
- [ ] **OK:** the button says "Deleting…" and the row disappears. Network shows `OPTIONS` (the preflight, because DELETE isn't a "simple" method), then `DELETE` 204, then a `GET`.
- [ ] **While processing:** drop in a PDF. Its Delete stays grey until it's Ready.
- [ ] **Stale row:** delete a document with curl, then click its Delete on the page without refreshing. You get the red "not found" banner and the row goes away. Dismiss closes the banner.
- [ ] **Backend stopped:** click Delete. You get "Cannot reach the server…" and the row stays.
- [ ] **Keyboard:** Tab to a Delete button. Enter opens the dialog and Esc cancels it.
- [ ] Optional cleanup: delete old test documents you don't need. The Ready ones below id 68 have no chunks, so they can't answer anything.

## Two optional experiments

**1. Watch the rollback.** Make the `documents` delete fail on purpose, then check that the chunks survive:

```powershell
docker exec -it ragdocqa-db psql -U ragdocqa -d ragdocqa
```

```sql
CREATE FUNCTION block_delete() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN RAISE EXCEPTION 'blocked for a test'; END $$;
CREATE TRIGGER block_delete BEFORE DELETE ON documents FOR EACH ROW EXECUTE FUNCTION block_delete();
```

Now delete a Ready document that has chunks from the page. You'll get "Something went wrong" (a 500). Back in psql:

```sql
SELECT count(*) FROM vector_store WHERE metadata->>'documentId' = '95';  -- the id you tried
DROP TRIGGER block_delete ON documents;
DROP FUNCTION block_delete();
\q
```

The chunks are all still there, and so is the file. The chunk DELETE really ran first: JdbcTemplate sends it at once, while Hibernate sends the `documents` DELETE only at commit. The trigger failed that second DELETE, and the rollback undid both. **Run the two DROP lines**, or every delete will keep failing.

**2. A locked file.** Windows won't delete a file that another program has open:

```powershell
$id = 95
$f = [System.IO.File]::Open((Resolve-Path "backend\uploads\$id.pdf").Path, 'Open', 'Read', 'None')
curl.exe -i -X DELETE "http://localhost:8080/api/documents/$id"
$f.Close()
```

You still get 204: the document is gone, the backend logs a WARN, and the PDF stays behind in `uploads`. That's the "file goes last" trade-off in action. Delete the leftover file by hand afterwards.

## Two things to know

- **The startup fix assumes one backend per database.** That's true now, and later on Render or Railway with one instance. But `mvnw test` starts a second copy of the app (`BackendApplicationTests`) on the same database, and that copy runs the fix too. If your real backend is processing a PDF at that moment, the test marks it Failed. Don't run the tests during an upload.
- **Chat history keeps its sources.** `messages.sources` stores copies of the filename, page and text, not links, so old answers still show a deleted document's citations. A new question that names a deleted `documentId` gets a 404 from `SearchService`.

## Questions to answer when you're done

1. Why is the PDF deleted after the commit, not before?
2. What exactly would go wrong if the backend let you delete a Processing document?
3. The row is already removed from state after a successful delete. Why call `reload()` too?

## Commit

```powershell
git add backend/src frontend/src notes/day-33-delete.md
git commit -m "Day 33: delete a document with its chunks and file, mark interrupted documents FAILED on startup"
```

---

## What was checked before you got this

The code above was built and run in scratch copies; your repo and data were not changed (only counts were read from your database).

- **Backend**, against a temporary pgvector database plus your Ollama:
  - Deleting right after an upload gave 409.
  - Deleting a Ready document gave 204. Its 13 chunks were gone, the other document's chunk was untouched, and the file was gone. Deleting again gave 404, `abc` gave 400, and a Failed document gave 204.
  - With experiment 1's trigger, the delete gave 500, and the chunk, the row and the file were all still there.
  - After a restart, a Processing and an Uploaded document both became Failed with the message, and the leftover chunk was deleted.
  - With the file locked, the delete gave 204 with a WARN, and the file stayed. The DELETE preflight from the frontend's address was allowed.
- **Frontend:** `npm run build` and `npm run lint` passed. In a headless Edge browser against that backend:
  - The Processing row's button was disabled and opened no dialog.
  - Cancel sent nothing.
  - OK showed "Deleting…", then the row went away and polling didn't bring it back.
  - The network calls were `OPTIONS` 200, then `DELETE` 204.
  - A stale row showed the 404 banner, and Dismiss closed it.
- **Not tested:** your own backend and database. Steps 6 and 10 cover those.
