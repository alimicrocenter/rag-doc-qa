import { api } from "./client";
import type { ChatAnswer, ChatRequest } from "./types";


const CHAT_TIMEOUTS_MS = 2 * 60_000

export async function askQuestion(request: ChatRequest): Promise<ChatAnswer> {  
    const response = await api.post<ChatAnswer>('/api/chat', request, {timeout: CHAT_TIMEOUTS_MS})
    return response.data
}