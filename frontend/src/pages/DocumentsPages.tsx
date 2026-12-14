import { useEffect, useState } from 'react'
import { getErrorMessage } from '../api/client'
import { deleteDocument, listDocuments } from '../api/documents'
import type { DocumentResponse } from '../api/types'
import DocumentsTable from '../components/DocumentsTable'
import UploadPanel from '../components/UploadPanel'

const POLL_INTERVAL_MS = 2000

function isInProgress(doc: DocumentResponse): boolean {  
  return doc.status === 'UPLOADED' || doc.status === 'PROCESSING'
}

export default function DocumentsPage() {
  const [documents, setDocuments] = useState<DocumentResponse[] | null>(null)
  const [error, setError] = useState<string | null>(null)
  // Changing this number re-runs the effect below, which loads the list again
  const [reloadKey, setReloadKey] = useState(0)

  const [deletingIds, setDeletingIds] = useState<ReadonlySet<number>>(new Set())
  const [deleteError, setDeleteError] = useState<string | null>(null)

  useEffect(() => {
    const controller = new AbortController()
    let timer: number | undefined

    function load(){
    listDocuments(controller.signal)
      .then((docs) => {
        setDocuments(docs)
        setError(null)

        if(docs.some(isInProgress)) {  
          timer = window.setTimeout(load, POLL_INTERVAL_MS)
        }
      })
      .catch((err) => {
        if (!controller.signal.aborted) setError(getErrorMessage(err))
      })
  }

  load()

    // Runs when the page unmounts and before each reload: cancel the request if it's still going
    return () => { 
      controller.abort()  
      clearTimeout(timer)
    }
  }, [reloadKey])

  function reload() {  
    setReloadKey((key) => key + 1)
  }

  async function handleDelete(doc: DocumentResponse) {  
    if(!window.confirm(`Delete "${doc.filename}"?\n\nIts file and chunks are removed too. This can't be undone`)){  
      return 
    }

    setDeleteError(null)
    setDeletingIds((current) => new Set(current).add(doc.id))
    try{
      await deleteDocument(doc.id)

      setDocuments((current) => current?.filter((d) => d.id !== doc.id) ?? null)
    }
    catch(err){
      setDeleteError(`Could not delete "${doc.filename}": ${getErrorMessage(err)}`)
    } finally {  
      setDeletingIds((current) => { 
        const next = new Set(current)
        next.delete(doc.id)
        return next 
      })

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
