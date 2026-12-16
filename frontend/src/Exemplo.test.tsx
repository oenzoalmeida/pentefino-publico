import { cleanup, render, screen } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import App from './App'

beforeEach(() => {
  vi.stubGlobal('fetch', vi.fn(async () => ({
    ok: false,
    status: 401,
    headers: { get: (name: string) => (name.toLowerCase() === 'content-type' ? 'application/json' : null) },
    json: async () => ({ detail: 'Não autenticado' }),
  } as Response)))
})

afterEach(() => { cleanup(); window.history.pushState({}, '', '/'); vi.unstubAllGlobals() })

describe('Página de exemplo', () => {
  it('mostra análise fictícia sem conta nem chamada de IA, com aviso de revisão humana', async () => {
    window.history.pushState({}, '', '/exemplo')
    render(<App />)

    expect(await screen.findByRole('heading', { name: 'Exemplo de análise' })).toBeInTheDocument()
    expect(screen.getByText(/fictício/)).toBeInTheDocument()
    expect(screen.getByText(/Nenhuma conta, envio de arquivo ou chamada de IA/)).toBeInTheDocument()
    expect(screen.getByText(/revisão final é sempre humana/)).toBeInTheDocument()
    expect(screen.getByText('Valor total diverge da soma dos itens')).toBeInTheDocument()
  })

  it('landing pública aponta para o exemplo', async () => {
    render(<App />)
    expect(await screen.findByRole('link', { name: 'Ver exemplo de análise' })).toHaveAttribute('href', '/exemplo')
  })
})
