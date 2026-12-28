import { useEffect, useState } from "react"
import type { ChatSessionResponse } from "../api/types"
import { listSessions } from "../api/chat"
import { getErrorMessage } from "../api/client"
import { formatDateTime } from "../utils/format"


type ChatHistoryProps = {  
    activeId: number | null 
    reloadKey: number 
    disabled: boolean 
    onOpen: (sessionId: number) => void 
    onNew: () => void 
}

export default function ChatHistory({activeId, reloadKey, disabled, onOpen, onNew }: ChatHistoryProps) {  
    const [sessions, setSessions] = useState<ChatSessionResponse[] | null>(null)
    const [error, setError] = useState<string | null>(null) 
    const [retryKey, setRetryKey] = useState(0)
    const [open, setOpen] = useState(false) // small screens only

    useEffect(() => {  
        const controller = new AbortController()
        listSessions(controller.signal)
        .then((list) => {  
            setSessions(list)
            setError(null)
        })
        .catch((err) => {  
            if(!controller.signal.aborted) setError(getErrorMessage(err))
        })
    return () => controller.abort()
    }, [reloadKey, retryKey])

    return (  
        <nav aria-label="Chat history" className="flex shrink-0 flex-col lg:w-56">
            <div className="flex gap-2">
                <button type="button" onClick={() => {  
                    if(disabled) return 
                    onNew()
                    setOpen(false)
                }}
                aria-disabled={disabled}
                className="flex-1 cursor-pointer rounded-md border border-gray-300 bg-white px-3 py-2 text-sm font-medium text-gray-700 hover:bg-gray-50 aria-disabled:cursor-not-allowed aria-disabled:opacity-50"
                >
                    New chat
                </button>
                <button type="button" onClick={() => setOpen(!open)} aria-expanded={open} className="cursor-pointer rounded-md border border-gray-300 bg-white px-3 py-2 text-sm font-medium text-gray-700 hover:bg-gray-50 lg:hidden">
                    Past chats
                </button>
            </div>
            <div className={(open ? 'flex ' : 'hidden ') + 'max-h-60 min-h-0 flex-1 flex-col lg:flex lg:max-h-none'}>

            {sessions === null && !error && (  
                <p role="status" className="mt-3 text-sm text-gray-500">Loading chats...</p>
            )}
            {error && (  
                <p role="alert" className="mt-3 text-xs text-red-700">  
                {error}{' '}
                <button type="button" onClick={() => setRetryKey((key) => key + 1)} className="cursor-pointer font-medium underline">
                    Try again
                </button>
                </p>
            )}
            {sessions?.length === 0 && <p className="mt-3 text-sm text-gray-500">No chats yet.</p>}

            <ul className="mt-3 flex-1 space-y-1 overflow-y-auto">
                {sessions?.map((session) => {  
                    const active = session.id === activeId 
                    return (  
                        <li key={session.id}>
                            <button
                            type="button"
                            onClick={() => {  
                                if(disabled) return 
                                onOpen(session.id)
                                setOpen(false)
                            }}
                        aria-disabled={disabled}
                        aria-current={active}
                         className={
                  'w-full cursor-pointer rounded-md px-3 py-2 text-left text-sm aria-disabled:cursor-not-allowed aria-disabled:opacity-50 ' +
                  (active ? 'bg-teal-50 text-teal-700' : 'text-gray-700 hover:bg-gray-100')
                }
                >
                <span dir="auto" className="block truncate" title={session.title}>
                    {session.title}
                </span>
                <time dateTime={session.updatedAt} className="block text-xs text-gray-600">
                    {formatDateTime(session.updatedAt)}
                </time>
                </button>
                        </li>
                    )
                })}
            </ul>
            </div>
        </nav>
    )
}