import { Link } from 'react-router-dom'

export default function NotFound() {
  return (
    <main className="placeholder-page">
      <h1>Página não encontrada</h1>
      <p>O endereço informado não existe ou foi movido.</p>
      <Link className="btn btn-primary" to="/">
        Voltar ao início
      </Link>
    </main>
  )
}
