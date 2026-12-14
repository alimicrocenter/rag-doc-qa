

export type DocumentStatus = 'UPLOADED' | 'PROCESSING' | 'READY' | 'FAILED'


export type DocumentResponse = {  
    id: number
    filename: string
    status: DocumentStatus
    pageCount: number | null
    uploadedAt: string 
    errorMessage: string | null

}

export type MessageRole = "USER" | "ASSISTANT"

export type ChatMessage = {  
    role: MessageRole
    content: string
}