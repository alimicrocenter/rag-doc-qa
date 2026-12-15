import { useState } from "react"


const MAX_QUESTION_LENGTH = 2000

type ChatInputProps = {  
    onSend: (question: string) => void 
    waiting: boolean
}

export default function ChatInput({ onSend, waiting }: ChatInputProps) {  
    const [text, setText] = useState('')
    const question = text.trim()

    return (  
        <form onSubmit={(e) => {  
            e.preventDefault()
            if(!question || waiting) return
            onSend(question)
            setText('')
        }}
        className="mt-4 flex items-end gap-2"
        >
            <textarea value={text} onChange={(e) => setText(e.target.value)} onKeyDown={(e) => {  
                if(e.key === 'Enter' && !e.shiftKey && !e.nativeEvent.isComposing) {  
                    e.preventDefault()
                    e.currentTarget.form?.requestSubmit()
                }
            }}
            rows={1}
            maxLength={MAX_QUESTION_LENGTH}
            placeholder="Ask a question ... (Shift+Enter for new line)"
            aria-label="Your question"
           className="max-h-40 flex-1 resize-none rounded-lg border border-gray-300 bg-white px-3 py-2 text-sm field-sizing-content focus:outline-2 focus:-outline-offset-1 focus:outline-teal-600"></textarea>
           <button type="submit" disabled={!question || waiting} className="cursor-pointer rounded-lg bg-teal-600 px-4 py-2 text-sm font-medium text-white hover:bg-teal-700 disabled:cursor-not-allowed disabled:bg-gray-300">Send</button>
        </form>
    )
}