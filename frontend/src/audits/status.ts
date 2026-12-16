export const STATUS_LABELS: Record<string, string> = {
  CREATED: 'Criada',
  QUEUED: 'Na fila',
  PROCESSING: 'Processando',
  COMPLETED: 'Concluída',
  FAILED: 'Falhou',
  CANCELLED: 'Cancelada',
}

export function statusLabel(status: string): string {
  return STATUS_LABELS[status] ?? status
}

export interface AuditSummary {
  id: string
  status: string
  failureCode: string | null
  failureMessage: string | null
  findingCount: number
  inputCharsTotal: number | null
  inputCharsAnalyzed: number | null
  createdAt: string
  startedAt: string | null
  completedAt: string | null
}

export interface Finding {
  id: string
  category: string
  severity: string
  title: string
  description: string
  pageStart: number | null
  pageEnd: number | null
  evidence: string | null
  recommendation: string
  confidence: number
}

/** User-facing labels. Preserve API identifiers for CSS and filtering. */
export const SEVERITY_LABELS: Record<string, string> = {
  INFO: 'Informativo',
  LOW: 'Baixa',
  MEDIUM: 'Média',
  HIGH: 'Alta',
  CRITICAL: 'Crítica',
}

export function severityLabel(severity: string): string {
  return SEVERITY_LABELS[severity] ?? 'Não classificada'
}
