import { memo } from "react"
import Markdown from "react-markdown"
import remarkBreaks from "remark-breaks"
import remarkGfm from "remark-gfm"


export default memo(function MarkdownAnswer({text}: {text: string}) {  
    return (  
        <Markdown  
        remarkPlugins={[[remarkGfm, {singleTilde: false}], remarkBreaks]}

        disallowedElements={['img']}

        components={{a: ({href, children}) => <a href={href} target="_blank" rel="noreferrer">{children}</a>}}
        
        >
            {text}
        </Markdown>
    )
})