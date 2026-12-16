import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { api, ApiError, isNetworkUnavailableError, NetworkUnavailableError } from './client'

/**
 * Cobre o contrato de §5 (UX): falha de CONEXÃO (sem resposta HTTP — backend do Render
 * acordando) é sinalizada com NetworkUnavailableError; erros HTTP reais (401/500) continuam
 * sendo ApiError com o status verdadeiro, nunca mascarados como indisponibilidade.
 */

function jsonResponse(status: number, body: unknown): Response {
  return {
    ok: status >= 200 && status < 300,
    status,
    headers: { get: (name: string) => (name.toLowerCase() === 'content-type' ? 'application/json' : null) },
    json: async () => body,
  } as Response
}

beforeEach(() => {
  document.cookie = 'XSRF-TOKEN=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/'
})

afterEach(() => {
  vi.unstubAllGlobals()
})

describe('client: erro de rede vs erro HTTP real', () => {
  it('GET sem resposta do servidor (fetch rejeita) vira NetworkUnavailableError', async () => {
    vi.stubGlobal('fetch', vi.fn(async () => {
      throw new TypeError('Failed to fetch')
    }))

    const err = await api.get('/api/v1/audits').catch((e) => e)

    expect(isNetworkUnavailableError(err)).toBe(true)
    expect(err).toBeInstanceOf(NetworkUnavailableError)
    expect(err).not.toBeInstanceOf(ApiError)
  })

  it('POST com falha de conexão ao buscar o cookie CSRF também vira NetworkUnavailableError', async () => {
    // Primeiro fetch do POST é o /api/health do ensureCsrfCookie; ele é quem falha
    // quando o backend está dormindo/acordando.
    vi.stubGlobal('fetch', vi.fn(async () => {
      throw new TypeError('Failed to fetch')
    }))

    const err = await api.post('/api/v1/auth/login', { email: 'a@b.c', password: 'x' }).catch((e) => e)

    expect(isNetworkUnavailableError(err)).toBe(true)
  })

  it('HTTP 500 com resposta NÃO é mascarado: continua ApiError com o status real', async () => {
    vi.stubGlobal('fetch', vi.fn(async () => jsonResponse(500, { detail: 'Erro interno' })))

    const err = await api.get('/api/v1/audits').catch((e) => e)

    expect(isNetworkUnavailableError(err)).toBe(false)
    expect(err).toBeInstanceOf(ApiError)
    expect((err as ApiError).status).toBe(500)
    expect((err as ApiError).message).toBe('Erro interno')
  })
})
