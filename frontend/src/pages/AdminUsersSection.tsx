import { useCallback, useEffect, useState } from 'react'
import { api, ApiError, isNetworkUnavailableError } from '../api/client'
import { useAuth } from '../auth/AuthContext'
import { TableSkeleton } from '../components/Skeleton'

export interface AdminUser {
  id: string
  email: string
  role: 'ADMIN' | 'CLIENTE'
  status: 'PENDING_VERIFICATION' | 'ACTIVE' | 'DISABLED'
  emailVerifiedAt: string | null
  createdAt: string
}

const STATUS_LABEL: Record<AdminUser['status'], string> = {
  ACTIVE: 'Ativo',
  DISABLED: 'Desativado',
  PENDING_VERIFICATION: 'Verificação pendente',
}

export default function AdminUsersSection() {
  const { user } = useAuth()
  const [users, setUsers] = useState<AdminUser[] | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [busyId, setBusyId] = useState<string | null>(null)

  const load = useCallback(async () => {
    setError(null)
    try {
      setUsers(await api.get<AdminUser[]>('/api/v1/admin/users'))
    } catch (err) {
      if (isNetworkUnavailableError(err)) setError('O servidor está acordando, tente novamente em instantes.')
      else setError('Não foi possível carregar os usuários.')
    }
  }, [])

  useEffect(() => {
    void load()
  }, [load])

  async function toggle(target: AdminUser) {
    setBusyId(target.id)
    setError(null)
    try {
      const updated = await api.patch<AdminUser>(`/api/v1/admin/users/${target.id}`, { active: target.status !== 'ACTIVE' })
      setUsers((current) => current?.map((u) => (u.id === updated.id ? updated : u)) ?? null)
    } catch (err) {
      if (err instanceof ApiError && err.code === 'INVALID_STATE_TRANSITION') {
        setError('Não é possível desativar o último administrador ativo.')
      } else if (err instanceof ApiError && err.code === 'INVALID_REQUEST') {
        setError('Sua própria conta não pode ser alterada pelo painel.')
      } else if (isNetworkUnavailableError(err)) {
        setError('O servidor está acordando, tente novamente em instantes.')
      } else {
        setError('Não foi possível atualizar o usuário.')
      }
    } finally {
      setBusyId(null)
    }
  }

  return (
    <section aria-label="Usuários">
      <h2>Usuários</h2>
      {error && <p role="alert" className="form-error">{error}</p>}
      {!users && !error && <TableSkeleton rows={4} />}
      {users && users.length === 0 && <p>Nenhum usuário encontrado.</p>}
      {users && users.length > 0 && (
        <div className="table-wrapper">
          <table className="table admin-users">
            <thead>
              <tr><th>E-mail</th><th>Papel</th><th>Status</th><th>Criado em</th><th><span className="sr-only">Ações</span></th></tr>
            </thead>
            <tbody>
              {users.map((u) => (
                <tr key={u.id}>
                  <td>{u.email}</td>
                  <td>{u.role === 'ADMIN' ? 'Administrador' : 'Cliente'}</td>
                  <td>{STATUS_LABEL[u.status]}</td>
                  <td>{new Date(u.createdAt).toLocaleDateString('pt-BR')}</td>
                  <td>
                    {(() => {
                      const isSelf = u.id === user?.id
                      const isPending = u.status === 'PENDING_VERIFICATION'
                      const unavailable = isSelf || isPending
                      const action = u.status === 'ACTIVE' ? 'Desativar' : 'Ativar'
                      const note = isSelf
                        ? 'Sua conta não pode ser alterada aqui.'
                        : isPending
                          ? 'Aguardando verificação de e-mail.'
                          : null
                      return (
                        <>
                          <button
                            type="button"
                            className="btn btn-ghost"
                            disabled={unavailable || busyId === u.id}
                            aria-label={unavailable ? `${action} ${u.email} (indisponível: ${note})` : undefined}
                            onClick={() => void toggle(u)}
                          >
                            {action}
                          </button>
                          {note && <span className="admin-user-note">{note}</span>}
                        </>
                      )
                    })()}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  )
}
