import { Link } from 'react-router-dom'

export default function Termos() {
  return (
    <main className="legal-page">
      <h1>Termos de Uso</h1>
      <p className="legal-meta">Última atualização: 12 de setembro de 2026 · versão 1.0</p>

      <h2>1. Finalidade e aceitação</h2>
      <p>
        O PenteFino é uma aplicação de demonstração para conferência de documentos em PDF: você envia
        um documento e a plataforma retorna achados de possíveis inconsistências. Ao criar conta ou
        utilizar o serviço, você concorda com estes Termos de Uso.
      </p>

      <h2>2. Uso de inteligência artificial</h2>
      <p>
        A análise é realizada por um modelo de inteligência artificial (Google Gemini). Os achados
        são <strong>indicativos e sujeitos a erro</strong> — podem conter falsos positivos e deixar
        de apontar problemas reais. Os resultados <strong>não constituem parecer jurídico,
        contábil ou técnico</strong> e não substituem revisão por profissional qualificado. A
        decisão sobre o documento é sua.
      </p>

      <h2>3. Conta de acesso</h2>
      <p>
        O cadastro solicita e-mail e senha. Você é responsável pela guarda das suas credenciais e
        por toda atividade realizada em sua conta. O envio de documentos exige e-mail confirmado.
      </p>

      <h2>4. Documentos enviados pelo usuário</h2>
      <p>
        Você mantém a titularidade dos documentos enviados e concede apenas a permissão necessária
        para armazenamento, análise e exibição dos achados a você mesmo. É proibido enviar
        documentos sem autorização para tanto ou cujo conteúdo seja ilícito.
      </p>

      <h2>5. Uso permitido e proibições</h2>
      <p>
        É proibido utilizar o serviço para práticas ilícitas, tentar acessar contas ou documentos de
        terceiros, contornar limites de uso ou sobrecarregar a infraestrutura.
      </p>

      <h2>6. Propriedade intelectual</h2>
      <p>
        O código, o nome e a identidade visual do PenteFino pertencem ao seu autor e são protegidos
        pela legislação aplicável. Bibliotecas de terceiros pertencem aos seus respectivos
        titulares, conforme suas licenças.
      </p>

      <h2>7. Disponibilidade</h2>
      <p>
        O serviço é hospedado em infraestrutura de camada gratuita e pode ficar temporariamente
        indisponível. Não há compromisso de disponibilidade contínua (SLA).
      </p>

      <h2>8. Encerramento e exclusão</h2>
      <p>
        Você pode encerrar o uso a qualquer momento. A exclusão definitiva da conta — incluindo
        auditorias, achados e os arquivos originais enviados — está disponível na própria
        aplicação, no painel de auditorias ("Excluir conta"). Documentos também podem ser excluídos
        individualmente a qualquer momento.
      </p>

      <h2>9. Limitação de responsabilidade</h2>
      <p>
        O serviço é fornecido "no estado em que se encontra". O autor não responde por decisões
        tomadas com base nos achados, por perdas de dados ou por danos indiretos.
      </p>

      <h2>10. Cobrança</h2>
      <p>O PenteFino é gratuito e não realiza qualquer cobrança.</p>

      <h2>11. Alterações dos termos e legislação</h2>
      <p>
        Estes Termos podem ser atualizados; a data no topo indica a versão vigente. Aplicam-se as
        leis brasileiras. Dúvidas: <strong>contato@exemplo.invalid</strong>.
      </p>

      <p className="legal-back">
        <Link to="/">Voltar ao início</Link> · <Link to="/privacidade">Política de Privacidade</Link>
      </p>
    </main>
  )
}
