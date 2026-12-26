import { Link, useNavigate } from "react-router";
import { authenticate, type AuthMode } from "../api/auth";
import { useState, type SubmitEvent } from "react";
import { getErrorMessage } from "../api/client";


const inputClass = 'mt-1 block w-full rounded-lg border border-gray-300 px-3 py-2 text-base focus:outline-2 focus:outline-offset-1 focus:outline-teal-600'

export default function AuthPage({mode}: {mode:AuthMode}) {  
    const navigate = useNavigate()
    const [error, setError] = useState<string | null>(null)
    const [busy, setBusy] = useState(false) 
    const isLogin = mode === 'login' 

    async function handleSubmit(e: SubmitEvent<HTMLFormElement>) {  
        e.preventDefault()
        const form = new FormData(e.currentTarget)
        setBusy(true)
        setError(null)
        try{
            await authenticate(mode, String(form.get('email')), String(form.get('password')))
            navigate('/', {replace: true})
        }
        catch(err){
            setError(getErrorMessage(err))
            setBusy(false)
        }
    }

    return (  
        <main className="flex min-h-screen items-center justify-center bg-gray-50 p-4 text-gray-900">
            <form onSubmit={handleSubmit} className="w-full max-w-sm space-y-4 rounded-lg border border-gray-200 bg-white p-6">
                <h1 className="text-2xl font-semibold">{isLogin ? 'Log in' : 'Create an account'}</h1>
                <p className="text-sm text-gray-600">
                    RAG Doc Q&amp;A answers questions about your PDFs and shows the pages it used.
                    {!isLogin && ' Just trying it out? Any email works, nothing is sent to it.'}
                </p>
                
                <label className="block text-sm font-medium text-gray-700">
                    Email 
                    <input name="email" type="email" required autoComplete="email" className={inputClass}></input>
                </label>

                <label className="block text-sm font-medium text-gray-700">
                    Password 
                    <input name="password" 
                    type="password" 
                    required 
                    minLength={8}
                    maxLength={72}
                    autoComplete={isLogin ? 'current-password' : 'new-password'}
                    className={inputClass}
                    ></input>
                </label>

                {error && (  
                    <p role="alert" className="rounded-md bg-red-50 p-3 text-sm text-red-700">
                        {error}
                    </p>
                )}

                <button 
                type = "submit"
                disabled={busy}
                className="w-full cursor-pointer rounded-lg bg-teal-600 px-4 py-2 text-sm font-medium text-white hover:bg-teal-700 disabled:cursor-not-allowed disabled:bg-gray-300"
                >
                    {isLogin ? 'Log in' : 'Create account'}
                </button>

                <p className="text-center text-sm text-gray-500">
                    {isLogin ? 'No account yet? ' : "Already have an account? "}
                    <Link to={isLogin ? "/register" : "/login"} className="font-medium text-teal-700 hover:underline">
                    {isLogin ? 'Create one' : 'Log in'}</Link>
                </p>
            </form>
        </main>
    )
}