import { BrowserRouter, Navigate, Route, Routes } from 'react-router'
import { AuthProvider, LoginPage, useAuth } from '@wisefi/auth'
import { portal } from '../features/auth/portal.js'
import { ClassroomManager } from '../features/classes/classroom-manager.jsx'

export function App() {
  return (
    <BrowserRouter>
      <AuthProvider role={portal.role}>
        <Routes>
          <Route path="/login" element={<LoginPage portal={portal} />} />
          <Route path="/dashboard" element={<TeacherClassesPage />} />
          <Route path="*" element={<Navigate to="/login" replace />} />
        </Routes>
      </AuthProvider>
    </BrowserRouter>
  )
}

function TeacherClassesPage() {
  const { isSignedIn } = useAuth()
  return isSignedIn ? <ClassroomManager /> : <Navigate to="/login" replace />
}
