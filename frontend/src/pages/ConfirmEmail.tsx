import { useEffect, useRef, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { api, ApiError, isNetworkUnavailableError, SERVER_WAKING_MESSAGE } from '../api/client'
import AuthScene from '../components/AuthScene'

type Status = 'loading' | 'success' | 'error'

export default function ConfirmEmail() {
  const [searchParams] = useSearchParams()
  const token = searchParams.get('token')
  const [status, setStatus] = useState<Status>('loading')
  const [error, setError] = useState<string | null>(null)
  const requested = useRef(false)

  useEffect(() => {
    if (requested.current) return
    requested.current = true

    if (!token) {
      setStatus('error')
      setError('Link de confirmação inválido: nenhum token foi informado.')
      return
    }

    api
      .post('/api/v1/auth/email-verification', { token })
      .then(() => setStatus('success'))
      .catch((err) => {
        setStatus('error')
        if (isNetworkUnavailableError(err)) setError(SERVER_WAKING_MESSAGE)
        else setError(err instanceof ApiError ? err.message : 'Não foi possível confirmar seu e-mail agora.')
      })
  }, [token])

  return (
    <main id="conteudo" className="auth-page">
      <AuthScene />
      <h1>Confirmação de e-mail</h1>

      {status === 'loading' && <p>Confirmando seu e-mail...</p>}

      {status === 'success' && (
        <>
          <p>Seu e-mail foi confirmado. Você já pode enviar documentos para auditoria.</p>
          <Link className="btn btn-primary" to="/login">
            Ir para o login
          </Link>
        </>
      )}

      {status === 'error' && (
        <>
          <p role="alert" className="form-error">{error}</p>
          <p>O link pode ter expirado ou já ter sido usado. Faça login e solicite um novo e-mail de confirmação.</p>
          <Link className="btn btn-primary" to="/login">
            Ir para o login
          </Link>
        </>
      )}
    </main>
  )
}
