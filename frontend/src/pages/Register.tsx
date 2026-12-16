import { useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import { ApiError, isNetworkUnavailableError, SERVER_WAKING_MESSAGE } from '../api/client'
import AuthScene from '../components/AuthScene'
import PasswordField from '../components/PasswordField'

export default function Register() {
  const { register } = useAuth()
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [passwordConfirmation, setPasswordConfirmation] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [submitting, setSubmitting] = useState(false)
  const [done, setDone] = useState(false)

  async function onSubmit(event: FormEvent) {
    event.preventDefault()
    setError(null)
    if (password !== passwordConfirmation) {
      setError('As senhas não coincidem.')
      return
    }
    setSubmitting(true)
    try {
      await register(email, password, passwordConfirmation)
      setDone(true)
    } catch (err) {
      if (isNetworkUnavailableError(err)) setError(SERVER_WAKING_MESSAGE)
      else setError(err instanceof ApiError ? err.message : 'Não foi possível criar a conta agora. Tente novamente.')
    } finally {
      setSubmitting(false)
    }
  }

  if (done) {
    return (
      <main id="conteudo" className="auth-page">
      <AuthScene />
        <h1>Confirme seu e-mail</h1>
        <p>
          Enviamos um link de confirmação para <strong>{email}</strong>. Você já pode entrar, mas
          precisa confirmar o e-mail antes de enviar documentos para auditoria.
        </p>
        <Link className="btn btn-primary" to="/login">
          Ir para o login
        </Link>
      </main>
    )
  }

  return (
    <main id="conteudo" className="auth-page">
      <AuthScene />
      <h1>Criar conta</h1>
      <form className="form" onSubmit={onSubmit}>
        <label htmlFor="email">E-mail</label>
        <input id="email" name="email" type="email" required value={email} onChange={(e) => setEmail(e.target.value)} />
        <label htmlFor="password">Senha (mínimo 10 caracteres)</label>
        <PasswordField
          id="password"
          name="password"
         
          required
          minLength={10}
          value={password}
          onChange={(e) => setPassword(e.target.value)}
        />
        <label htmlFor="password-confirmation">Confirme a senha</label>
        <PasswordField
          id="password-confirmation"
          name="passwordConfirmation"
         
          required
          minLength={10}
          value={passwordConfirmation}
          onChange={(e) => setPasswordConfirmation(e.target.value)}
        />
        {error && <p role="alert" className="form-error">{error}</p>}
        <button className="btn btn-primary" type="submit" disabled={submitting}>
          {submitting ? 'Criando...' : 'Criar conta'}
        </button>
      </form>
      <p className="legal-meta">
        Ao criar a conta, seus dados são usados apenas para autenticação e funcionamento do
        serviço. Consulte a <Link to="/privacidade">Política de Privacidade</Link>.
      </p>
      <p>
        Já tem conta? <Link to="/login">Entrar</Link>
      </p>
      <Link className="btn btn-ghost" to="/">
        Voltar ao início
      </Link>
    </main>
  )
}
