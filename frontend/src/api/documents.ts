
import { api } from './client'
import type { DocumentResponse } from './types'

// Same limits as the backend (application.properties)
export const MAX_UPLOAD_MB = 20
export const MAX_PAGES = 300

export async function listDocuments(signal?: AbortSignal): Promise<DocumentResponse[]> {
  const response = await api.get<DocumentResponse[]>('/api/documents', { signal })
  return response.data
}

export async function getDocument(id: number, signal?: AbortSignal): Promise<DocumentResponse> {
  const response = await api.get<DocumentResponse>(`/api/documents/${id}`, { signal })
  return response.data
}

export async function uploadDocument(  
  file: File,
  onProgress: (percent: number) => void,
): Promise<DocumentResponse> {  
const form = new FormData()
form.append('file', file)

const response = await api.post<DocumentResponse>('/api/documents', form, {  
  timeout: 10 * 60_000,
  onUploadProgress: (event) => {  
    if(event.total) onProgress(Math.round((event.loaded / event.total) * 100))
  },
})
return response.data
}

export function isInProgress(doc: DocumentResponse): boolean {  
  return doc.status === "UPLOADED" || doc.status === "PROCESSING"
}

export async function deleteDocument(id: number): Promise<void> {  
  await api.delete(`/api/documents/${id}`)
}