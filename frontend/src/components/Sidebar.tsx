import { NavLink } from "react-router"
import { getEmail, logout } from "../api/client"



const links = [  
    {to: '/documents', label: 'Documents'},
    {to: '/chat', label: 'Chat'},
]


export default function Sidebar() {  
    const email = getEmail() ?? ''
    return (  
        <aside className="flex shrink-0 items-center border-b border-gray-200 bg-white lg:w-60 lg:flex-col lg:items-stretch lg:border-r lg:border-b-0">
            <div className="hidden px-5 py-5 text-lg font-semibold lg:block">RAG DOC Q&amp;A</div>
            <nav aria-label="Main" className="flex gap-1 p-2 lg:flex-col lg:px-3 lg:py-0">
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

            <div className="ml-auto px-4 text-sm lg:mt-auto lg:ml-0 lg:border-t lg:border-gray-200 lg:px-5 lg:py-4">
                <p className="hidden truncate text-gray-500 lg:block" title={email}>{email}</p>
                <button type="button" onClick={logout} className="cursor-pointer font-medium text-gray-700 hover:text-gray-900 lg:mt-1">
                    Log out 
                </button>
            </div>
        </aside>
    )
}