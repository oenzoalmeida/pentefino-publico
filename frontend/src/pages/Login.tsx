import { useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import { ApiError, isNetworkUnavailableError, SERVER_WAKING_MESSAGE } from '../api/client'
import AuthScene from '../components/AuthScene'
import PasswordField from '../components/PasswordField'

export default function Login() {
  const { login } = useAuth()
  const navigate = useNavigate()
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [submitting, setSubmitting] = useState(false)

  async function onSubmit(event: FormEvent) {
    event.preventDefault()
    setError(null)
    setSubmitting(true)
    try {
      const user = await login(email, password)
      navigate(user.role === 'ADMIN' ? '/admin' : '/dashboard')
    } catch (err) {
      // Sem resposta do servidor (backend acordando): mensagem amigável; o próprio botão
      // "Entrar" refaz a chamada. 401/403 reais continuam com a mensagem de credencial.
      if (isNetworkUnavailableError(err)) setError(SERVER_WAKING_MESSAGE)
      else setError(err instanceof ApiError ? 'E-mail ou senha inválidos.' : 'Não foi possível entrar agora. Tente novamente.')
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <main id="conteudo" className="auth-page">
      <AuthScene />
      <h1>Entrar</h1>
      <form className="form" onSubmit={onSubmit}>
        <label htmlFor="email">E-mail</label>
        <input id="email" name="email" type="email" required value={email} onChange={(e) => setEmail(e.target.value)} />
        <label htmlFor="password">Senha</label>
        <PasswordField id="password" name="password" required value={password} onChange={(e) => setPassword(e.target.value)} />
        {error && <p role="alert" className="form-error">{error}</p>}
        <button className="btn btn-primary" type="submit" disabled={submitting}>
          {submitting ? 'Entrando...' : 'Entrar'}
        </button>
      </form>
      <p>
        Ainda não tem conta? <Link to="/cadastro">Criar conta</Link>
      </p>
      <p><Link to="/esqueci-a-senha">Esqueci minha senha</Link></p>
      <Link className="btn btn-ghost" to="/">
        Voltar ao início
      </Link>
    </main>
  )
}
