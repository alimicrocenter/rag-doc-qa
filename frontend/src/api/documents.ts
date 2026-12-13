
import { api } from './client'
import type { DocumentResponse } from './types'

export const MAX_UPLOAD_MB = 20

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