import { useState } from 'react'
import type { ChatMessage } from '../api/types'
import ChatInput from '../components/ChatInput'
import DocumentSelect from '../components/DocumentSelect'
import MessageList from '../components/MessageList'

export default function ChatPage() {
  const [messages, setMessages] = useState<ChatMessage[]>([])
  // null = search all documents, the same meaning the backend gives a missing documentId
  const [documentId, setDocumentId] = useState<number | null>(null)

  function handleSend(question: string) {
    // Day 36 sends { question, documentId, sessionId } to POST /api/chat and adds the answer
    setMessages((current) => [...current, { role: 'USER', content: question }])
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

      <MessageList messages={messages} />
      <ChatInput onSend={handleSend} />
    </div>
  )
}