import { cleanup, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it, vi } from 'vitest'
import App from './App'

/**
 * Cenário §5 (UX) ponta a ponta pela UI: frontend no Cloudflare Pages com o backend Render
 * free dormindo. Enquanto não há resposta HTTP, rotas protegidas mostram o estado amigável
 * "servidor acordando" com botão de retry — sem tela em branco e sem redirecionar para o
 * login como se a sessão tivesse expirado. Quando o backend responde de verdade (401),
 * o erro real NÃO é mascarado.
 */

function jsonResponse(status: number, body: unknown): Response {
  return {
    ok: status >= 200 && status < 300,
    status,
    headers: { get: (name: string) => (name.toLowerCase() === 'content-type' ? 'application/json' : null) },
    json: async () => body,
  } as Response
}

afterEach(() => {
  cleanup()
  window.history.pushState({}, '', '/')
  vi.unstubAllGlobals()
})

describe('backend acordando (sem resposta HTTP)', () => {
  it('mostra estado amigável com retry em rota protegida e, depois, não mascara o 401 real', async () => {
    const user = userEvent.setup()
    let meAttempts = 0
    vi.stubGlobal('fetch', vi.fn(async (input: RequestInfo | URL) => {
      const path = new URL(typeof input === 'string' ? input : input.toString(), 'http://localhost').pathname
      if (path === '/api/v1/auth/me') {
        meAttempts += 1
        if (meAttempts === 1) throw new TypeError('Failed to fetch') // backend dormindo
        return jsonResponse(401, { detail: 'Não autenticado' }) // acordou, sessão expirada
      }
      throw new TypeError('Failed to fetch')
    }))

    window.history.pushState({}, '', '/dashboard')
    render(<App />)

    // 1ª tentativa sem resposta: mensagem amigável + botão, em vez de tela em branco ou /login.
    expect(await screen.findByText(/O servidor está acordando/i)).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Tentar de novo' })).toBeInTheDocument()
    expect(screen.queryByRole('heading', { name: 'Entrar' })).not.toBeInTheDocument()

    // Retry refaz a chamada; o 401 verdadeiro segue o fluxo normal de sessão expirada.
    await user.click(screen.getByRole('button', { name: 'Tentar de novo' }))
    expect(await screen.findByRole('heading', { name: 'Entrar' })).toBeInTheDocument()
    expect(meAttempts).toBe(2)
  })
})
