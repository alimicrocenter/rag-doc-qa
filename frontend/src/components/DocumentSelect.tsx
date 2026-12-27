import { useEffect, useState } from "react"
import type { DocumentResponse } from "../api/types"
import { listDocuments } from "../api/documents"
import { getErrorMessage } from "../api/client"
import { formatDateTime } from "../utils/format"
import {Link} from "react-router"

const MAX_DOCUMENTS = 4

type DocumentSelectProps = {  
    value: number[] 
    onChange: (documentId: number[]) => void
}

export default function DocumentSelect({value, onChange}: DocumentSelectProps){  
    const [documents, setDocuments] = useState<DocumentResponse[] | null>(null)
    const [error, setError] = useState<string | null>(null)


    useEffect(() => {  
        const controller = new AbortController()
        listDocuments(controller.signal)
        .then((docs) => setDocuments(docs.filter((doc) => doc.status === 'READY')))
        .catch((err) => {  
            if(!controller.signal.aborted) setError(getErrorMessage(err))
        })
    return () => controller.abort()
    }, [])

    function toggle(id: number) {  
        onChange(value.includes(id) ? value.filter((other) => other !== id) : [...value, id])
    }

    const first = documents?.find((doc) => doc.id === value[0])
    const label = value.length > 1 ? `${value.length} documents` : (first?.filename ?? 'All documents')

    return (
        <div className="text-sm text-gray-700">
            {/* This button opens the box below. The browser closes the box on Esc or a click outside. */}
            <button
                type="button"
                popoverTarget="document-list"
                className="flex w-72 cursor-pointer justify-between gap-1 rounded-md border border-gray-300 bg-white px-3 py-2 hover:bg-gray-50"
            >
                <span className="truncate">Ask about: {label}</span>
                <span aria-hidden="true">▾</span>
            </button>

            <div
                id="document-list"
                popover="auto"
                role="group"
                aria-label="Documents to ask about"
                className="m-auto max-h-80 w-72 rounded-md border border-gray-300 bg-white p-2 accent-teal-600 shadow-lg [position-area:bottom]"
            >
                <label className="flex gap-2 rounded p-2 hover:bg-gray-50">
                    <input type="checkbox" checked={value.length === 0} onChange={() => onChange([])} />
                    All documents
                </label>
                <p className="border-t border-gray-200 p-2 text-xs text-gray-500">
                    Or choose up to {MAX_DOCUMENTS} to compare them:
                </p>
                {documents?.map((doc) => (
                    <label key={doc.id} className="flex gap-2 rounded p-2 hover:bg-gray-50 has-disabled:opacity-50">
                        <input
                            type="checkbox"
                            checked={value.includes(doc.id)}
                            disabled={value.length === MAX_DOCUMENTS && !value.includes(doc.id)}
                            onChange={() => toggle(doc.id)}
                        />
                        <span className="wrap-anywhere">
                            {doc.filename}
                            <span className="block text-xs text-gray-500">{formatDateTime(doc.uploadedAt)}</span>
                        </span>
                    </label>
                ))}
            </div>

            {documents?.length === 0 && (
                <p className="mt-1 text-xs text-gray-500">
                    No documents are ready yet. <Link to="/documents" className="font-medium text-teal-700 underline">
                    Upload a PDF</Link>
                </p>
            )}
            {error && (
                <p role="alert" className="mt-1 text-xs text-red-700">
                    {error}
                </p>
            )}
        </div>
    )

}