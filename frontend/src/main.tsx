import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import './index.css'
import { RouterProvider } from 'react-router/dom'
import { router } from './router'
import { wakeServer } from './api/client'


const root = createRoot(document.getElementById('root')!)

root.render(  
  <p role="status" className='p-8 text-center text-gray-600 transition-opacity delay-1000 starting:opacity-0'>
    The server is waking up. This can take up to 5 minutes... 
  </p>,
)
await wakeServer()

root.render(
  <StrictMode>
  <RouterProvider router={router} />
  </StrictMode>,
)
