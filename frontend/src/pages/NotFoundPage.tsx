import { Link } from "react-router";





export default function NotFoundPage() {  
    return(  
        <>
        <h1 className="text-2xl font-semibold">Page not found</h1>
        <Link to="/documents" className="mt-2 inline-block text-teal-700 hover:underline">
        Back to documents
        </Link>
        </>
    )
}