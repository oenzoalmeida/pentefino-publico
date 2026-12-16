import { SERVER_WAKING_MESSAGE } from '../api/client'

interface ApiUnavailableProps {
  /** Refaz a chamada que falhou (ex.: recarregar a lista, consultar /me de novo). */
  onRetry: () => void
}

/**
 * Estado exibido quando a requisição não obtém resposta do servidor (falha de conexão,
 * backend do Render acordando) — não confundir com erros HTTP reais (401/403/500), que
 * continuam sendo exibidos com a mensagem verdadeira de cada página.
 */
export default function ApiUnavailable({ onRetry }: ApiUnavailableProps) {
  return (
    <div role="alert" className="form-error">
      <p>{SERVER_WAKING_MESSAGE}</p>
      <button className="btn btn-primary" type="button" onClick={onRetry}>
        Tentar de novo
      </button>
    </div>
  )
}
