import { Link } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'

export default function AuthenticatedHeader({ title }: { title: string }) {
  const { user, logout } = useAuth()

  return (
    <header className="page-header">
      <h1>{title}</h1>
      <nav className="authenticated-nav" aria-label="Área autenticada">
        {user?.role === 'ADMIN' && <Link to="/admin">Administração</Link>}
        <button className="btn btn-ghost" type="button" onClick={() => void logout()}>
          Sair
        </button>
      </nav>
    </header>
  )
}
