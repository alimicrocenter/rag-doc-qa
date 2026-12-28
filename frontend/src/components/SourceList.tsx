import type { Source } from "../api/types";


export default function SourceList({sources}: {sources?: Source[] }) {  

    if(!sources?.length) return null 

    return (  
        <div className="mt-2 max-w-[75%] wrap-break-word text-xs text-gray-600">
            <p className="font-medium">Sources</p>
            {sources.map((source) => (  
                <details  
                key={source.number}
                className="scroll-my-4"

                onToggle={(e) => {  
                    if(e.currentTarget.open) e.currentTarget.scrollIntoView({block: 'nearest'})
                }}

                >
                    <summary className="cursor-pointer py-1 hover:text-gray-900">
                        [{source.number}] {source.filename} · page {source.page}
                    </summary>
                    <blockquote dir='auto' className="max-h-60 overflow-y-auto whitespace-pre-wrap rounded-lg border border-gray-200 p-3 text-gray-700">
                        {source.text}
                    </blockquote>
                </details>
            ))}
        </div>
    )
}