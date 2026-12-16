# PenteFino
Cópia de revisão para apresentação. Sem histórico Git, documentos de usuários ou acesso à instalação original.

O PenteFino recebe PDFs com texto selecionável e organiza os resultados da análise por página, categoria e severidade. A interface usa React e TypeScript. O servidor usa Java 21, Spring Boot e PostgreSQL; uma fila no banco executa análises em segundo plano.

## Rodar localmente
- Instale Java 21, Node.js 22 e Docker.
- Copie `.env.example` para `.env` e preencha apenas configurações de desenvolvimento.
- Execute `./mvnw -Plocal clean spring-boot:run` e acesse `http://localhost:8080`.
- Use somente documentos sintéticos. O envio para análise real exige uma chave própria do Gemini e transmite o texto do documento ao provedor. Os testes usam substitutos locais e não exigem essa chave.

## Testes
Backend: `./mvnw verify`. A suíte do adaptador S3 usa um serviço descartável quando configurado.  
Frontend: na pasta `frontend`, rode `npm ci`, `npm test` e `npm run build`.
