# Deploy na Vercel

- Diretório raiz do projeto: `frontend`.
- Framework: Vite; Node.js: 22.x.
- Instalação: `npm ci`; build: `npm run build`; saída: `dist`.
- Configure `VITE_API_URL` com a URL HTTPS pública do backend, sem barra no final.
- No backend, permita a origem exata do frontend na configuração de CORS.

O arquivo `vercel.json` permite abrir diretamente as rotas da aplicação.
Variáveis `VITE_*` são públicas e incorporadas durante o build. Após alterar
`VITE_API_URL`, faça um novo deploy. Nunca coloque senhas ou tokens nessa variável.

O backend Spring Boot e o MySQL precisam de hospedagem própria. O endereço
`localhost:8081` é somente para desenvolvimento. Antes de publicar o backend,
configure banco e segredo JWT por variáveis de ambiente e não ative o perfil
`dev`, que pode exibir tokens de recuperação de senha com SMTP desativado.
Configure o Gmail e a URL pública do frontend conforme `backend/PASSWORD_RECOVERY.md`.
