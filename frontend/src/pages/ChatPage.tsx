import { useState } from 'react'
import type { ChatMessage, Source } from '../api/types'
import ChatInput from '../components/ChatInput'
import DocumentSelect from '../components/DocumentSelect'
import MessageList from '../components/MessageList'
import { getMessages, streamQuestion } from '../api/chat'
import { getErrorMessage } from '../api/client'
import ChatHistory from '../components/ChatHistory'




// Adds one streamed piece to the answer. The first piece starts a new ASSISTANT message.
// Copy, never mutate: in dev, StrictMode runs updaters twice, so a mutation would add each piece twice.
function appendToken(messages: ChatMessage[], text: string): ChatMessage[] {
  const last = messages.at(-1)
  if (last?.role === 'ASSISTANT') {
    return [...messages.slice(0, -1), { ...last, content: last.content + text }]
  }
  return [...messages, { role: 'ASSISTANT', content: text }]
}

function addSources(messages: ChatMessage[], sources: Source[]): ChatMessage[] {  
  const last = messages.at(-1)
  if(last?.role !== "ASSISTANT") return messages 
  return [...messages.slice(0, -1), {...last, sources}]
}

export default function ChatPage() {
 const [messages, setMessages] = useState<ChatMessage[]>([])
  // null = search all documents, the same meaning the backend gives a missing documentId
  const [documentId, setDocumentId] = useState<number | null>(null)
  const [sessionId, setSessionId] = useState<number | null>(null)
  const [waiting, setWaiting] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const [historyKey, setHistoryKey] = useState(0)

  async function handleSend(question: string) {
    setMessages((current) => [...current, { role: 'USER', content: question }])
    setWaiting(true)
    setError(null)
    try{
      const reply = await streamQuestion({question, documentId, sessionId}, (text) => 
      setMessages((current) => appendToken(current, text)),
    )
      setMessages((current) => addSources(current, reply.sources))
      setSessionId(reply.sessionId)
    }
    catch(err){
      setError(getErrorMessage(err))
    }
    finally{
      setWaiting(false)

      setHistoryKey((key) => key + 1)
    }
  }

  async function openChat(id: number) {  
    setMessages([])
    setSessionId(id)
    setError(null) 
    setWaiting(true)

    try{
      setMessages(await getMessages(id))
    }
    catch(err){
      setSessionId(null)
      setError(getErrorMessage(err))
    }
    finally{
      setWaiting(false)
    }
  }

  function newChat() {  
    setMessages([])
    setSessionId(null)
    setError(null)
  }

  return (
    <div className='mx-auto flex h-full max-w-6xl gap-6'>
      <ChatHistory activeId={sessionId} reloadKey={historyKey} disabled={waiting} onOpen={openChat} onNew={newChat}></ChatHistory>
      <div className="mx-auto flex h-full max-w-4xl flex-col">
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <h1 className="text-2xl font-semibold">Chat</h1>
          <p className="mt-1 text-sm text-gray-500">Answers come only from your documents.</p>
        </div>
        <DocumentSelect value={documentId} onChange={setDocumentId} />
      </div>

      <MessageList messages={messages} waiting={waiting}></MessageList>

      {error && (  
        <p role="alert" className='mt-4 rounded-md bg-red-50 p-3 text-sm text-red-700'>
          {error}
        </p>
      )}

      <ChatInput onSend={handleSend} waiting={waiting}></ChatInput>
    </div>
    </div>
    
  )
}