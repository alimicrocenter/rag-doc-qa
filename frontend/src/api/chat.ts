import { api, API_URL, getToken, logout } from "./client";
import type { ChatAnswer, ChatMessage, ChatRequest, ChatSessionResponse } from "./types";


type StreamOptions = {  
    signal: AbortSignal 
    onSession: (sessionId: number) => void 
    onToken: (text: string) => void
}

export async function listSessions(signal?: AbortSignal): Promise<ChatSessionResponse[]> {  
    const response = await api.get<ChatSessionResponse[]>('/api/chat/sessions', {signal})
    return response.data
}


export async function getMessages(sessionId: number): Promise<ChatMessage[]> {  
    const response = await api.get<ChatMessage[]>(`/api/chat/sessions/${sessionId}/messages`)
    return response.data
}


export async function streamQuestion(  
    request: ChatRequest,
    {signal, onSession, onToken}: StreamOptions,
): Promise<ChatAnswer> {  
    const response = await fetch(`${API_URL}/api/chat/stream`, {  
        method: 'POST',
        headers: {'Content-Type': 'application/json', Accept: 'text/event-stream', Authorization: `Bearer ${getToken()}`},
        body: JSON.stringify(request),
        signal
    }).catch(() => {
        throw new Error('Cannot reach the server. Is the backend running?')
    })

    if(response.status === 401) logout()

    if(!response.ok || !response.body) {  
        const problem = await response.json().catch(() => null)
        throw new Error(problem?.detail ?? problem?.title ?? `Request failed with status ${response.status}`)
    }

    const reader = response.body.pipeThrough(new TextDecoderStream()).getReader()
    let buffer = ''
    while(true) {  
        const {value, done} = await reader.read().catch(() => {  
            throw new Error('The connection was lost before the answer finished.')
        })
        if(done) break
        buffer+=value
        const events = buffer.split('\n\n')
        buffer = events.pop() ?? ''
        for(const event of events) {
            const {name, data} = parseEvent(event)
            if(name === "session") onSession(data.sessionId)  
            else if(name === 'token') onToken(data.text)
            else if(name === 'done') return data 
            else if(name === 'error') throw new Error(data.message)
        }
    }
    throw new Error('The answer stopped before it was finished.')
}


function parseEvent(event: string) {  
    let name = ''
    let data = ''
    for(const line of event.split('\n')){  
        if(line.startsWith('event:')) name = line.slice('event:'.length).trim()
        else if(line.startsWith('data:')) data += line.slice('data:'.length)
    }
return {name, data: JSON.parse(data)}
}