import { cleanup, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, expect, it, vi } from 'vitest'
import App from './App'

function jsonResponse(status: number, body: unknown): Response {
  return {
    ok: status >= 200 && status < 300,
    status,
    headers: { get: (name: string) => name.toLowerCase() === 'content-type' ? 'application/json' : null },
    json: async () => body,
  } as Response
}

afterEach(() => {
  cleanup()
  window.history.pushState({}, '', '/')
  vi.unstubAllGlobals()
})

it('blocks a CLIENTE who types /admin manually', async () => {
  vi.stubGlobal('fetch', vi.fn(async (input: RequestInfo | URL) => {
    const path = new URL(input.toString(), 'http://localhost').pathname
    if (path === '/api/v1/auth/me') {
      return jsonResponse(200, { id: 'client-1', email: 'cliente@example.com', emailVerified: true, role: 'CLIENTE' })
    }
    if (path === '/api/v1/audits') return jsonResponse(200, { content: [] })
    return jsonResponse(404, {})
  }))

  window.history.pushState({}, '', '/admin')
  render(<App />)

  expect(await screen.findByRole('heading', { name: 'Minhas auditorias' })).toBeInTheDocument()
  expect(screen.queryByRole('heading', { name: 'Área administrativa' })).not.toBeInTheDocument()
})

it('blocks an anonymous visitor who types /admin manually', async () => {
  vi.stubGlobal('fetch', vi.fn(async (input: RequestInfo | URL) => {
    const path = new URL(input.toString(), 'http://localhost').pathname
    if (path === '/api/v1/auth/me') return jsonResponse(401, {})
    if (path === '/api/health') return jsonResponse(200, { status: 'ok' })
    return jsonResponse(404, {})
  }))

  window.history.pushState({}, '', '/admin')
  render(<App />)

  expect(await screen.findByLabelText('E-mail')).toBeInTheDocument()
  expect(screen.queryByRole('heading', { name: 'Área administrativa' })).not.toBeInTheDocument()
})

it('routes an ADMIN login to the protected admin panel', async () => {
  let authenticated = false
  vi.stubGlobal('fetch', vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
    const path = new URL(input.toString(), 'http://localhost').pathname
    if (path === '/api/health') return jsonResponse(200, { status: 'ok' })
    if (path === '/api/v1/auth/me') return authenticated
      ? jsonResponse(200, { id: 'admin-1', email: 'admin@example.com', emailVerified: true, role: 'ADMIN' })
      : jsonResponse(401, {})
    if (path === '/api/v1/auth/login' && init?.method === 'POST') {
      authenticated = true
      return jsonResponse(200, { id: 'admin-1', email: 'admin@example.com', emailVerified: true, role: 'ADMIN' })
    }
    if (path === '/api/v1/admin/overview') {
      return jsonResponse(200, { email: 'admin@example.com', role: 'ADMIN', serviceStatus: 'ok' })
    }
    return jsonResponse(404, {})
  }))

  const user = userEvent.setup()
  window.history.pushState({}, '', '/login')
  render(<App />)
  await user.type(await screen.findByLabelText('E-mail'), 'admin@example.com')
  await user.type(screen.getByLabelText('Senha'), 'AdminSecret123!')
  await user.click(screen.getByRole('button', { name: 'Entrar' }))

  expect(await screen.findByRole('heading', { name: 'Área administrativa' })).toBeInTheDocument()
  expect(await screen.findByText('admin@example.com')).toBeInTheDocument()
})
