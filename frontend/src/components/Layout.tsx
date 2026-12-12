import { Outlet } from "react-router"
import Sidebar from "./Sidebar"


export default function Layout() {  
    return (  
        <div className="flex h-screen bg-grey-50 text-grey-900">
            <Sidebar />
            <main className="flex-1 overflow-y-auto p-8">
                <Outlet />
            </main>
        </div>
    )
}