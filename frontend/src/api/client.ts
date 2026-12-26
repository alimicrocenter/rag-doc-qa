import axios from "axios"


export const API_URL = import.meta.env.VITE_API_URL

if(!API_URL){  
    throw new Error('VITE_API_URL is not set. Add it to frontend/ .env.development and restart npm run dev.')
}

export const api = axios.create({  
    baseURL: API_URL,
    timeout: 30_000
})

export const NO_ANSWER = 'No answer from the server. It may be asleep: reload the page to wake it up.'

export async function wakeServer() {  
    while(true) {  
        try{ 
            await fetch(`${API_URL}/api/hello`)
            return 
        }
        catch{ 
            await new Promise((resolve) => setTimeout(resolve, 5000))
        }
    }
}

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
        return NO_ANSWER
    }
    return error instanceof Error ? error.message : 'Something went wrong'
}

export function getToken() {
    return localStorage.getItem('token')
}

export function getEmail() {  
    return localStorage.getItem('email')
}

export function saveLogin(token: string, email: string) {  
    localStorage.setItem('token', token)
    localStorage.setItem('email', email)
}

export function logout() { 
    localStorage.removeItem('token')
    localStorage.removeItem('email')
    window.location.replace('/login')
}

api.interceptors.request.use((config) => {  
    const token = getToken()
    if(token) config.headers.Authorization = `Bearer ${token}`
    return config
})

api.interceptors.response.use(  
    (response) => response,
    (error) => {  
        if(error.response?.status === 401) logout()
            return Promise.reject(error)
    },
)

window.addEventListener('storage', (e) => {  
    if(e.key === 'token') window.location.reload()
})