import { StrictMode, useState, useEffect } from 'react'
import { createRoot } from 'react-dom/client'
import './index.css'
import './App.css'
import App from './App.jsx'
import AdminPanel from './AdminPanel.jsx'
import { subscribeToAuth, isAdminUser } from './supabase.js'

function Root() {
  const [user, setUser] = useState(null)

  useEffect(() => {
    return subscribeToAuth(setUser)
  }, [])

  const isAdminRoute = window.location.pathname.startsWith('/admin')
  const showAdmin = isAdminRoute || isAdminUser(user)

  return showAdmin ? <AdminPanel user={user} /> : <App />
}

const container = document.getElementById('root')
const root = container._reactRoot ?? (container._reactRoot = createRoot(container))
root.render(
  <StrictMode>
    <Root />
  </StrictMode>,
)
