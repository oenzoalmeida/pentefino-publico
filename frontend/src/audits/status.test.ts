import { describe, expect, it } from 'vitest'
import { severityLabel } from './status'

describe('finding severity in plain Portuguese', () => {
  it.each([
    ['INFO', 'Informativo'],
    ['LOW', 'Baixa'],
    ['MEDIUM', 'Média'],
    ['HIGH', 'Alta'],
    ['CRITICAL', 'Crítica'],
  ])('displays %s as %s', (value, expected) => {
    expect(severityLabel(value)).toBe(expected)
  })

  it('does not expose unknown technical values to readers', () => {
    expect(severityLabel('UNRECOGNIZED')).toBe('Não classificada')
  })
})
