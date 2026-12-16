import { useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { api, ApiError, isNetworkUnavailableError, SERVER_WAKING_MESSAGE } from '../api/client'
import AuthenticatedHeader from '../components/AuthenticatedHeader'

export default function NewAudit() {
  const navigate = useNavigate()
  const [file, setFile] = useState<File | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [submitting, setSubmitting] = useState(false)

  async function onSubmit(event: FormEvent) {
    event.preventDefault()
    if (!file) {
      setError('Selecione um arquivo PDF.')
      return
    }
    if (file.size > 20 * 1024 * 1024) {
      setError('O arquivo ultrapassa 20 MB. Escolha um PDF menor.')
      return
    }
    if (!file.name.toLowerCase().endsWith('.pdf')) {
      setError('Selecione um documento no formato PDF.')
      return
    }
    setError(null)
    setSubmitting(true)
    try {
      const form = new FormData()
      form.append('file', file)
      const audit = await api.postForm<{ id: string }>('/api/v1/audits', form)
      navigate(`/auditoria/${audit.id}`)
    } catch (err) {
      if (err instanceof ApiError && err.code === 'EMAIL_NOT_VERIFIED') {
        setError('Confirme seu e-mail antes de enviar documentos. Verifique sua caixa de entrada.')
      } else if (err instanceof ApiError) {
        setError(err.message)
      } else if (isNetworkUnavailableError(err)) {
        // Sem resposta do servidor (backend acordando): mensagem amigável; o botão de
        // envio refaz a chamada. Erros HTTP reais continuam com a mensagem verdadeira.
        setError(SERVER_WAKING_MESSAGE)
      } else {
        setError('Não foi possível enviar o arquivo agora. Tente novamente.')
      }
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <main id="conteudo" className="page">
      <AuthenticatedHeader title="Nova auditoria" />
      <p className="text-muted">
        Envie um PDF de até 20 MB e 200 páginas. O documento precisa ter texto que você consiga selecionar e copiar. Fotos de páginas e arquivos digitalizados apenas como imagem ainda não podem ser analisados.
      </p>
      <p className="text-muted">A análise aponta possíveis problemas, mas não substitui a conferência de uma pessoa.</p>
      <form className="form" onSubmit={onSubmit}>
        <label htmlFor="file">Arquivo PDF</label>
        <input
          id="file"
          name="file"
          type="file"
          accept="application/pdf"
          onChange={(e) => { setFile(e.target.files?.[0] ?? null); setError(null) }}
        />
        {error && <p role="alert" className="form-error">{error}</p>}
        <button className="btn btn-primary" type="submit" disabled={submitting || !file}>
          {submitting ? 'Enviando...' : 'Analisar documento'}
        </button>
      </form>
      <Link className="btn btn-ghost" to="/dashboard">
        Cancelar
      </Link>
    </main>
  )
}
