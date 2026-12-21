import { BrowserRouter, Navigate, Route, Routes } from 'react-router'
import { AuthProvider, DashboardPage, LoginPage } from '@wisefi/auth'
import { portal } from '../features/auth/portal.js'
import { RegisterPage } from '../features/auth/register-page.jsx'

export function App() {
  return (
    <BrowserRouter>
      <AuthProvider role={portal.role}>
        <Routes>
          <Route path="/login" element={<LoginPage portal={portal} registrationPath="/register" />} />
          <Route path="/register" element={<RegisterPage />} />
          <Route path="/dashboard" element={<DashboardPage portal={portal} />} />
          <Route path="*" element={<Navigate to="/login" replace />} />
        </Routes>
      </AuthProvider>
    </BrowserRouter>
  )
}
