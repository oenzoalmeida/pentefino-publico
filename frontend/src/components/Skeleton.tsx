import type { CSSProperties } from 'react'

/** Bloco de esqueleto: placeholder no formato do conteúdo que está chegando. */
export function Skeleton({ style, className = '' }: { style?: CSSProperties; className?: string }) {
  return <span aria-hidden="true" className={`skeleton ${className}`} style={style} />
}

/** Linhas de texto (conteúdo simples de página). */
export function LinesSkeleton({ lines = 3, label = 'Carregando...' }: { lines?: number; label?: string }) {
  return (
    <div role="status">
      <span className="sr-only">{label}</span>
      {Array.from({ length: lines }, (_, i) => (
        <Skeleton key={i} style={{ width: i === lines - 1 ? '60%' : '100%', height: 14, marginBottom: 12 }} />
      ))}
    </div>
  )
}

/** Esqueleto de página inteira (gate de autenticação, detalhe de auditoria). */
export function PageSkeleton({ label = 'Carregando...' }: { label?: string }) {
  return (
    <div role="status">
      <span className="sr-only">{label}</span>
      <Skeleton style={{ width: 120, height: 14, marginBottom: 20 }} />
      <Skeleton style={{ width: 220, height: 28, marginBottom: 24 }} />
      <LinesSkeleton lines={3} />
      <Skeleton style={{ width: '100%', height: 160, marginTop: 12 }} />
    </div>
  )
}

/** Esqueleto de tabela (lista de auditorias, usuários admin). */
export function TableSkeleton({ rows = 6, label = 'Carregando...' }: { rows?: number; label?: string }) {
  return (
    <div role="status" className="table-wrapper">
      <span className="sr-only">{label}</span>
      <table className="table" aria-hidden="true">
        <thead>
          <tr>
            {[0, 1, 2, 3].map((i) => (
              <th key={i}><Skeleton style={{ width: 90, height: 12 }} /></th>
            ))}
          </tr>
        </thead>
        <tbody>
          {Array.from({ length: rows }, (_, i) => (
            <tr key={i}>
              {[0, 1, 2, 3].map((j) => (
                <td key={j}><Skeleton style={{ width: j === 0 ? '70%' : '50%', height: 13 }} /></td>
              ))}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}
