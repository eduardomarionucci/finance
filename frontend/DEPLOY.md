# Deploy na Vercel

- Diretório raiz do projeto: `frontend`.
- Framework: Vite; Node.js: 22.x.
- Instalação: `npm ci`; build: `npm run build`; saída: `dist`.
- Configure `VITE_API_URL` com a URL HTTPS pública do backend, sem barra no final.
- No backend, permita a origem exata do frontend na configuração de CORS.

O arquivo `vercel.json` permite abrir diretamente as rotas da aplicação.
Variáveis `VITE_*` são públicas e incorporadas durante o build. Após alterar
`VITE_API_URL`, faça um novo deploy. Nunca coloque senhas ou tokens nessa variável.

O backend Spring Boot usa PostgreSQL no Render, com o perfil `render` e a configuração `render.yaml` da raiz. MySQL permanece como opção local. Não use `localhost` no frontend publicado.

Configure `MAIL_FROM` e `BREVO_API_KEY` no painel do Render para ativar o envio de recuperação de senha. Não publique o perfil `dev`.
