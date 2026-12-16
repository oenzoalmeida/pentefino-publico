import { severityLabel } from '../audits/status'
import { Link } from 'react-router-dom'

/**
 * Exemplo público e fictício de uma análise: nenhum documento real, conta ou chamada de IA
 * é usado aqui. Serve para o visitante entender o formato do resultado antes de criar conta.
 */
const EXAMPLE_FINDINGS = [
  {
    severity: 'HIGH',
    title: 'Valor total diverge da soma dos itens',
    description:
      'A soma dos itens listados (R$ 1.840,00) difere do total apresentado no rodapé (R$ 1.940,00).',
    evidence: '"Total do contrato: R$ 1.940,00" versus itens de R$ 800,00 + R$ 1.040,00',
    recommendation: 'Conferir a planilha de origem e corrigir o total antes de assinar.',
  },
  {
    severity: 'MEDIUM',
    title: 'Datas de vigência inconsistentes',
    description:
      'A cláusula 2 indica início em 10/03/2026, mas o anexo menciona 01/03/2026 para o mesmo contrato.',
    evidence: '"início da vigência: 10/03/2026" e "vigência a partir de 01/03/2026"',
    recommendation: 'Alinhar a data de vigência entre cláusula e anexo.',
  },
  {
    severity: 'LOW',
    title: 'Campo de identificação em branco',
    description: 'O campo "CNPJ do contratante" aparece sem preenchimento na página 1.',
    evidence: '"CNPJ do contratante: ____________"',
    recommendation: 'Preencher a identificação antes de compartilhar o documento.',
  },
]

export default function Exemplo() {
  return (
    <main id="conteudo" className="page">
      <Link to="/">&larr; Voltar ao início</Link>
      <h1>Exemplo de análise</h1>
      <p className="text-muted">
        Este é um documento <strong>fictício</strong> (&quot;Contrato de Prestação de Serviços — Padaria
        Estrela Ltda.&quot;), criado apenas para demonstrar o resultado de uma auditoria. Nenhuma conta,
        envio de arquivo ou chamada de IA foi usada para gerar esta página.
      </p>

      <p>
        <span className="status status-completed">Concluída</span>{' '}
        <span className="text-muted">Documento analisado por completo (exemplo).</span>
      </p>

      <ul className="findings">
        {EXAMPLE_FINDINGS.map((finding) => (
          <li key={finding.title} className="finding">
            <div className="finding-header">
              <span className={`badge severity-${finding.severity.toLowerCase()}`}>{severityLabel(finding.severity)}</span>
              <strong>{finding.title}</strong>
            </div>
            <p>{finding.description}</p>
            <blockquote>{finding.evidence}</blockquote>
            <p className="text-muted">Recomendação: {finding.recommendation}</p>
          </li>
        ))}
      </ul>

      <p className="text-muted">
        Os achados de uma auditoria real são indicativos, gerados por IA, e podem conter erros ou falsos
        positivos: eles apontam onde olhar, mas a revisão final é sempre humana.
      </p>

      <div className="actions">
        <Link className="btn btn-primary" to="/cadastro">
          Analisar meu documento
        </Link>
      </div>
    </main>
  )
}
