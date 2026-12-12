
import { api } from './client'
import type { DocumentResponse } from './types'

export async function listDocuments(signal?: AbortSignal): Promise<DocumentResponse[]> {
  const response = await api.get<DocumentResponse[]>('/api/documents', { signal })
  return response.data
}

export async function getDocument(id: number, signal?: AbortSignal): Promise<DocumentResponse> {
  const response = await api.get<DocumentResponse>(`/api/documents/${id}`, { signal })
  return response.data
}