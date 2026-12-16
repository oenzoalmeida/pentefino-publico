import { cleanup, render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import App from './App'

/**
 * Poucos testes cobrindo o fluxo real do MVP pela UI (sem infraestrutura pesada): cadastro/login,
 * upload, auditoria concluída com findings, exclusão. O backend é substituído por um mock de
 * fetch com um roteador simples baseado em URL/método — o contrato HTTP real é validado pelos
 * testes de integração do backend (MockMvc); aqui o que importa é que as telas se conectam
 * corretamente a esse contrato.
 */

interface AuditRecord {
  id: string
  status: string
  failureCode: string | null
  failureMessage: string | null
  findingCount: number
  createdAt: string
  startedAt: string | null
  completedAt: string | null
}

function jsonResponse(status: number, body: unknown): Response {
  return {
    ok: status >= 200 && status < 300,
    status,
    headers: { get: (name: string) => (name.toLowerCase() === 'content-type' ? 'application/json' : null) },
    json: async () => body,
  } as Response
}

function installBackendMock() {
  let currentUser: { id: string; email: string; emailVerified: boolean; role: 'CLIENTE' } | null = null
  const audit: AuditRecord = {
    id: 'audit-1',
    status: 'CREATED',
    failureCode: null,
    failureMessage: null,
    findingCount: 0,
    createdAt: new Date().toISOString(),
    startedAt: null,
    completedAt: null,
  }
  let created = false
  let deleted = false

  const fetchMock = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
    const rawUrl = typeof input === 'string' ? input : input.toString()
    const path = new URL(rawUrl, 'http://localhost').pathname
    const method = (init?.method ?? 'GET').toUpperCase()

    if (path === '/api/health') return jsonResponse(200, { status: 'ok' })

    if (path === '/api/v1/auth/me') {
      return currentUser ? jsonResponse(200, currentUser) : jsonResponse(401, { detail: 'Não autenticado' })
    }
    if (path === '/api/v1/auth/login' && method === 'POST') {
      currentUser = { id: 'user-1', email: 'user@example.com', emailVerified: true, role: 'CLIENTE' }
      return jsonResponse(200, currentUser)
    }

    if (path === '/api/v1/audits' && method === 'POST') {
      // Simula o processamento em background já concluído: o objetivo aqui é validar a
      // navegação/renderização, não o tempo real de polling (já coberto no backend).
      created = true
      audit.status = 'COMPLETED'
      audit.findingCount = 1
      return jsonResponse(201, audit)
    }
    if (path === '/api/v1/audits' && method === 'GET') {
      return jsonResponse(200, { content: created && !deleted ? [audit] : [] })
    }
    if (path === `/api/v1/audits/${audit.id}` && method === 'GET') {
      return deleted ? jsonResponse(404, { detail: 'not found' }) : jsonResponse(200, audit)
    }
    if (path === `/api/v1/audits/${audit.id}/findings`) {
      return jsonResponse(200, [
        { id: 'f1', category: 'INCONSISTENCY', severity: 'MEDIUM', title: 'Valor divergente', description: 'Descrição do achado', pageStart: 1, pageEnd: 1, evidence: 'trecho', recommendation: 'Revisar', confidence: 0.8 },
      ])
    }
    if (path === `/api/v1/audits/${audit.id}` && method === 'DELETE') {
      deleted = true
      return jsonResponse(204, undefined)
    }

    return jsonResponse(404, { detail: 'not found' })
  })
  vi.stubGlobal('fetch', fetchMock)
  return { audit }
}

beforeEach(() => {
  window.history.pushState({}, '', '/')
})

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
  vi.restoreAllMocks()
})

describe('fluxo completo pela UI', () => {
  it('login -> upload -> auditoria concluída com findings -> exclusão', async () => {
    installBackendMock()
    const user = userEvent.setup()
    vi.spyOn(window, 'confirm').mockReturnValue(true)

    window.history.pushState({}, '', '/login')
    render(<App />)

    await user.type(await screen.findByLabelText('E-mail'), 'user@example.com')
    await user.type(screen.getByLabelText('Senha'), 'Sup3rSecreta!!')
    await user.click(screen.getByRole('button', { name: 'Entrar' }))

    expect(await screen.findByRole('heading', { name: 'Minhas auditorias' })).toBeInTheDocument()
    expect(await screen.findByText(/nenhum documento/i)).toBeInTheDocument()

    await user.click(screen.getByRole('link', { name: 'Nova auditoria' }))
    expect(await screen.findByRole('heading', { name: 'Nova auditoria' })).toBeInTheDocument()

    const file = new File(['%PDF-1.4 conteudo de teste'], 'documento.pdf', { type: 'application/pdf' })
    const fileInput = screen.getByLabelText('Arquivo PDF') as HTMLInputElement
    await user.upload(fileInput, file)
    await user.click(screen.getByRole('button', { name: 'Analisar documento' }))

    expect(await screen.findByRole('heading', { name: 'Auditoria' })).toBeInTheDocument()
    expect(await screen.findByText('Valor divergente')).toBeInTheDocument();
    expect(screen.getByText('Concluída')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Excluir' }))
    await waitFor(() => expect(window.confirm).toHaveBeenCalled())

    expect(await screen.findByRole('heading', { name: 'Minhas auditorias' })).toBeInTheDocument()
    expect(await screen.findByText(/nenhum documento/i)).toBeInTheDocument()
  })
})
