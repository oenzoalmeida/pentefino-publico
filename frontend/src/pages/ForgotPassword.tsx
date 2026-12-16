import { useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { api, isNetworkUnavailableError, SERVER_WAKING_MESSAGE } from '../api/client'
import AuthScene from '../components/AuthScene'

export default function ForgotPassword() {
  const [email, setEmail] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [done, setDone] = useState(false)
  const [error, setError] = useState<string | null>(null)

  async function onSubmit(event: FormEvent) {
    event.preventDefault()
    setError(null)
    setSubmitting(true)
    try {
      await api.post('/api/v1/auth/password/forgot', { email })
      setDone(true)
    } catch (err) {
      setError(isNetworkUnavailableError(err) ? SERVER_WAKING_MESSAGE : 'Não foi possível solicitar a redefinição agora. Tente novamente.')
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <main id="conteudo" className="auth-page">
      <AuthScene />
      <h1>Redefinir senha</h1>
      {done ? <p>Se existir uma conta para esse e-mail, enviaremos um link de redefinição.</p> : (
        <form className="form" onSubmit={onSubmit}>
          <label htmlFor="email">E-mail</label>
          <input id="email" type="email" required value={email} onChange={(e) => setEmail(e.target.value)} />
          {error && <p role="alert" className="form-error">{error}</p>}
          <button className="btn btn-primary" type="submit" disabled={submitting}>{submitting ? 'Enviando...' : 'Enviar link'}</button>
        </form>
      )}
      <Link className="btn btn-ghost" to="/login">Voltar ao login</Link>
    </main>
  )
}
