import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from 'react'
import { api, isNetworkUnavailableError, SESSION_EXPIRED_EVENT } from '../api/client'

export interface CurrentUser {
  id: string
  email: string
  emailVerified: boolean
  role: 'ADMIN' | 'CLIENTE'
  mustChangePassword: boolean
}

interface AuthState {
  user: CurrentUser | null
  loading: boolean
  /** true quando /me falhou por conexão (backend acordando) — 401 real NÃO seta esta flag. */
  networkUnavailable: boolean
  retryAuthentication: () => void
  login: (email: string, password: string) => Promise<CurrentUser>
  register: (email: string, password: string, passwordConfirmation: string) => Promise<void>
  logout: () => Promise<void>
}

// eslint-disable-next-line react-refresh/only-export-components -- o contexto é exportado para testes renderizarem o Provider com usuário controlado; o hook useAuth continua sendo a API pública.
export const AuthContext = createContext<AuthState | undefined>(undefined)

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<CurrentUser | null>(null)
  const [loading, setLoading] = useState(true)
  const [networkUnavailable, setNetworkUnavailable] = useState(false)

  const loadCurrentUser = useCallback(() => {
    let active = true
    setLoading(true)
    setNetworkUnavailable(false)
    api
      .get<CurrentUser>('/api/v1/auth/me')
      .then((me) => { if (active) setUser(me) })
      .catch((err) => {
        if (!active) return
        // Sem resposta do servidor (Render acordando): sinalizamos indisponibilidade para a UI
        // mostrar o estado "servidor acordando" em vez de redirecionar para /login como se a
        // sessão tivesse expirado. 401 real continua limpando o usuário (não é mascarado).
        if (isNetworkUnavailableError(err)) setNetworkUnavailable(true)
        else setUser(null)
      })
      .finally(() => { if (active) setLoading(false) })
    return () => { active = false }
  }, [])

  useEffect(() => loadCurrentUser(), [loadCurrentUser])

  useEffect(() => {
    // Sessão expirada em qualquer chamada autenticada: limpar o usuário faz RequireAuth
    // redirecionar para /login no próximo render, em vez da página mostrar um erro genérico.
    const onSessionExpired = () => setUser(null)
    window.addEventListener(SESSION_EXPIRED_EVENT, onSessionExpired)
    return () => window.removeEventListener(SESSION_EXPIRED_EVENT, onSessionExpired)
  }, [])

  const login = useCallback(async (email: string, password: string) => {
    const me = await api.post<CurrentUser>('/api/v1/auth/login', { email, password })
    setUser(me)
    return me
  }, [])

  const register = useCallback(async (email: string, password: string, passwordConfirmation: string) => {
    await api.post('/api/v1/auth/register', { email, password, passwordConfirmation })
  }, [])

  const logout = useCallback(async () => {
    await api.post('/api/v1/auth/logout')
    setUser(null)
  }, [])

  return (
    <AuthContext.Provider
      value={{ user, loading, networkUnavailable, retryAuthentication: loadCurrentUser, login, register, logout }}
    >
      {children}
    </AuthContext.Provider>
  )
}

export function useAuth(): AuthState {
  const ctx = useContext(AuthContext)
  if (!ctx) throw new Error('useAuth deve ser usado dentro de AuthProvider')
  return ctx
}
