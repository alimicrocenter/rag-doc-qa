import { useState } from 'react'
import type { ChatMessage } from '../api/types'
import ChatInput from '../components/ChatInput'
import DocumentSelect from '../components/DocumentSelect'
import MessageList from '../components/MessageList'
import { streamQuestion } from '../api/chat'
import { getErrorMessage } from '../api/client'


// TEMPORARY Day 38 test: delete before committing
const TEST = `To descale the machine [1]:

1. Mix **500 ml** of water with descaling liquid [1].
2. Hold the power and steam buttons for 3 seconds [1][2].

* **Support:** support@kaffeewerk.example [2]
* Use 90~96 °C water, 2~3 times a day. ~~old~~ new

| Region | Q3 |
| --- | ---: |
| Europe | 1,450 |

If the light stays orange:
5. Hold the steam button for 5 seconds [2].

![logo](https://example.com/logo.png)

<b>raw html</b> and [click me](javascript:alert(1))`

// Adds one streamed piece to the answer. The first piece starts a new ASSISTANT message.
// Copy, never mutate: in dev, StrictMode runs updaters twice, so a mutation would add each piece twice.
function appendToken(messages: ChatMessage[], text: string): ChatMessage[] {
  const last = messages.at(-1)
  if (last?.role === 'ASSISTANT') {
    return [...messages.slice(0, -1), { ...last, content: last.content + text }]
  }
  return [...messages, { role: 'ASSISTANT', content: text }]
}

export default function ChatPage() {
  const [messages, setMessages] = useState<ChatMessage[]>([{role: 'ASSISTANT', content:TEST}])
  // null = search all documents, the same meaning the backend gives a missing documentId
  const [documentId, setDocumentId] = useState<number | null>(null)
  const [sessionId, setSessionId] = useState<number | null>(null)
  const [waiting, setWaiting] = useState(false)
  const [error, setError] = useState<string | null>(null)

  async function handleSend(question: string) {
    setMessages((current) => [...current, { role: 'USER', content: question }])
    setWaiting(true)
    setError(null)
    try{
      const reply = await streamQuestion({question, documentId, sessionId}, (text) => 
      setMessages((current) => appendToken(current, text)),
    )
      setSessionId(reply.sessionId)
    }
    catch(err){
      setError(getErrorMessage(err))
    }
    finally{
      setWaiting(false)
    }
  }

  return (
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
  )
}