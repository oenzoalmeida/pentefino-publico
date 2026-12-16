import { BrowserRouter, Routes, Route } from 'react-router-dom'
import { AuthProvider } from './auth/AuthContext'
import RequireAuth from './auth/RequireAuth'
import RequireAdmin from './auth/RequireAdmin'
import LandingPage from './pages/LandingPage'
import Termos from './pages/Termos'
import Exemplo from './pages/Exemplo'
import Privacidade from './pages/Privacidade'
import NotFound from './pages/NotFound'
import Login from './pages/Login'
import Register from './pages/Register'
import ConfirmEmail from './pages/ConfirmEmail'
import Dashboard from './pages/Dashboard'
import NewAudit from './pages/NewAudit'
import AuditDetail from './pages/AuditDetail'
import ForgotPassword from './pages/ForgotPassword'
import ResetPassword from './pages/ResetPassword'
import Admin from './pages/Admin'
import ForcedChangePassword from './pages/ForcedChangePassword'

export default function App() {
  return (
    <AuthProvider>
      <BrowserRouter>
        <a className="skip-link" href="#conteudo">Pular para o conteúdo</a>
        <Routes>
          <Route path="/" element={<LandingPage />} />
          <Route path="/termos" element={<Termos />} />
          <Route path="/exemplo" element={<Exemplo />} />
          <Route path="/privacidade" element={<Privacidade />} />
          <Route path="/login" element={<Login />} />
          <Route path="/cadastro" element={<Register />} />
          <Route path="/confirmar-email" element={<ConfirmEmail />} />
          <Route path="/esqueci-a-senha" element={<ForgotPassword />} />
          <Route path="/redefinir-senha" element={<ResetPassword />} />
          <Route element={<RequireAuth />}>
            <Route path="/trocar-senha" element={<ForcedChangePassword />} />
            <Route path="/dashboard" element={<Dashboard />} />
            <Route path="/auditoria/nova" element={<NewAudit />} />
            <Route path="/auditoria/:id" element={<AuditDetail />} />
            <Route element={<RequireAdmin />}>
              <Route path="/admin" element={<Admin />} />
            </Route>
          </Route>
          <Route path="*" element={<NotFound />} />
        </Routes>
      </BrowserRouter>
    </AuthProvider>
  )
}
