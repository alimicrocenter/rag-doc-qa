
import { createBrowserRouter, Navigate } from "react-router";
import Layout from './components/Layout'
import DocumentsPage from './pages/DocumentsPages'
import ChatPage from './pages/ChatPage'
import NotFoundPage from './pages/NotFoundPage'
import AuthPage from "./pages/AuthPage";
import ProtectedRoute from "./components/ProtectedRoute";

export const router = createBrowserRouter([  
    
    {path: '/login', element: <AuthPage key="login" mode="login"></AuthPage>},
    {path: '/register', element: <AuthPage key="register" mode="register"></AuthPage>},
    
    {  
        path: '/',
        element: <ProtectedRoute><Layout /></ProtectedRoute>,
        children: [  
            {index: true, element: <Navigate to="/documents" replace></Navigate>},
            {path: 'documents', element: <DocumentsPage/>},
            {path: 'chat', element: <ChatPage />},
            {path: '*', element: <NotFoundPage />},
        ],
    },
])