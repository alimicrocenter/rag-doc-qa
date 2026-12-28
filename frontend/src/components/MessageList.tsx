import { useLayoutEffect, useRef } from 'react'
import type { ChatMessage } from '../api/types'
import MarkdownAnswer from './MarkdownAnswer'
import SourceList from './SourceList'

type MessageListProps = {
  messages: ChatMessage[]
  waiting: boolean
  loading: boolean
}

export default function MessageList({ messages,waiting, loading }: MessageListProps) {
  const listRef = useRef<HTMLDivElement>(null)

  const thinking = waiting && messages.at(-1)?.role === 'USER'

  // Keep the newest message in view
  useLayoutEffect(() => {
    const list = listRef.current
    if (list) list.scrollTop = list.scrollHeight
  }, [messages, waiting])

  return (
    <div
      ref={listRef}
      role="log"
      aria-label="Conversation"
      aria-busy={waiting || loading}
      className="mt-6 flex-1 space-y-3 overflow-y-auto rounded-lg border border-gray-200 bg-white p-4 min-h-48"
    >
      {messages.length === 0 && !waiting && (
        <p className="py-12 text-center text-sm text-gray-500">
          {loading ? 'Loading chat...' : 'Ask a question about your documents to start. With the demo PDF, try "How do I descale the machine?"'}
        </p>
      )}
      {messages.map((message, i) => 

        message.role === 'USER' ? (  
          <p
          key={i} dir='auto'
          className=
            'ml-auto w-fit max-w-[75%] whitespace-pre-wrap wrap-break-word rounded-2xl bg-teal-600 px-4 py-2 text-sm text-white'             
        >
          {message.content}
        </p>
               ) : (
          <div key={i}>
            <div dir='auto' className="prose prose-sm w-fit max-w-[75%] overflow-x-auto wrap-break-word rounded-2xl bg-gray-100 px-4 py-2 marker:text-gray-500">
              <MarkdownAnswer text={message.content} />
            </div>
            <SourceList sources={message.sources} />
          </div>
      ),
    )}

      {thinking && (  
        <p className='w-fit rounded-2xl bg-gray-100 px-4 py-2 text-sm text-gray-600 motion-safe:animate-pulse'>Thinking...</p>
      )}
    </div>
  )
}