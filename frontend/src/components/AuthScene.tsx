// Cena decorativa das telas de acesso: prisma de luz sobre o fundo escuro.
// Só apresentação (aria-hidden); não carrega texto nem lógica.
export default function AuthScene() {
  return (
    <div className="auth-scene" aria-hidden="true">
      <svg viewBox="0 0 390 300" xmlns="http://www.w3.org/2000/svg">
        <defs>
          <linearGradient id="auth-beam" x1="0" y1="0" x2="1" y2="0">
            <stop offset="0" stopColor="#B18CFF" stopOpacity="0" />
            <stop offset="1" stopColor="#B18CFF" stopOpacity="0.55" />
          </linearGradient>
          <linearGradient id="auth-spectrum" x1="0" y1="0" x2="1" y2="0">
            <stop offset="0" stopColor="#B18CFF" stopOpacity="0.5" />
            <stop offset="0.5" stopColor="#7DD3FC" stopOpacity="0.35" />
            <stop offset="1" stopColor="#F0ABFC" stopOpacity="0" />
          </linearGradient>
        </defs>
        <polygon points="0,150 195,105 195,195" fill="url(#auth-beam)" />
        <polygon points="195,96 225,150 195,204 165,150" fill="#2C2140" stroke="#B18CFF" strokeWidth="2" />
        <polygon points="195,96 225,150 195,150 165,150" fill="#3A2B55" opacity="0.9" />
        <polygon points="225,150 390,120 390,180" fill="url(#auth-spectrum)" />
      </svg>
    </div>
  )
}
