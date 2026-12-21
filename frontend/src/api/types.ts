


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
    sources?: Source[]
}

export type ChatRequest = {  
    question: string
    documentId: number | null
    sessionId: number | null
}

export type ChatAnswer = {  
    sessionId: number
    answer: string 
    sources: Source[]
}

export type Source = {  
    number: number
    filename: string 
    page: number 
    text: string 
}

export type ChatSessionResponse = {  
    id: number 
    title: string 
    updatedAt: string 
}

export type AuthResponse = {  
    token: string 
    user: {id: Number; email: string}
}