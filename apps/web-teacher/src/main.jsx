import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import '@wisefi/ui/globals.css'
import '@wisefi/auth/styles.css'
import { App } from './app/app.jsx'

createRoot(document.getElementById('root')).render(
  <StrictMode>
    <App />
  </StrictMode>,
)
