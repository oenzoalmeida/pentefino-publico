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

const mustChangeUser = {
  id: '00000000-0000-0000-0000-000000000001',
  email: 'central.fixture@example.com',
  role: 'ADMIN',
  mustChangePassword: true,
}

beforeEach(() => {
  vi.stubGlobal(
    'fetch',
    vi.fn(async () => jsonResponse(200, mustChangeUser)),
  )
})

afterEach(() => {
  cleanup()
  window.history.pushState({}, '', '/')
  vi.unstubAllGlobals()
})

describe('forced password change', () => {
  it('redirects a must-change user away from /dashboard to /trocar-senha', async () => {
    window.history.pushState({}, '', '/dashboard')
    render(<App />)
    expect(await screen.findByRole('heading', { name: 'Crie sua senha definitiva' })).toBeInTheDocument()
  })

  it('redirects a must-change user away from /admin too', async () => {
    window.history.pushState({}, '', '/admin')
    render(<App />)
    expect(await screen.findByRole('heading', { name: 'Crie sua senha definitiva' })).toBeInTheDocument()
  })
})
