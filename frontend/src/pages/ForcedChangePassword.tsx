import { useState, type FormEvent } from 'react'
import { api, ApiError, isNetworkUnavailableError, SERVER_WAKING_MESSAGE } from '../api/client'
import AuthScene from '../components/AuthScene'
import PasswordField from '../components/PasswordField'

export default function ForcedChangePassword() {
  const [currentPassword, setCurrentPassword] = useState('')
  const [password, setPassword] = useState('')
  const [passwordConfirmation, setPasswordConfirmation] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [submitting, setSubmitting] = useState(false)
  const [done, setDone] = useState(false)

  async function onSubmit(event: FormEvent) {
    event.preventDefault()
    if (password !== passwordConfirmation) {
      setError('As senhas não coincidem.')
      return
    }
    setSubmitting(true)
    setError(null)
    try {
      await api.post('/api/v1/auth/password/change', { currentPassword, newPassword: password, passwordConfirmation })
      setDone(true)
    } catch (err) {
      if (isNetworkUnavailableError(err)) setError(SERVER_WAKING_MESSAGE)
      else setError(err instanceof ApiError ? err.message : 'Não foi possível definir a nova senha.')
    } finally {
      setSubmitting(false)
    }
  }

  function goToLogin() {
    // A troca invalida todas as sessões no backend; recarregar força /me a falhar (401)
    // e o app volta limpo para a tela de login.
    window.location.assign('/login')
  }

  return (
    <main id="conteudo" className="auth-page">
      <AuthScene />
      <h1>Crie sua senha definitiva</h1>
      {done ? (
        <><p>Senha definida com sucesso. Entre novamente com a nova senha.</p><button className="btn btn-primary" onClick={goToLogin}>Ir para o login</button></>
      ) : (
        <>
          <p>Por segurança, você precisa trocar a senha temporária antes de continuar.</p>
          <form className="form" onSubmit={onSubmit}>
            <label htmlFor="current-password">Senha temporária</label>
            <PasswordField id="current-password" required autoComplete="current-password" value={currentPassword} onChange={(e) => setCurrentPassword(e.target.value)} />
            <label htmlFor="password">Nova senha (mínimo 10 caracteres)</label>
            <PasswordField id="password" required minLength={10} autoComplete="new-password" value={password} onChange={(e) => setPassword(e.target.value)} />
            <label htmlFor="password-confirmation">Confirme a nova senha</label>
            <PasswordField id="password-confirmation" required minLength={10} autoComplete="new-password" value={passwordConfirmation} onChange={(e) => setPasswordConfirmation(e.target.value)} />
            {error && <p role="alert" className="form-error">{error}</p>}
            <button className="btn btn-primary" type="submit" disabled={submitting}>{submitting ? 'Salvando...' : 'Definir nova senha'}</button>
          </form>
        </>
      )}
    </main>
  )
}
