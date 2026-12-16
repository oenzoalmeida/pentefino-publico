import { cleanup, render, screen, waitFor } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import App from './App'

function jsonResponse(status: number, body: unknown) {
  return {
    ok: status >= 200 && status < 300,
    status,
    headers: { get: (name: string) => (name.toLowerCase() === 'content-type' ? 'application/json' : null) },
    json: async () => body,
  } as Response
}

const ME = { id: 'u1', email: 'user@example.com', role: 'USER', mustChangePassword: false }

function auditJson(overrides: Record<string, unknown>) {
  return {
    id: 'a1', status: 'COMPLETED', failureCode: null, failureMessage: null, findingCount: 0,
    createdAt: '2026-11-01T10:00:00Z', startedAt: '2026-11-01T10:00:01Z', completedAt: '2026-11-01T10:00:05Z',
    ...overrides,
  }
}

function stubFetch(audit: unknown, findings: unknown[]) {
  vi.stubGlobal('fetch', vi.fn(async (input: RequestInfo | URL) => {
    const url = String(input)
    if (url.endsWith('/api/v1/auth/me')) return jsonResponse(200, ME)
    if (url.includes('/findings')) return jsonResponse(200, findings)
    if (url.includes('/api/v1/audits/')) return jsonResponse(200, audit)
    return jsonResponse(404, { detail: 'não encontrado' })
  }))
}

beforeEach(() => { window.history.pushState({}, '', '/auditoria/a1') })
afterEach(() => { cleanup(); window.history.pushState({}, '', '/'); vi.unstubAllGlobals() })

describe('AuditDetail cobertura da análise', () => {
  it('avisa quando a análise cobriu só parte do documento e nunca soa completa', async () => {
    stubFetch(auditJson({ inputCharsTotal: 250000, inputCharsAnalyzed: 100000 }), [])
    render(<App />)

    const warning = await screen.findByRole('alert')
    expect(warning).toHaveTextContent('Análise parcial')
    expect(warning).toHaveTextContent('250.000')
    expect(warning).toHaveTextContent('100.000')
    expect(warning).toHaveTextContent('40%')
    // Zero achados em análise parcial não pode soar como "documento inteiro limpo".
    expect(screen.getByText('Nenhum problema encontrado na parte analisada do documento.')).toBeInTheDocument()
    expect(screen.queryByText('Nenhum problema encontrado neste documento.')).not.toBeInTheDocument()
  })

  it('confirma análise completa quando nada foi truncado', async () => {
    stubFetch(auditJson({ inputCharsTotal: 4200, inputCharsAnalyzed: 4200 }), [])
    render(<App />)

    await waitFor(() => expect(screen.getByText(/Documento analisado por completo/)).toBeInTheDocument())
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
    expect(screen.getByText('Nenhum problema encontrado neste documento.')).toBeInTheDocument()
  })

  it('não exibe cobertura para auditorias antigas sem o dado', async () => {
    stubFetch(auditJson({ inputCharsTotal: null, inputCharsAnalyzed: null }), [])
    render(<App />)

    await waitFor(() => expect(screen.getByText('Nenhum problema encontrado neste documento.')).toBeInTheDocument())
    expect(screen.queryByText(/Análise parcial/)).not.toBeInTheDocument()
    expect(screen.queryByText(/Documento analisado por completo/)).not.toBeInTheDocument()
  })
})
