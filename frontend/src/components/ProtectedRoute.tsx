import type { ReactNode } from "react";
import { Navigate } from "react-router";
import { getToken } from "../api/client";


export default function ProtectedRoute({children}: {children: ReactNode}) {  
    return getToken() ? children : <Navigate to ="/login" replace />
}