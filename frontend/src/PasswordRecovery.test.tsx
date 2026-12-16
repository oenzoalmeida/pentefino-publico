import { cleanup, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import App from './App'

beforeEach(() => {
  vi.stubGlobal('fetch', vi.fn(async () => ({
    ok: false,
    status: 401,
    headers: { get: (name: string) => name.toLowerCase() === 'content-type' ? 'application/json' : null },
    json: async () => ({ detail: 'Não autenticado' }),
  } as Response)))
})

afterEach(() => {
  cleanup()
  window.history.pushState({}, '', '/')
  vi.unstubAllGlobals()
})

it('renders the password recovery routes linked from login', async () => {
  window.history.pushState({}, '', '/login')
  render(<App />)
  expect(await screen.findByRole('link', { name: 'Esqueci minha senha' })).toHaveAttribute('href', '/esqueci-a-senha')

  cleanup()
  window.history.pushState({}, '', '/redefinir-senha?token=test-token')
  render(<App />)
  expect(await screen.findByRole('heading', { name: 'Crie uma nova senha' })).toBeInTheDocument()
})

it('shows an error when the password recovery request fails', async () => {
  const user = userEvent.setup()
  window.history.pushState({}, '', '/esqueci-a-senha')
  render(<App />)

  await user.type(await screen.findByLabelText('E-mail'), 'user@example.com')
  await user.click(screen.getByRole('button', { name: 'Enviar link' }))

  expect(await screen.findByRole('alert')).toHaveTextContent(
    'Não foi possível solicitar a redefinição agora. Tente novamente.',
  )
})
