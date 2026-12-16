import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { api, isNetworkUnavailableError } from '../api/client'
import { statusLabel, type AuditSummary } from '../audits/status'
import AuthenticatedHeader from '../components/AuthenticatedHeader'
import ApiUnavailable from '../components/ApiUnavailable'
import { TableSkeleton } from '../components/Skeleton'

interface AuditPage {
  content: AuditSummary[]
  page: number
  totalPages: number
  totalElements: number
}

export default function Dashboard() {
  const [audits, setAudits] = useState<AuditSummary[] | null>(null)
  const [page, setPage] = useState(0)
  const [totalPages, setTotalPages] = useState(0)
  const [totalElements, setTotalElements] = useState(0)
  const [error, setError] = useState<string | null>(null)
  const [serverWaking, setServerWaking] = useState(false)

  const load = useCallback(async () => {
    try {
      setError(null)
      setServerWaking(false)
      const result = await api.get<AuditPage>(`/api/v1/audits?page=${page}&size=20`)
      setAudits(result.content)
      setTotalPages(result.totalPages)
      setTotalElements(result.totalElements)
    } catch (err) {
      // Sem resposta HTTP (backend do Render acordando): estado amigável com retry,
      // em vez do erro genérico. Erros HTTP reais mantêm a mensagem de sempre.
      if (isNetworkUnavailableError(err)) setServerWaking(true)
      else setError('Não foi possível carregar suas auditorias agora.')
    }
  }, [page])

  useEffect(() => {
    load()
  }, [load])

  const deleteAccount = async () => {
    if (!window.confirm('Excluir sua conta? Todas as auditorias, achados e arquivos enviados serão apagados de forma definitiva.')) return
    if (!window.confirm('Confirma novamente? Os dados não poderão ser recuperados.')) return
    try {
      await api.delete('/api/v1/account')
      window.location.href = '/'
    } catch {
      setError('Não foi possível excluir a conta agora.')
    }
  }

  return (
    <main id="conteudo" className="page">
      <AuthenticatedHeader title="Minhas auditorias" />
      <div className="page-header">
        <Link className="btn btn-primary" to="/auditoria/nova">
          Nova auditoria
        </Link>
      </div>

      {error && <p role="alert" className="form-error">{error}</p>}
      {serverWaking && <ApiUnavailable onRetry={() => void load()} />}
      {audits === null && !error && !serverWaking && <TableSkeleton rows={6} />}
      {audits !== null && audits.length === 0 && (
        <p>
          Você ainda não enviou nenhum documento. <Link to="/auditoria/nova">Envie o primeiro PDF</Link>.
        </p>
      )}
      {audits !== null && audits.length > 0 && (
        <>
          <p className="text-muted">
            {totalElements === 1 ? '1 auditoria' : `${totalElements} auditorias`}
          </p>
          <div className="table-wrapper">
          <table className="table">
          <thead>
            <tr>
              <th>Criada em</th>
              <th>Status</th>
              <th>Achados</th>
              <th></th>
            </tr>
          </thead>
          <tbody>
            {audits.map((audit) => (
              <tr key={audit.id}>
                <td>{new Date(audit.createdAt).toLocaleString('pt-BR')}</td>
                <td>
                  <span className={`status status-${audit.status.toLowerCase()}`}>{statusLabel(audit.status)}</span>
                </td>
                <td>{audit.status === 'COMPLETED' ? audit.findingCount : '—'}</td>
                <td>
                  <Link to={`/auditoria/${audit.id}`}>Ver detalhes</Link>
                </td>
              </tr>
            ))}
          </tbody>
          </table>
          </div>
          {totalPages > 1 && (
            <nav className="pagination" aria-label="Paginação de auditorias">
              <button className="btn btn-ghost" type="button" disabled={page === 0} onClick={() => setPage((current) => current - 1)}>
                Anterior
              </button>
              <span>Página {page + 1} de {totalPages}</span>
              <button className="btn btn-ghost" type="button" disabled={page >= totalPages - 1} onClick={() => setPage((current) => current + 1)}>
                Próxima
              </button>
            </nav>
          )}
        </>
      )}
      <div className="danger-zone">
        <button type="button" className="btn btn-ghost" onClick={deleteAccount}>
          Excluir conta
        </button>
        <p className="text-muted">Apaga definitivamente sua conta, auditorias, achados e arquivos enviados.</p>
      </div>
    </main>
  )
}
