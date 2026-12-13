
import { createBrowserRouter, Navigate } from "react-router";
import Layout from './components/Layout'
import DocumentsPage from './pages/DocumentsPages'
import ChatPage from './pages/ChatPage'
import NotFoundPage from './pages/NotFoundPage'

export const router = createBrowserRouter([  
    {  
        path: '/',
        element: <Layout />,
        children: [  
            {index: true, element: <Navigate to="/documents" replace></Navigate>},
            {path: 'documents', element: <DocumentsPage/>},
            {path: 'chat', element: <ChatPage />},
            {path: '*', element: <NotFoundPage />},
        ],
    },
])