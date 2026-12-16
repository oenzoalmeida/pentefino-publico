import { Navigate, Outlet, useLocation } from 'react-router-dom'
import { useAuth } from './AuthContext'
import ApiUnavailable from '../components/ApiUnavailable'
import { PageSkeleton } from '../components/Skeleton'

export default function RequireAuth() {
  const { user, loading, networkUnavailable, retryAuthentication } = useAuth()
  const location = useLocation()

  if (loading) {
    return (
      <main className="placeholder-page">
        <PageSkeleton />
      </main>
    )
  }
  // Backend acordando (sem resposta HTTP): estado amigável com retry, em vez de tela
  // em branco ou de redirecionar para /login mascarando o problema como sessão expirada.
  if (!user && networkUnavailable) {
    return (
      <main className="placeholder-page">
        <ApiUnavailable onRetry={retryAuthentication} />
      </main>
    )
  }
  if (!user) {
    return <Navigate to="/login" state={{ from: location }} replace />
  }
  if (user.mustChangePassword && location.pathname !== '/trocar-senha') {
    return <Navigate to="/trocar-senha" replace />
  }
  return <Outlet />
}
