import { useEffect, useState } from 'react'
import { getErrorMessage } from '../api/client'
import { listDocuments } from '../api/documents'
import type { DocumentResponse } from '../api/types'

export default function DocumentsPage() {
  const [documents, setDocuments] = useState<DocumentResponse[] | null>(null)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    const controller = new AbortController()

    listDocuments(controller.signal)
      .then(setDocuments)
      .catch((err) => {
        if (!controller.signal.aborted) setError(getErrorMessage(err))
      })

    // Runs when the page unmounts: cancel the request if it's still going
    return () => controller.abort()
  }, [])

  return (
    <>
      <h1 className="text-2xl font-semibold">Documents</h1>

      {error && <p className="mt-4 rounded-md bg-red-50 p-3 text-sm text-red-700">{error}</p>}

      {!error && documents === null && <p className="mt-4 text-gray-500">Loading…</p>}

      {documents && (
        <>
          <p className="mt-4 text-gray-600">Connected to the backend: {documents.length} documents.</p>
          <ul className="mt-2 list-disc pl-5 text-sm">
            {documents.map((doc) => (
              <li key={doc.id}>
                {doc.filename} · {doc.status}
              </li>
            ))}
          </ul>
        </>
      )}
    </>
  )
}