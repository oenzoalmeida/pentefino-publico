export const SESSION_EXPIRED_EVENT = 'pentefino:session-expired'
const API_BASE_URL = (import.meta.env.VITE_API_URL ?? '').replace(/\/$/, '')
let csrfToken: string | undefined

export class ApiError extends Error {
  status: number
  code?: string
  constructor(status: number, message: string, code?: string) {
    super(message)
    this.status = status
    this.code = code
  }
}

// Lançada apenas quando a requisição NÃO obtém resposta HTTP: falha de rede/DNS, servidor
// fora do ar ou acordando (Render free), timeout/conexão interrompida. Erros HTTP reais
// (401/403/404/500...) têm response e seguem pelo caminho do ApiError — nunca são mascarados
// como indisponibilidade. Frontends hospedados no Cloudflare Pages usam isso para mostrar o
// estado "servidor acordando" em vez de uma tela em branco ou travada.
export class NetworkUnavailableError extends Error {
  constructor() {
    super('Não foi possível conectar ao servidor.')
    this.name = 'NetworkUnavailableError'
  }
}

export function isNetworkUnavailableError(err: unknown): err is NetworkUnavailableError {
  return err instanceof NetworkUnavailableError
}

export const SERVER_WAKING_MESSAGE = 'O servidor está acordando, tente novamente em instantes.'

function readCookie(name: string): string | undefined {
  const match = document.cookie.match(new RegExp('(?:^|; )' + name + '=([^;]*)'))
  return match ? decodeURIComponent(match[1]) : undefined
}

async function ensureCsrfCookie(): Promise<string | undefined> {
  let token = csrfToken ?? readCookie('XSRF-TOKEN')
  if (!token) {
    const response = await fetch(apiUrl('/api/health'), { credentials: 'include' })
    token = response.headers.get('X-XSRF-TOKEN') ?? readCookie('XSRF-TOKEN')
    csrfToken = token
  }
  return token
}

function apiUrl(path: string): string {
  return `${API_BASE_URL}${path}`
}

async function request<T>(path: string, options: RequestInit = {}): Promise<T> {
  const method = (options.method ?? 'GET').toUpperCase()
  const headers: Record<string, string> = { ...(options.headers as Record<string, string> | undefined) }

  if (method !== 'GET' && method !== 'HEAD') {
    let token: string | undefined
    try {
      token = await ensureCsrfCookie()
    } catch {
      // A busca do cookie CSRF também fala com o servidor: sem resposta = indisponível.
      throw new NetworkUnavailableError()
    }
    if (token) headers['X-XSRF-TOKEN'] = token
  }

  let response: Response
  try {
    response = await fetch(apiUrl(path), { ...options, headers, credentials: 'include' })
  } catch {
    // fetch só rejeita sem resposta HTTP (rede, DNS, servidor dormindo/acordando, abort).
    // Respostas com status (401/403/500...) caem no fluxo normal abaixo e preservam o erro real.
    throw new NetworkUnavailableError()
  }

  if (response.status === 204) return undefined as T

  const contentType = response.headers.get('content-type') ?? ''
  const body = contentType.includes('json') ? await response.json() : undefined

  if (!response.ok) {
    // Centraliza o tratamento de sessão expirada/inválida: qualquer chamada autenticada que
    // volte 401 avisa a aplicação toda (via evento), em vez de cada página precisar checar isso
    // sozinha. AuthProvider escuta este evento e limpa o usuário, o que faz RequireAuth
    // redirecionar para /login automaticamente.
    if (response.status === 401) {
      window.dispatchEvent(new CustomEvent(SESSION_EXPIRED_EVENT))
    }
    const message = body?.detail ?? body?.title ?? 'Ocorreu um erro inesperado.'
    throw new ApiError(response.status, message, body?.code)
  }
  return body as T
}

export const api = {
  get: <T,>(path: string) => request<T>(path),
  post: <T,>(path: string, body?: unknown) =>
    request<T>(path, {
      method: 'POST',
      headers: body !== undefined ? { 'Content-Type': 'application/json' } : undefined,
      body: body !== undefined ? JSON.stringify(body) : undefined,
    }),
  postForm: <T,>(path: string, form: FormData) => request<T>(path, { method: 'POST', body: form }),
  patch: <T,>(path: string, body?: unknown) =>
    request<T>(path, {
      method: 'PATCH',
      headers: body !== undefined ? { 'Content-Type': 'application/json' } : undefined,
      body: body !== undefined ? JSON.stringify(body) : undefined,
    }),
  delete: <T,>(path: string) => request<T>(path, { method: 'DELETE' }),
}
