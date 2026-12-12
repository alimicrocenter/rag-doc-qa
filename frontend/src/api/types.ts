

export type DocumentStatus = 'UPLOADED' | 'PROCESSING' | 'READY' | 'FAILED'


export type DocumentResponse = {  
    id: number
    filename: string
    status: DocumentStatus
    pageCount: number | null
    uploadedAt: string 
    errorMessage: string | null

}