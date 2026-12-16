import { Link } from 'react-router-dom'
import './LandingPage.css'

const marqueeItems = [
  'Valores divergentes',
  'Informações duplicadas',
  'Campos vazios',
  'Datas inconsistentes',
  'Totais que não batem',
  'Nomes escritos diferente',
]

export default function LandingPage() {
  return (
    <div className="landing">
      <header>
        <nav className="landing-nav" aria-label="Navegação principal">
          <Link className="landing-logo" to="/" aria-label="PenteFino — início">
            PenteFino
          </Link>
          <div className="landing-nav-actions">
            <Link className="btn btn-ghost" to="/login">
            Entrar
            </Link>
            <Link className="btn btn-primary" to="/cadastro">
            Criar conta
            </Link>
          </div>
        </nav>
      </header>

      <main id="conteudo" className="landing-hero">
        <p className="landing-eyebrow">
          <span className="landing-eyebrow-dot" aria-hidden="true" />
          Revisão automática de PDF
        </p>
        <h1>
          Confira seu documento antes que{' '}
          <em className="landing-accent">outra pessoa</em> encontre o erro.
        </h1>
        <p className="landing-subheadline">
          Envie seu PDF e encontre inconsistências, valores divergentes, informações
          duplicadas e outros problemas antes de compartilhar o documento.
        </p>
        <div className="landing-cta">
          <Link className="btn btn-primary btn-lg" to="/cadastro">
            Analisar meu documento
          </Link>{' '}
          <Link className="btn btn-ghost" to="/exemplo">
            Ver exemplo de análise
          </Link>
        </div>
        <div className="landing-marquee" aria-hidden="true">
          <div className="landing-marquee-track">
            {[0, 1].map((copy) => (
              <span className="landing-marquee-copy" key={copy}>
                {marqueeItems.map((item) => (
                  <span className="landing-marquee-item" key={item}>
                    {item}
                    <span className="landing-marquee-star">✦</span>
                  </span>
                ))}
              </span>
            ))}
          </div>
        </div>
      </main>

      <footer className="landing-footer">
        <span>PenteFino · projeto de demonstração</span>
        <nav aria-label="Links jurídicos">
          <Link to="/termos">Termos de Uso</Link>
          <Link to="/privacidade">Política de Privacidade</Link>
        </nav>
      </footer>
    </div>
  )
}
