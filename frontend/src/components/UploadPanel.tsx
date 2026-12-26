import { useRef, useState } from "react"
import { MAX_UPLOAD_MB, uploadDocument } from "../api/documents"
import { formatFileSize } from "../utils/format"
import { getErrorMessage } from "../api/client"
import UploadDropzone from "./uploadDropzone"
import demoPdf from "../assets/brewmaster-manual.pdf"


type Upload = {  
    id: number
    file:File 
    progress: number 
    error: string | null 
}

function checkFile(file: File): string | null {  
    const isPdf = file.type === 'application/pdf' || file.name.toLowerCase().endsWith('.pdf')
    if(!isPdf) return 'Only PDF files are allowed'
    if(file.size === 0) return 'File is empty'
    if(file.size > MAX_UPLOAD_MB * 1024 * 1024) return `File is larger than ${MAX_UPLOAD_MB} MB`
    return null 
}

type UploadPanelProps = {  
    onUploaded: () => void 
    showDemo: boolean
}

export default function UploadPanel({ onUploaded, showDemo }: UploadPanelProps) {  

    const [uploads, setUploads] = useState<Upload[]>([])
    const [demoBusy, setDemoBusy] = useState(false)

    const nextId = useRef(1)

    function updateUpload(id: number, changes: Partial<Upload>) {  
        setUploads((current) => current.map((u) => (u.id === id ? { ...u, ...changes} : u)))
    }

    function removeUpload(id: number){  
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

  // The demo PDF goes through the same upload as any other file
  async function uploadDemo() {
    setDemoBusy(true)
    try {
      const response = await fetch(demoPdf)
      await startUpload(new File([await response.blob()], 'brewmaster-manual.pdf', { type: 'application/pdf' }))
    } finally {
      setDemoBusy(false)
    }
  }

  return (
    <>
      <UploadDropzone onFiles={handleFiles} />

      {showDemo && (
        <p className="mt-3 text-center text-sm text-gray-600">
          No PDF at hand?{' '}
          <button type="button" onClick={uploadDemo} disabled={demoBusy} className="cursor-pointer font-medium text-teal-700 underline">
            Use the demo PDF
          </button>
        </p>
      )}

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