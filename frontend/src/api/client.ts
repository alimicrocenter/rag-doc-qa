import axios from "axios"


export const API_URL = import.meta.env.VITE_API_URL

if(!API_URL){  
    throw new Error('VITE_API_URL is not set. Add it to frontend/ .env.development and restart npm run dev.')
}

export const api = axios.create({  
    baseURL: API_URL,
    timeout: 30_000
})


type ProblemDetail = {  
    title?: string
    status?: number
    detail?: string
}

export function getErrorMessage(error: unknown): string {  
    if(axios.isAxiosError<ProblemDetail>(error)) {  
        if(error.response){  
            const problem = error.response.data
            return problem?.detail ?? problem?.title ?? `Request failed with status ${error.response.status}`
        }
        if(error.code === 'ECONNABORTED') {  
            return 'The server took too long to answer.'
        }

        return 'Cannot reach the server. Is the backend running?'
    }
    return error instanceof Error ? error.message : 'Something went wrong'
}