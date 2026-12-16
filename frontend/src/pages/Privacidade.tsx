import { Link } from 'react-router-dom'

export default function Privacidade() {
  return (
    <main className="legal-page">
      <h1>Política de Privacidade</h1>
      <p className="legal-meta">Última atualização: 2 de novembro de 2026 · versão 1.1</p>

      <p>
        Esta política descreve como o PenteFino trata seus dados pessoais, em conformidade com a
        Lei Geral de Proteção de Dados — LGPD (Lei nº 13.709/2018).
      </p>

      <h2>1. Dados tratados</h2>
      <ul>
        <li><strong>Cadastro (fornecidos por você):</strong> e-mail e senha (armazenada apenas como hash bcrypt).</li>
        <li><strong>Documentos (fornecidos por você):</strong> arquivos PDF enviados para análise, com nome original, tamanho, número de páginas e hash SHA-256.</li>
        <li><strong>Gerados pelo uso:</strong> auditorias, achados da análise, registros de processamento e logs de auditoria de segurança.</li>
      </ul>
      <p>Não coletamos dados de pagamento nem dados de navegação para publicidade.</p>

      <h2>2. Uso de inteligência artificial</h2>
      <p>
        Para gerar os achados, o <strong>texto extraído do seu PDF é enviado ao serviço Google
        Gemini</strong> (Google). Isso significa que o conteúdo do documento é processado
        externamente pela API do Google, sujeita aos termos dessa empresa. Os achados são
        indicativos gerados por IA e podem conter erros ou falsos positivos.
      </p>

      <h2>3. Finalidades e base legal</h2>
      <p>
        Os dados são usados exclusivamente para autenticação, execução das análises solicitadas e
        segurança do serviço. A base legal é a execução de contrato (art. 7º, V, da LGPD — criação
        e manutenção da conta). E-mail e senha são obrigatórios; o envio de documentos é opcional e
        depende da sua escolha.
      </p>

      <h2>4. Armazenamento, retenção e exclusão</h2>
      <p>
        Os arquivos ficam armazenados de forma privada e o <strong>arquivo original é apagado
        automaticamente 30 dias após o envio</strong> (metadados e achados permanecem até você
        excluí-los). Você pode excluir cada auditoria — o que remove o documento, os achados e o
        arquivo original — ou <strong>excluir a conta inteira</strong> ("Excluir conta" no painel
        de auditorias), o que apaga de forma definitiva todas as auditorias, arquivos, tokens e o
        cadastro.
      </p>
      <p>
        O serviço mantém backups rotativos locais por cerca de uma semana no servidor. Cópias externas
        de segurança ainda não possuem prazo de expiração definido; a eliminação garantida nessas cópias
        é uma decisão pendente do responsável pelo serviço.
      </p>

      <h2>5. Compartilhamento e transferência internacional</h2>
      <p>
        Seus dados não são vendidos nem compartilhados comercialmente. O serviço utiliza os
        seguintes provedores, podendo haver <strong>transferência internacional de dados</strong>{' '}
        (art. 33 da LGPD):
      </p>
      <ul>
        <li><strong>Amazon Web Services (AWS)</strong> — hospedagem do aplicativo, banco de dados PostgreSQL e armazenamento dos arquivos enviados (Estados Unidos);</li>
        <li><strong>Google (Gemini)</strong> — processamento do texto dos documentos para a análise;</li>
        <li><strong>Brevo</strong> — envio de e-mails transacionais (confirmação de cadastro e redefinição de senha);</li>
        <li><strong>Cloudflare R2 (opcional)</strong> — alternativa de armazenamento de arquivos, apenas quando configurado.</li>
      </ul>

      <h2>6. Segurança</h2>
      <p>
        Senhas com hash bcrypt, sessões em cookie HttpOnly com SameSite, proteção CSRF, limite de
        tentativas de login, validação de tipo e tamanho dos PDFs (magic bytes, até 20 MB, 1–200
        páginas) e controle de acesso por usuário em todas as consultas — cada usuário só acessa
        as próprias auditorias e arquivos.
      </p>

      <h2>7. Seus direitos</h2>
      <p>
        Conforme a LGPD, você pode solicitar acesso, correção e exclusão dos seus dados. Exclusão
        de documentos e da conta está disponível na própria interface; demais solicitações:{' '}
        <strong>contato@exemplo.invalid</strong>.
      </p>

      <h2>8. Cookies</h2>
      <p>
        Utilizamos apenas o cookie de sessão e o token CSRF, estritamente necessários ao
        funcionamento. Não usamos cookies de analytics, publicidade ou rastreamento.
      </p>

      <h2>9. Alterações desta política</h2>
      <p>Esta política pode ser atualizada; a data no topo indica a versão vigente.</p>

      <p className="legal-back">
        <Link to="/">Voltar ao início</Link> · <Link to="/termos">Termos de Uso</Link>
      </p>
    </main>
  )
}
