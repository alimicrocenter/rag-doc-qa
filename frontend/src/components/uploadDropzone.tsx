import { useEffect, useState } from "react"
import { MAX_PAGES, MAX_UPLOAD_MB } from '../api/documents'

type UploadDropzoneProps = {  
    onFiles: (files: File[]) => void
}

export default function UploadDropzone({ onFiles }: UploadDropzoneProps) {  
    const [dragging, setDragging] = useState(false)

    useEffect(() => {  
        function cancelFileDrop(e: DragEvent) {  
            if(e.dataTransfer?.types.includes('Files')) e.preventDefault()
        }

        window.addEventListener('dragover', cancelFileDrop)
        window.addEventListener('drop', cancelFileDrop)

        return () => {  
            window.removeEventListener('dragover', cancelFileDrop)
            window.removeEventListener('drop', cancelFileDrop)
        }
    }, [])

    return (  
        <label 
        onDragOver={(e) => {  
            e.preventDefault()
            setDragging(true)
        }}
        onDragLeave={(e) => {  
            if(!e.currentTarget.contains(e.relatedTarget as Node | null)) setDragging(false)
        }}
    onDrop={(e) => {  
        e.preventDefault()
        setDragging(false)
        onFiles(Array.from(e.dataTransfer.files))
    }}
    className={  
        'mt-6 flex cursor-pointer flex-col items-center rounded-lg border-2 border-dashed px-6 py-10 text-center transition-colors '
        +
        'has-focus-visible:outline-2 has-focus-visible:outline-offset-2 has-focus-visible:outline-teal-600 '
        + (dragging ? 'border-teal-500 bg-teal-50' : 'border-gray-300 bg-white hover:border-gray-400')
    }
    >
        <input 
        type="file"
        accept="application/pdf,.pdf"
        multiple
        className="sr-only"
        onChange={(e) => {  
            onFiles(Array.from(e.target.files ?? []))
            e.target.value = ''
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
      <span className="mt-1 text-xs text-gray-500">PDF only, up to {MAX_UPLOAD_MB} MB and {MAX_PAGES} pages each</span>
        </label>
    )
}