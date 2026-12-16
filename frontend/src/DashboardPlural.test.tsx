import { cleanup, render, screen } from '@testing-library/react'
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

function stubDashboard(totalElements: number) {
  const audits = Array.from({ length: totalElements }, (_, i) => ({
    id: `a${i}`,
    status: 'COMPLETED',
    failureCode: null,
    failureMessage: null,
    findingCount: 0,
    createdAt: '2026-11-01T10:00:00Z',
  }))
  vi.stubGlobal('fetch', vi.fn(async (input: RequestInfo | URL) => {
    const url = String(input)
    if (url.endsWith('/api/v1/auth/me')) return jsonResponse(200, ME)
    if (url.includes('/api/v1/audits')) {
      return jsonResponse(200, { content: audits, page: 0, totalPages: 1, totalElements })
    }
    return jsonResponse(404, { detail: 'não encontrado' })
  }))
}

beforeEach(() => { window.history.pushState({}, '', '/dashboard') })
afterEach(() => { cleanup(); window.history.pushState({}, '', '/'); vi.unstubAllGlobals() })

describe('Dashboard pluralização do total de auditorias', () => {
  it('usa singular quando há exatamente 1 auditoria', async () => {
    stubDashboard(1)
    render(<App />)

    expect(await screen.findByText('1 auditoria')).toBeInTheDocument()
    expect(screen.queryByText(/auditoria\(s\)/)).not.toBeInTheDocument()
  })

  it('usa plural quando há mais de 1 auditoria', async () => {
    stubDashboard(3)
    render(<App />)

    expect(await screen.findByText('3 auditorias')).toBeInTheDocument()
    expect(screen.queryByText(/auditoria\(s\)/)).not.toBeInTheDocument()
  })
})
