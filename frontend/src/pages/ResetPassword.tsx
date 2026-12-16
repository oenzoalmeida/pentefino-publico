import { useState, type FormEvent } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { api, ApiError, isNetworkUnavailableError, SERVER_WAKING_MESSAGE } from '../api/client'
import AuthScene from '../components/AuthScene'
import PasswordField from '../components/PasswordField'

export default function ResetPassword() {
  const [searchParams] = useSearchParams()
  const token = searchParams.get('token')
  const [password, setPassword] = useState('')
  const [passwordConfirmation, setPasswordConfirmation] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [submitting, setSubmitting] = useState(false)
  const [done, setDone] = useState(false)

  async function onSubmit(event: FormEvent) {
    event.preventDefault()
    if (!token) return
    if (password !== passwordConfirmation) {
      setError('As senhas não coincidem.')
      return
    }
    setSubmitting(true)
    setError(null)
    try {
      await api.post('/api/v1/auth/password/reset', { token, newPassword: password, passwordConfirmation })
      setDone(true)
    } catch (err) {
      if (isNetworkUnavailableError(err)) setError(SERVER_WAKING_MESSAGE)
      else setError(err instanceof ApiError ? err.message : 'Não foi possível redefinir a senha.')
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <main id="conteudo" className="auth-page">
      <AuthScene />
      <h1>Crie uma nova senha</h1>
      {!token ? <p role="alert" className="form-error">Link de redefinição inválido.</p> : done ? (
        <><p>Senha alterada com sucesso.</p><Link className="btn btn-primary" to="/login">Entrar</Link></>
      ) : (
        <form className="form" onSubmit={onSubmit}>
          <label htmlFor="password">Nova senha (mínimo 10 caracteres)</label>
          <PasswordField id="password" required minLength={10} value={password} onChange={(e) => setPassword(e.target.value)} />
          <label htmlFor="password-confirmation">Confirme a nova senha</label>
          <PasswordField id="password-confirmation" required minLength={10} value={passwordConfirmation} onChange={(e) => setPasswordConfirmation(e.target.value)} />
          {error && <p role="alert" className="form-error">{error}</p>}
          <button className="btn btn-primary" type="submit" disabled={submitting}>{submitting ? 'Salvando...' : 'Salvar nova senha'}</button>
        </form>
      )}
    </main>
  )
}
