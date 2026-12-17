import { NavLink } from "react-router"



const links = [  
    {to: '/documents', label: 'Documents'},
    {to: '/chat', label: 'Chat'},
]


export default function Sidebar() {  
    return (  
        <aside className="flex w-60 shrink-0 flex-col border-r border-gray-200 bg-white">
            <div className="px-5 py-5 text-lg font-semibold">RAG DOC Q&amp;A</div>
            <nav aria-label="Main" className="flex flex-col gap-1 px-3">
                {links.map((link) => (  
                    <NavLink 
                    key={link.to}
                    to={link.to}
                    className={({isActive}) =>
                    'rounded-md px-3 py-2 text-sm font-medium ' + 
                    (isActive  
                        ? 'bg-teal-50 text-teal-700'
                        : 'text-gray-600 hover:bg-gray-100 hover:text-gray-900')
                    }
                    >{link.label}</NavLink>
                ))}
            </nav>
        </aside>
    )
}