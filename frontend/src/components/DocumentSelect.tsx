import { useEffect, useState } from "react"
import type { DocumentResponse } from "../api/types"
import { listDocuments } from "../api/documents"
import { getErrorMessage } from "../api/client"
import { formatDateTime } from "../utils/format"
import {Link} from "react-router"

type DocumentSelectProps = {  
    value: number | null 
    onChange: (documentId: number | null) => void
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

    return(  
        <div className="text-sm">
            <label className="flex items-center gap-2 text-gray-600">
                Ask about
                <select value={value ?? ''} onChange={(e) => onChange(e.target.value ? Number(e.target.value) : null)} 
                className="max-w-64 rounded-md border border-gray-300 bg-white px-2 py-1.5 text-gray-500 text-base">
                    <option value="">All documents</option>
                    {documents?.map((doc) => (  
                        <option key={doc.id} value={doc.id}>
                          {doc.filename} · {formatDateTime(doc.uploadedAt)}
                        </option>
                    ))}
                </select>
            </label>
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