import { cleanup, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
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

beforeEach(() => {
  // AuthProvider sempre consulta /api/v1/auth/me ao montar; nos testes de UI simulamos
  // um visitante não autenticado, sem depender de um backend real.
  vi.stubGlobal(
    'fetch',
    vi.fn(async () => jsonResponse(401, { detail: 'Não autenticado', code: 'UNAUTHORIZED' })),
  )
})

afterEach(() => {
  cleanup()
  window.history.pushState({}, '', '/')
  vi.unstubAllGlobals()
})

describe('App', () => {
  it('supports accessible keyboard navigation to the login route', async () => {
    const user = userEvent.setup()
    render(<App />)

    expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent(
      'Confira seu documento',
    )
    expect(screen.getByRole('navigation', { name: 'Navegação principal' })).toBeInTheDocument()

    const loginLink = screen.getByRole('link', { name: 'Entrar' })
    expect(loginLink).toHaveAttribute('href', '/login')
    expect(screen.getByRole('link', { name: 'Criar conta' })).toHaveAttribute(
      'href',
      '/cadastro',
    )

    await user.tab()
    expect(screen.getByRole('link', { name: 'Pular para o conteúdo' })).toHaveFocus()
    await user.tab()
    expect(screen.getByRole('link', { name: 'PenteFino — início' })).toHaveFocus()
    await user.tab()
    expect(loginLink).toHaveFocus()
    await user.keyboard('{Enter}')

    expect(await screen.findByRole('heading', { name: 'Entrar' })).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Voltar ao início' })).toHaveAttribute('href', '/')
  })

  it('renders a recoverable not-found page for an unknown route', async () => {
    window.history.pushState({}, '', '/rota-inexistente')
    render(<App />)

    expect(await screen.findByRole('heading', { name: 'Página não encontrada' })).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Voltar ao início' })).toHaveAttribute('href', '/')
  })

  it('redirects unauthenticated visitors away from protected routes', async () => {
    window.history.pushState({}, '', '/dashboard')
    render(<App />)

    expect(await screen.findByRole('heading', { name: 'Entrar' })).toBeInTheDocument()
  })

  it('offers a way to create an account', async () => {
    window.history.pushState({}, '', '/cadastro')
    render(<App />)

    expect(await screen.findByRole('heading', { name: 'Criar conta' })).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Voltar ao início' })).toHaveAttribute('href', '/')
  })
})
