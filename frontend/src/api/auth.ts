import axios from "axios"
import { API_URL, saveLogin } from "./client"
import type { AuthResponse } from "./types"


export type AuthMode = 'login' | 'register'

// Plain axios, not `api`: these two calls must not carry an old token (Spring rejects an
// expired one with 401 before it looks at the password), and here 401 means "wrong password".
export async function authenticate(mode: AuthMode, email: string, password: string): Promise<void> {  
    const response = await axios.post<AuthResponse>(`${API_URL}/api/auth/${mode}`, {email, password})
    saveLogin(response.data.token, response.data.user.email)
}