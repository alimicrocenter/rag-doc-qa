# Day 32: Upload with drag and drop, a progress bar, and polling until READY

RAG Doc Q&A · Week 5 (React, part 1) · written 13 Dec 2026

> **Plan item:** Upload: drag and drop, progress bar, poll until status is READY.

**What you'll build:** a drop zone at the top of the Documents page. Each file gets its own progress bar while it uploads. When it finishes, the document appears in the table and its badge changes from Uploaded to Processing to Ready (or Failed) without you pressing Refresh.

**No backend changes today.** `POST /api/documents` from Week 2 already does the work: it takes the multipart `file`, returns 202 and processes in the background.

**Already checked:** this code was built and tested in a scratch copy of the frontend before you got it. The details, and what still needs your real backend, are in the last section.

## How the pieces fit together

```text
UploadDropzone      drag and drop, or click to choose
   │  onFiles(files)
   ▼
UploadPanel         checks each file, uploads it, shows a progress row
   │  uploadDocument()  ──►  POST /api/documents  →  202, status UPLOADED
   │  onUploaded()
   ▼
DocumentsPage       reloads the list, then asks GET /api/documents every 2 s
                    while any document is UPLOADED or PROCESSING
```

| File | What changes |
| --- | --- |
| `frontend/src/api/documents.ts` | Add `MAX_UPLOAD_MB` and `uploadDocument()` |
| `frontend/src/utils/format.ts` | Add `formatFileSize()` |
| `frontend/src/components/UploadDropzone.tsx` | New: the drop zone |
| `frontend/src/components/UploadPanel.tsx` | New: upload state and progress rows |
| `frontend/src/pages/DocumentsPages.tsx` | Show the panel, and poll while documents are processing |

---

## Step 1: Add the upload call to `frontend/src/api/documents.ts`

Replace the whole file:

```ts
import { api } from './client'
import type { DocumentResponse } from './types'

// Same limit as spring.servlet.multipart.max-file-size in the backend's application.properties
export const MAX_UPLOAD_MB = 20

export async function listDocuments(signal?: AbortSignal): Promise<DocumentResponse[]> {
  const response = await api.get<DocumentResponse[]>('/api/documents', { signal })
  return response.data
}

export async function getDocument(id: number, signal?: AbortSignal): Promise<DocumentResponse> {
  const response = await api.get<DocumentResponse>(`/api/documents/${id}`, { signal })
  return response.data
}

// Sends one PDF as multipart/form-data. onProgress gets a number from 0 to 100 as the bytes go up.
export async function uploadDocument(
  file: File,
  onProgress: (percent: number) => void,
): Promise<DocumentResponse> {
  const form = new FormData()
  form.append('file', file) // 'file' must match @RequestParam("file") in DocumentController

  // No Content-Type header here: the browser sets multipart/form-data with the right boundary itself
  const response = await api.post<DocumentResponse>('/api/documents', form, {
    // A big file on a slow connection can need more than the client's 30 s default
    timeout: 10 * 60_000,
    onUploadProgress: (event) => {
      if (event.total) onProgress(Math.round((event.loaded / event.total) * 100))
    },
  })
  return response.data
}
```

- **`FormData`** builds the same multipart body Postman sent.
- **Don't set `Content-Type` yourself.** The browser adds the `boundary=…` that Spring needs to split the parts.
- **`onUploadProgress`** makes the browser send a CORS preflight (`OPTIONS`) before the POST. Your `CorsConfig` already allows POST, so nothing changes there.

## Step 2: Add a size formatter to `frontend/src/utils/format.ts`

Add this at the end of the file:

```ts
// 830 -> "830 B", 1536 -> "1.5 KB", 2_400_000 -> "2.3 MB"
export function formatFileSize(bytes: number): string {
  if (bytes < 1024) return `${bytes} B`
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`
}
```

## Step 3: New file `frontend/src/components/UploadDropzone.tsx`

```tsx
import { useEffect, useState } from 'react'
import { MAX_UPLOAD_MB } from '../api/documents'

type UploadDropzoneProps = {
  onFiles: (files: File[]) => void
}

export default function UploadDropzone({ onFiles }: UploadDropzoneProps) {
  const [dragging, setDragging] = useState(false)

  // A file dropped anywhere else on the page would make the browser open it and leave the app,
  // uploads in progress included. Cancelling file drags on the whole window stops that.
  useEffect(() => {
    function cancelFileDrop(e: DragEvent) {
      if (e.dataTransfer?.types.includes('Files')) e.preventDefault()
    }

    window.addEventListener('dragover', cancelFileDrop)
    window.addEventListener('drop', cancelFileDrop)
    return () => {
      window.removeEventListener('dragover', cancelFileDrop)
      window.removeEventListener('drop', cancelFileDrop)
    }
  }, [])

  return (
    // Clicking anywhere in a <label> clicks the input inside it, which opens the file picker
    <label
      onDragOver={(e) => {
        e.preventDefault() // tells the browser you can drop here
        setDragging(true)
      }}
      onDragLeave={(e) => {
        // dragleave also fires when the pointer moves onto a child element, so ignore those
        if (!e.currentTarget.contains(e.relatedTarget as Node | null)) setDragging(false)
      }}
      onDrop={(e) => {
        e.preventDefault() // stop the browser from opening the file itself
        setDragging(false)
        onFiles(Array.from(e.dataTransfer.files))
      }}
      className={
        'mt-6 flex cursor-pointer flex-col items-center rounded-lg border-2 border-dashed px-6 py-10 text-center transition-colors ' +
        'has-focus-visible:outline-2 has-focus-visible:outline-offset-2 has-focus-visible:outline-teal-600 ' +
        (dragging ? 'border-teal-500 bg-teal-50' : 'border-gray-300 bg-white hover:border-gray-400')
      }
    >
      <input
        type="file"
        accept="application/pdf,.pdf"
        multiple
        className="sr-only"
        onChange={(e) => {
          onFiles(Array.from(e.target.files ?? []))
          e.target.value = '' // so choosing the same file again still fires onChange
        }}
      />
      <svg
        aria-hidden="true"
        viewBox="0 0 24 24"
        fill="none"
        stroke="currentColor"
        strokeWidth={1.5}
        className={'size-8 ' + (dragging ? 'text-teal-600' : 'text-gray-400')}
      >
        <path
          strokeLinecap="round"
          strokeLinejoin="round"
          d="M3 16.5v2.25A2.25 2.25 0 0 0 5.25 21h13.5A2.25 2.25 0 0 0 21 18.75V16.5m-13.5-9L12 3m0 0 4.5 4.5M12 3v13.5"
        />
      </svg>
      <span className="mt-3 text-sm font-medium text-gray-900">
        {dragging ? 'Drop to upload' : 'Drag PDFs here, or click to choose'}
      </span>
      <span className="mt-1 text-xs text-gray-500">PDF only, up to {MAX_UPLOAD_MB} MB each</span>
    </label>
  )
}
```

- **The three drag events:**
  - `dragover` must call `preventDefault()`, or the browser won't allow a drop.
  - `drop` must call it too, or the browser opens the PDF itself.
  - `dragleave` also fires when you move onto the icon or text inside the box. The `contains(relatedTarget)` check ignores those, so the highlight doesn't flicker.
- **The hidden input:** the `<label>` wraps an `sr-only` input. That's how clicking anywhere opens the picker and Tab still reaches it. `has-focus-visible:` draws the focus ring on the whole box.
- **`accept` only filters the picker.** Dropped files skip it, which is why the next file checks every file.

## Step 4: New file `frontend/src/components/UploadPanel.tsx`

```tsx
import { useRef, useState } from 'react'
import { getErrorMessage } from '../api/client'
import { MAX_UPLOAD_MB, uploadDocument } from '../api/documents'
import { formatFileSize } from '../utils/format'
import UploadDropzone from './UploadDropzone'

type Upload = {
  id: number
  file: File
  progress: number // 0 to 100
  error: string | null
}

// The backend checks these too. Checking here first gives a clear message before any bytes are sent.
function checkFile(file: File): string | null {
  const isPdf = file.type === 'application/pdf' || file.name.toLowerCase().endsWith('.pdf')
  if (!isPdf) return 'Only PDF files are allowed'
  if (file.size === 0) return 'File is empty'
  if (file.size > MAX_UPLOAD_MB * 1024 * 1024) return `File is larger than ${MAX_UPLOAD_MB} MB`
  return null
}

type UploadPanelProps = {
  onUploaded: () => void
}

export default function UploadPanel({ onUploaded }: UploadPanelProps) {
  const [uploads, setUploads] = useState<Upload[]>([])
  // Gives each upload its own key. A ref keeps its value between renders without causing one.
  const nextId = useRef(1)

  // Several uploads change state at once, from async code, so always update from `current`,
  // the latest state, never from the `uploads` this render happened to see.
  function updateUpload(id: number, changes: Partial<Upload>) {
    setUploads((current) => current.map((u) => (u.id === id ? { ...u, ...changes } : u)))
  }

  function removeUpload(id: number) {
    setUploads((current) => current.filter((u) => u.id !== id))
  }

  async function startUpload(file: File) {
    const id = nextId.current++
    const error = checkFile(file)
    setUploads((current) => [...current, { id, file, progress: 0, error }])
    if (error) return

    try {
      await uploadDocument(file, (progress) => updateUpload(id, { progress }))
      removeUpload(id) // from here on the table shows it, with its status badge
      onUploaded()
    } catch (err) {
      updateUpload(id, { error: getErrorMessage(err) })
    }
  }

  function handleFiles(files: File[]) {
    // Each file uploads on its own, at the same time as the others
    for (const file of files) startUpload(file)
  }

  return (
    <>
      <UploadDropzone onFiles={handleFiles} />

      {uploads.length > 0 && (
        <ul className="mt-4 space-y-2">
          {uploads.map((upload) => (
            <UploadRow key={upload.id} upload={upload} onDismiss={() => removeUpload(upload.id)} />
          ))}
        </ul>
      )}
    </>
  )
}

type UploadRowProps = {
  upload: Upload
  onDismiss: () => void
}

function UploadRow({ upload, onDismiss }: UploadRowProps) {
  const { file, progress, error } = upload

  return (
    <li className="rounded-lg border border-gray-200 bg-white px-4 py-3">
      <div className="flex items-center justify-between gap-4">
        <p className="truncate text-sm font-medium text-gray-900" title={file.name}>
          {file.name}
        </p>
        {error ? (
          <button
            type="button"
            onClick={onDismiss}
            aria-label={`Dismiss ${file.name}`}
            className="shrink-0 cursor-pointer text-xs font-medium text-gray-500 hover:text-gray-900"
          >
            Dismiss
          </button>
        ) : (
          <span className="shrink-0 text-xs tabular-nums text-gray-500">
            {formatFileSize(file.size)} · {progress}%
          </span>
        )}
      </div>

      {error ? (
        <p role="alert" className="mt-1 text-xs text-red-700">
          {error}
        </p>
      ) : (
        <div
          role="progressbar"
          aria-label={`Uploading ${file.name}`}
          aria-valuemin={0}
          aria-valuemax={100}
          aria-valuenow={progress}
          className="mt-2 h-1.5 overflow-hidden rounded-full bg-gray-100"
        >
          <div
            className="h-full rounded-full bg-teal-600 transition-[width] duration-200 motion-reduce:transition-none"
            style={{ width: `${progress}%` }}
          />
        </div>
      )}
    </li>
  )
}
```

- **One row per file.** While uploading it shows a progress bar. On success the row disappears and `onUploaded()` tells the page to reload; the table takes over from there. On failure the row shows the error and a Dismiss button.
- **Functional updates (`setUploads(current => …)`).** Three uploads finishing at once would otherwise overwrite each other's changes. This is the main React lesson today.

## Step 5: Poll in `frontend/src/pages/DocumentsPages.tsx`

Replace the whole file:

```tsx
import { useEffect, useState } from 'react'
import { getErrorMessage } from '../api/client'
import { listDocuments } from '../api/documents'
import type { DocumentResponse } from '../api/types'
import DocumentsTable from '../components/DocumentsTable'
import UploadPanel from '../components/UploadPanel'

// How long to wait before asking the backend again while a document is still being processed
const POLL_INTERVAL_MS = 2000

function isInProgress(doc: DocumentResponse): boolean {
  return doc.status === 'UPLOADED' || doc.status === 'PROCESSING'
}

export default function DocumentsPage() {
  const [documents, setDocuments] = useState<DocumentResponse[] | null>(null)
  const [error, setError] = useState<string | null>(null)
  // Changing this number re-runs the effect below, which loads the list again
  const [reloadKey, setReloadKey] = useState(0)

  useEffect(() => {
    const controller = new AbortController()
    let timer: number | undefined

    function load() {
      listDocuments(controller.signal)
        .then((docs) => {
          setDocuments(docs)
          setError(null)
          // Still working on something? Ask again in a moment.
          // Once every document is READY or FAILED, the polling stops.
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

      {documents && documents.length > 0 && <DocumentsTable documents={documents} />}
    </>
  )
}
```

- **The polling loop:** `load()` schedules itself again while any document is Uploaded or Processing, and stops when all are Ready or Failed. The cleanup cancels both the request and the timer, so leaving the page stops polling.
- **Why poll the list, not `getDocument(id)`:** one request covers every document, including ones that were already processing when you opened the page.
- **Why reload after an upload:** instead of adding the returned document to state, a fresh request is sure to include it, and that also starts the polling.

## Step 6: Check and test

```powershell
cd frontend
npm run build
npm run lint
npm run dev
```

Start Postgres, Ollama and the backend as usual, then open http://localhost:5173/documents with DevTools → Network open.

- [ ] **Drag highlight:** drag a PDF over the box. It turns teal, says "Drop to upload", and doesn't flicker over the icon or text.
- [ ] **Happy path:** drop it. A progress row appears and then goes away, and the table shows Uploaded → Processing (pulsing) → Ready with a page count, without Refresh.
- [ ] **Network tab:** you should see `OPTIONS`, then `POST /api/documents` (202), then `GET /api/documents` every 2 s. The GETs stop when everything is Ready or Failed.
- [ ] **See the bar move:** set Network throttling to **3G** and upload a 1–5 MB PDF. Locally it's otherwise instant; in my test, 3 MB at 256 KB/s took about 12 s.
- [ ] **Picker:** click the box and choose a PDF. Choosing the same file again uploads it again.
- [ ] **Keyboard:** Tab to the box. It gets a teal ring, and Enter or Space opens the picker.
- [ ] **Errors:**
  - A `.txt` shows "Only PDF files are allowed" at once, with no request sent.
  - A `.txt` renamed to `.pdf` shows the same text, this time from your backend's 400.
  - A PDF over 20 MB shows "File is larger than 20 MB".
  - Dismiss removes the row.
- [ ] **Drop outside the box:** drop a file on the sidebar. Nothing happens and the app stays open.
- [ ] **Leaving the page:** upload, then switch to Chat right away. The GETs stop. Come back and they resume until the document is done.

## Two things to know

- **20 MB is set in two places:** `MAX_UPLOAD_MB` and `spring.servlet.multipart.max-file-size`. Keep them equal. The client check matters: for a file far over the limit, Tomcat can drop the connection before Spring's 413 error arrives, and you'd see "Cannot reach the server" instead.
- **Restarting the backend mid-processing leaves documents stuck.** Anything Uploaded or Processing stays that way in the database (the in-memory queue is lost), so the page keeps polling every 2 s while it's open. A good Day 35 buffer task: on startup, mark those documents FAILED or queue them again.

## Commit

```powershell
git add frontend/src
git commit -m "Day 32: drag-and-drop PDF upload with progress bar, poll until READY"
```

---

## What was checked before you got this

The code above was built in a scratch copy of the frontend; your repo was not changed.

- `npm run build` and `npm run lint` passed.
- Headless Chrome, driving real browser drag events, against a mock of your API (same JSON shapes, a slowed-down upload, and one document processed at a time like your executor):
  - The drop zone stayed highlighted over its icon and text, and cleared when the drag left it.
  - Seven files dropped at once: the three real PDFs uploaded with progress bars. The `.txt`, the 25 MB PDF and the empty PDF got their messages without any request; the fake `.pdf` got the server's 400 message.
  - A file dropped on the sidebar did nothing: no navigation, no upload.
  - The table went Uploaded → Processing → Ready or Failed without Refresh. The list was fetched about every 2 s, and not at all once everything was done.
  - Switching to Chat stopped the requests; coming back resumed them until done.
  - Choosing the same file twice with the picker uploaded it twice.
  - With the upload throttled to 256 KB/s, a 3 MB PDF took about 12 s and the bar moved steadily.
- **Not tested:** your real Spring backend, Postgres and Ollama, which weren't running. Step 6 covers that.
