import { useEffect, useRef } from 'react'
import type { ChatMessage } from '../api/types'

type MessageListProps = {
  messages: ChatMessage[]
  waiting: boolean
}

export default function MessageList({ messages, waiting }: MessageListProps) {
  const listRef = useRef<HTMLDivElement>(null)

  const thinking = waiting && messages.at(-1)?.role === 'USER'

  // Keep the newest message in view
  useEffect(() => {
    const list = listRef.current
    if (list) list.scrollTop = list.scrollHeight
  }, [messages, waiting])

  return (
    <div
      ref={listRef}
      role="log"
      aria-label="Conversation"
      aria-busy={waiting}
      className="mt-6 flex-1 space-y-3 overflow-y-auto rounded-lg border border-gray-200 bg-white p-4"
    >
      {messages.length === 0 && (
        <p className="py-12 text-center text-sm text-gray-500">Ask a question about your documents to start.</p>
      )}
      {messages.map((message, i) => (
        // Index keys are fine: messages are only ever added at the end
        <p
          key={i}
          className={
            'w-fit max-w-[75%] whitespace-pre-wrap wrap-break-word rounded-2xl px-4 py-2 text-sm ' +
            (message.role === 'USER' ? 'ml-auto bg-teal-600 text-white' : 'bg-gray-100 text-gray-900')
          }
        >
          {message.content}
        </p>
      ))}

      {thinking && (  
        <p className='w-fit rounded-2xl bg-gray-100 px-4 py-2 text-sm text-gray-600 motion-safe: animate-pulse'>Thinking...</p>
      )}
    </div>
  )
}