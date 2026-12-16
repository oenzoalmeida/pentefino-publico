import { cleanup, render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, expect, it, vi } from 'vitest'
import AdminUsersSection from './pages/AdminUsersSection'
import { AuthContext } from './auth/AuthContext'

function jsonResponse(status: number, body: unknown): Response {
  return {
    ok: status >= 200 && status < 300,
    status,
    headers: { get: (name: string) => name.toLowerCase() === 'content-type' ? 'application/json' : null },
    json: async () => body,
  } as Response
}

const ADMIN = { id: 'admin-1', email: 'central@example.com', emailVerified: true, role: 'ADMIN' as const, mustChangePassword: false }

const USERS = [
  { id: 'admin-1', email: 'central@example.com', role: 'ADMIN', status: 'ACTIVE', emailVerifiedAt: '2026-10-30T00:00:00Z', createdAt: '2026-10-30T00:00:00Z' },
  { id: 'client-1', email: 'cliente@example.com', role: 'CLIENTE', status: 'ACTIVE', emailVerifiedAt: '2026-10-30T00:00:00Z', createdAt: '2026-10-30T01:00:00Z' },
  { id: 'client-2', email: 'pendente@example.com', role: 'CLIENTE', status: 'PENDING_VERIFICATION', emailVerifiedAt: null, createdAt: '2026-10-30T02:00:00Z' },
]

function renderSection() {
  return render(
    <AuthContext.Provider value={{ user: ADMIN, loading: false, networkUnavailable: false, retryAuthentication: async () => {}, login: async () => ADMIN, register: async () => {}, logout: async () => {} }}>
      <AdminUsersSection />
    </AuthContext.Provider>,
  )
}

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
})

it('lists all users and shows the own-account toggle present but disabled', async () => {
  vi.stubGlobal('fetch', vi.fn(async (input: RequestInfo | URL) => {
    const path = new URL(input.toString(), 'http://localhost').pathname
    if (path === '/api/v1/admin/users') return jsonResponse(200, USERS)
    return jsonResponse(404, {})
  }))

  renderSection()

  expect(await screen.findByText('cliente@example.com')).toBeInTheDocument()
  // A própria conta permanece visível no inventário, com o controle indisponível.
  expect(screen.getByText('central@example.com')).toBeInTheDocument()
  const selfToggle = screen.getByRole('button', { name: /Desativar central@example\.com \(indisponível/ })
  expect(selfToggle).toBeDisabled()
  // Explicação visível sem hover.
  expect(screen.getByText('Sua conta não pode ser alterada aqui.')).toBeInTheDocument()
  const otherToggle = screen.getByRole('button', { name: 'Desativar' })
  expect(otherToggle).toBeEnabled()
})

it('keeps the pending-verification toggle disabled with a visible reason and never calls the API', async () => {
  const fetchMock = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
    void init
    const path = new URL(input.toString(), 'http://localhost').pathname
    if (path === '/api/v1/admin/users') return jsonResponse(200, USERS)
    if (path === '/api/health') return jsonResponse(200, { status: 'ok' })
    return jsonResponse(404, {})
  })
  vi.stubGlobal('fetch', fetchMock)

  renderSection()

  expect(await screen.findByText('pendente@example.com')).toBeInTheDocument()
  const pendingToggle = screen.getByRole('button', { name: /Ativar pendente@example\.com \(indisponível/ })
  expect(pendingToggle).toBeDisabled()
  expect(screen.getByText('Aguardando verificação de e-mail.')).toBeInTheDocument()
  await userEvent.click(pendingToggle)
  const patchCalls = fetchMock.mock.calls.filter(([, init]) => (init as RequestInit | undefined)?.method === 'PATCH')
  expect(patchCalls).toHaveLength(0)
})

it('deactivates a user through the API and updates the row', async () => {
  let patchBody: string | undefined
  vi.stubGlobal('fetch', vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
    const path = new URL(input.toString(), 'http://localhost').pathname
    if (path === '/api/v1/admin/users' && (!init?.method || init.method === 'GET')) return jsonResponse(200, USERS)
    if (path === '/api/v1/admin/users/client-1' && init?.method === 'PATCH') {
      patchBody = String(init.body)
      return jsonResponse(200, { ...USERS[1], status: 'DISABLED' })
    }
    if (path === '/api/health') return jsonResponse(200, { status: 'ok' })
    return jsonResponse(404, {})
  }))

  renderSection()
  await userEvent.click(await screen.findByRole('button', { name: 'Desativar' }))

  await waitFor(() => expect(screen.getByText('Desativado')).toBeInTheDocument())
  expect(patchBody).toBe('{"active":false}')
  expect(await screen.findByRole('button', { name: 'Ativar' })).toBeInTheDocument()
})

it('shows the last-admin guard message from the API', async () => {
  vi.stubGlobal('fetch', vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
    const path = new URL(input.toString(), 'http://localhost').pathname
    if (path === '/api/v1/admin/users' && (!init?.method || init.method === 'GET')) return jsonResponse(200, USERS)
    if (path === '/api/v1/admin/users/client-1' && init?.method === 'PATCH') {
      return jsonResponse(409, { code: 'INVALID_STATE_TRANSITION', detail: 'Não é possível desativar o último administrador ativo' })
    }
    if (path === '/api/health') return jsonResponse(200, { status: 'ok' })
    return jsonResponse(404, {})
  }))

  renderSection()
  await userEvent.click(await screen.findByRole('button', { name: 'Desativar' }))

  expect(await screen.findByRole('alert')).toHaveTextContent('Não é possível desativar o último administrador ativo.')
})
