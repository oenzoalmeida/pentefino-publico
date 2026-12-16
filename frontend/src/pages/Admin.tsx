import { useCallback, useEffect, useState } from 'react'
import { api, ApiError, isNetworkUnavailableError } from '../api/client'
import { useAuth } from '../auth/AuthContext'
import ApiUnavailable from '../components/ApiUnavailable'
import { LinesSkeleton } from '../components/Skeleton'
import AdminUsersSection from './AdminUsersSection'

interface AdminOverview {
  email: string
  role: 'ADMIN'
  serviceStatus: string
}

export default function Admin() {
  const { logout } = useAuth()
  const [overview, setOverview] = useState<AdminOverview | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [serverWaking, setServerWaking] = useState(false)

  const load = useCallback(async () => {
    setError(null)
    setServerWaking(false)
    try {
      setOverview(await api.get<AdminOverview>('/api/v1/admin/overview'))
    } catch (err) {
      // Sem resposta HTTP (backend acordando): estado amigável com retry; 403 real
      // continua mostrando a mensagem de permissão, não é mascarado.
      if (isNetworkUnavailableError(err)) setServerWaking(true)
      else if (err instanceof ApiError && err.status === 403) setError('Você não tem permissão para acessar esta área.')
      else setError('Não foi possível carregar a área administrativa.')
    }
  }, [])

  useEffect(() => {
    void load()
  }, [load])

  return (
    <main id="conteudo" className="page">
      <header className="page-header">
        <h1>Área administrativa</h1>
        <button className="btn btn-ghost" type="button" onClick={() => void logout()}>Sair</button>
      </header>
      {error && <p role="alert" className="form-error">{error}</p>}
      {serverWaking && <ApiUnavailable onRetry={() => void load()} />}
      {!overview && !error && !serverWaking && <LinesSkeleton lines={3} />}
      {overview && (
        <section aria-label="Visão geral administrativa">
          <p><strong>Conta:</strong> {overview.email}</p>
          <p><strong>Papel:</strong> {overview.role}</p>
          <p><strong>Serviço:</strong> {overview.serviceStatus === 'ok' ? 'Operacional' : overview.serviceStatus}</p>
        </section>
      )}
      {overview && <AdminUsersSection />}
    </main>
  )
}
