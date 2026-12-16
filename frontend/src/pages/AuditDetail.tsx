import { useCallback, useEffect, useRef, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { api, ApiError, isNetworkUnavailableError } from '../api/client'
import { statusLabel, severityLabel, type AuditSummary, type Finding } from '../audits/status'
import AuthenticatedHeader from '../components/AuthenticatedHeader'
import { PageSkeleton } from '../components/Skeleton'
import ApiUnavailable from '../components/ApiUnavailable'

const ACTIVE_STATUSES = new Set(['CREATED', 'QUEUED', 'PROCESSING'])
const numberFmt = new Intl.NumberFormat('pt-BR')

function coverageOf(audit: AuditSummary): { total: number; analyzed: number; partial: boolean } | null {
  if (audit.inputCharsTotal == null || audit.inputCharsAnalyzed == null) return null
  return {
    total: audit.inputCharsTotal,
    analyzed: audit.inputCharsAnalyzed,
    partial: audit.inputCharsAnalyzed < audit.inputCharsTotal,
  }
}
const CANCELLABLE_STATUSES = new Set(['CREATED', 'QUEUED'])

export default function AuditDetail() {
  const { id } = useParams<{ id: string }>()
  const navigate = useNavigate()
  const [audit, setAudit] = useState<AuditSummary | null>(null)
  const [findings, setFindings] = useState<Finding[] | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [temporaryError, setTemporaryError] = useState<string | null>(null)
  const [serverWaking, setServerWaking] = useState(false)
  const [busy, setBusy] = useState(false)
  const hasLoaded = useRef(false)

  const load = useCallback(async () => {
    if (!id) return
    try {
      setServerWaking(false)
      const current = await api.get<AuditSummary>(`/api/v1/audits/${id}`)
      setAudit(current)
      hasLoaded.current = true
      setTemporaryError(null)
      if (current.status === 'COMPLETED') {
        setFindings(await api.get<Finding[]>(`/api/v1/audits/${id}/findings`))
      }
    } catch (err) {
      if (err instanceof ApiError && (err.status === 401 || err.status === 403 || err.status === 404)) {
        setError(err.status === 404 ? 'Auditoria não encontrada.' : 'Sua sessão não está mais autorizada.')
      } else if (isNetworkUnavailableError(err) && !hasLoaded.current) {
        // Sem resposta HTTP no primeiro carregamento (backend do Render acordando):
        // estado amigável com retry, em vez de erro genérico ou tela travada.
        setServerWaking(true)
      } else if (hasLoaded.current) {
        setTemporaryError('Conexão temporariamente indisponível. Tentando novamente...')
      } else {
        setError('Não foi possível carregar a auditoria.')
      }
    }
  }, [id])

  useEffect(() => {
    load()
  }, [load])

  useEffect(() => {
    if (!audit || !ACTIVE_STATUSES.has(audit.status)) return
    const timer = window.setInterval(load, 2500)
    return () => window.clearInterval(timer)
  }, [audit, load])

  async function cancel() {
    if (!id) return
    setBusy(true)
    try {
      await api.post(`/api/v1/audits/${id}/cancel`)
      await load()
    } catch {
      setError('Não foi possível cancelar esta auditoria.')
    } finally {
      setBusy(false)
    }
  }

  async function remove() {
    if (!id) return
    if (!window.confirm('Excluir esta auditoria? O documento original, os achados e o histórico serão apagados definitivamente.')) return
    setBusy(true)
    try {
      await api.delete(`/api/v1/audits/${id}`)
      navigate('/dashboard')
    } catch {
      setError('Não foi possível excluir esta auditoria.')
      setBusy(false)
    }
  }

  if (error) {
    return (
      <main id="conteudo" className="page">
        <p role="alert" className="form-error">{error}</p>
        <Link className="btn btn-ghost" to="/dashboard">
          Voltar
        </Link>
      </main>
    )
  }

  if (!audit && serverWaking) {
    return (
      <main id="conteudo" className="page">
        <ApiUnavailable onRetry={() => void load()} />
      </main>
    )
  }

  if (!audit) {
    return (
      <main id="conteudo" className="page">
        <PageSkeleton />
      </main>
    )
  }

  return (
    <main id="conteudo" className="page">
      <Link to="/dashboard">&larr; Minhas auditorias</Link>
      <AuthenticatedHeader title="Auditoria" />
      {temporaryError && <p role="status" className="text-muted">{temporaryError}</p>}
      <p>
        <span className={`status status-${audit.status.toLowerCase()}`}>{statusLabel(audit.status)}</span>
      </p>

      {ACTIVE_STATUSES.has(audit.status) && <p>Processando seu documento. Esta página é atualizada automaticamente.</p>}
      {audit.status === 'FAILED' && (
        <p role="alert" className="form-error">
          Falha no processamento: {audit.failureMessage ?? audit.failureCode}
        </p>
      )}
      {audit.status === 'CANCELLED' && <p>Esta auditoria foi cancelada.</p>}

      {audit.status === 'COMPLETED' && (() => {
        const coverage = coverageOf(audit)
        if (!coverage) return null
        return coverage.partial ? (
          <p role="alert" className="form-error">
            Análise parcial: o documento tem {numberFmt.format(coverage.total)} caracteres de texto e o limite
            por análise cobriu {numberFmt.format(coverage.analyzed)} (
            {Math.round((coverage.analyzed / Math.max(coverage.total, 1)) * 100)}%). Problemas fora da parte
            analisada podem não aparecer abaixo — considere dividir o documento e analisar as partes separadamente.
          </p>
        ) : (
          <p className="text-muted">
            Documento analisado por completo ({numberFmt.format(coverage.total)} caracteres de texto).
          </p>
        )
      })()}

      {audit.status === 'COMPLETED' && (
        <p className="text-muted">Os pontos encontrados são sugestões da inteligência artificial. Confira as informações no documento antes de tomar uma decisão.</p>
      )}

      {audit.status === 'COMPLETED' && findings && (
        findings.length === 0 ? (
          <p>
            {coverageOf(audit)?.partial
              ? 'Nenhum problema encontrado na parte analisada do documento.'
              : 'Nenhum problema encontrado neste documento.'}
          </p>
        ) : (
          <ul className="findings">
            {findings.map((finding) => (
              <li key={finding.id} className="finding">
                <div className="finding-header">
                  <span className={`badge severity-${finding.severity.toLowerCase()}`}>{severityLabel(finding.severity)}</span>
                  <strong>{finding.title}</strong>
                  {finding.pageStart && (
                    <span className="text-muted">
                      {' '}
                      — página {finding.pageStart}
                      {finding.pageEnd && finding.pageEnd !== finding.pageStart ? `–${finding.pageEnd}` : ''}
                    </span>
                  )}
                </div>
                <p>{finding.description}</p>
                {finding.evidence && <blockquote>{finding.evidence}</blockquote>}
                <p className="text-muted">Recomendação: {finding.recommendation}</p>
              </li>
            ))}
          </ul>
        )
      )}

      <div className="actions">
        {CANCELLABLE_STATUSES.has(audit.status) && (
          <button className="btn btn-ghost" onClick={cancel} disabled={busy}>
            Cancelar
          </button>
        )}
        <button className="btn btn-ghost" onClick={remove} disabled={busy}>
          Excluir
        </button>
      </div>
    </main>
  )
}
