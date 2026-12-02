# Finance — gestão financeira compartilhada

Aplicação para registrar receitas e despesas, organizar carteiras, compartilhar acesso e acompanhar resultados. React/TypeScript + Vite no frontend; Java 21, Spring Boot 3, Spring Security/JWT e JPA no backend. O banco local é MySQL.

## Executar localmente

Pré-requisitos: Java 21+, Node.js 22.12+ e MySQL 8+. O Maven Wrapper está incluído.

1. Crie o banco (não apaga bancos existentes):

   ```sql
   CREATE DATABASE IF NOT EXISTS backend CHARACTER SET utf8mb4;
   ```

2. Copie `backend/config/local.properties.example` para `backend/config/local.properties`. Ajuste o acesso ao banco e configure `jwt.secret` com uma chave aleatória de pelo menos 32 bytes. Esse arquivo é ignorado pelo Git. Em PowerShell, uma chave pode ser gerada com:

   ```powershell
   $bytes = New-Object byte[] 32
   [System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
   [Convert]::ToBase64String($bytes)
   ```

3. No diretório `backend`, execute:

   ```powershell
   .\mvnw.cmd clean package
   java -jar target/backend-0.0.1-SNAPSHOT.jar
   ```

   Execute a partir de `backend` para carregar `./config/local.properties` e `./config/mail.properties`. Configure `JAVA_HOME` apontando para o Java 21 caso o terminal use outra versão.

4. Em outro terminal:

   ```powershell
   cd frontend
   npm ci
   npm run dev -- --host 127.0.0.1 --port 5174 --strictPort
   ```

5. Abra http://localhost:5174. API: http://localhost:8081. Swagger: http://localhost:8081/swagger-ui.html. Saúde: http://localhost:8081/actuator/health.

## Configuração

As variáveis abaixo configuram a aplicação sem alterar código. Arquivos locais importados podem sobrescrever os valores; em hospedagem, configure somente as variáveis, sem enviar os arquivos locais.

| Variável | Uso / padrão |
| --- | --- |
| `DB_URL` | `jdbc:mysql://localhost:3306/backend` |
| `DB_USERNAME` | `root` |
| `DB_PASSWORD` | Senha do banco; vazia no desenvolvimento local |
| `JWT_SECRET` | Obrigatória se não definida em `config/local.properties`; mínimo 32 bytes |
| `JWT_EXPIRATION` | Validade em milissegundos; `86400000` (24 horas) |
| `PORT` | Porta da API; `8081` |
| `CORS_ORIGINS` | Origens separadas por vírgula; localhost 5173 e 5174 |
| `MAIL_ENABLED` | Habilita SMTP; padrão `false` |
| `MAIL_USERNAME` | Gmail completo do remetente |
| `MAIL_PASSWORD` | Senha de app do Google |
| `FRONTEND_URL` | Base dos links de recuperação; `http://localhost:5174` |
| `VITE_API_URL` | Base da API no frontend; `http://localhost:8081` |

Para o frontend, configure `VITE_API_URL` em `frontend/.env.local`. Variáveis Vite são públicas e incorporadas no build; nunca coloque credenciais nelas.

O segredo JWT antigo já foi versionado no histórico: use uma nova chave antes de publicar o backend. A troca invalida os tokens anteriores. Nenhuma credencial Gmail deve ser versionada.

## Funcionalidades e decisões

- Categorias individuais: cada pessoa gerencia somente as próprias. O nome de uma categoria de outra pessoa continua visível nas transações compartilhadas. Um editor pode preservar a categoria original ao editar; para substituí-la, escolhe uma categoria própria ou nenhuma.
- Descrição e categoria das transações são opcionais; tipo, valor positivo e data são obrigatórios. Transações realizadas não aceitam data futura; pendentes podem representar movimentações previstas.
- Carteiras: o dono edita/exclui a carteira e gerencia membros; editores gerenciam transações; visualizadores somente consultam. Adição por e-mail exige cadastro e libera acesso imediatamente, sem convite por e-mail. O dono não pode ser removido ou rebaixado.
- Dashboard inclui realizadas e pendentes por padrão, conforme decisão do projeto. O filtro de status permite separá-las. O saldo que inclui pendências é previsto. A tela de transações mantém cards de saldo realizado, explicitamente identificados.
- Resumos usam agregações e `BigDecimal` no backend. Filtros são aplicados antes da paginação. Ordenação possui desempate pelo ID.
- Perfil: nome editável, e-mail somente leitura e troca de senha mediante senha atual.
- Senhas usam BCrypt. JWT contém `sub` com o ID, `email`, `iat` e `exp`.
- Cadastro retorna dados do usuário e token para manter o login automático. Login retorna `accessToken`, `tokenType`, `expiresIn` e `user`; `token` é um alias de compatibilidade com o frontend inicial.
- `RECEITA/DESPESA` são os valores usados nas respostas. A API também aceita `INCOME/EXPENSE` nas entradas.
- Tokens de recuperação são armazenados apenas como hash, expiram em 1 hora e só podem ser usados uma vez. Nova solicitação invalida as anteriores. Veja [configuração do Gmail](backend/PASSWORD_RECOVERY.md).
- JWTs emitidos antes da troca de senha continuam válidos até expirar; não há refresh token nem revogação de sessões nesta versão.

## API principal

Base `/api/v1`. Use `Authorization: Bearer <accessToken>` nas rotas protegidas. No Swagger, use **Authorize** para informar o token.

| Rotas | Operações |
| --- | --- |
| `/auth/register`, `/auth/login`, `/auth/forgot-password`, `/auth/reset-password` | POST público |
| `/users/me` | GET e PUT |
| `/users/me/password` | PATCH |
| `/categories` e `/categories/{id}` | GET/POST e PUT/DELETE; filtro `type` |
| `/wallets` e `/wallets/{id}` | GET/POST e GET/PUT/DELETE |
| `/wallets/{id}/members` | GET/POST |
| `/wallets/{id}/members/{userId}` | PATCH/DELETE |
| `/wallets/{walletId}/transactions` | GET paginado e POST |
| `/wallets/{walletId}/transactions/{id}` | GET/PUT/DELETE |
| `/transactions/page` | GET paginado de todas as carteiras acessíveis |
| `/wallets/{walletId}/summary` e `/summary` | GET de resumo individual ou agregado |

Filtros de transações: `type`, `categoryId`, `startDate`, `endDate`, `completed`, `search`, `page`, `size`, `sort`. Na rota global, também `walletId`. Página inicia em 0; tamanho padrão 20, máximo 100. Ordenação: `date`, `amount`, `description` ou `id`, com `asc/desc`. Exemplo: `?page=0&size=20&sort=date,desc&type=EXPENSE`.

Resposta paginada: `content`, `number`, `size`, `totalElements`, `totalPages`, `income`, `expenses`. Os dois totais incluem somente realizadas, em todo o filtro. Resumos aceitam `startDate`, `endDate` e `completed`; omitir `completed` inclui ambos os status. Retornam `totalIncome`, `totalExpense`, `balance`, `transactionCount`, `byCategory`, `byMonth` e `recent`.

Rotas antigas `/transactions` continuam disponíveis por compatibilidade e para transferir uma transação entre carteiras autorizadas. A listagem antiga não é paginada; novas telas usam `/transactions/page`.

Erros seguem `{timestamp,status,error,message}`: 400 validação, 401 autenticação, 403 permissão, 404 recurso inexistente/inacessível, 409 duplicação e 422 regra de negócio.

Organização: controllers delegam aos services; repositories cuidam da persistência; models são entidades JPA; DTOs definem entradas e saídas; config configura segurança/CORS/Swagger; exceptions padroniza erros.

## Testes e build

```powershell
cd backend
.\mvnw.cmd test
cd ../frontend
npm run build
npx eslint src/pages/ProfilePage.tsx src/pages/DashboardPage.tsx src/pages/TransactionsPage.tsx src/pages/CatalogPage.tsx src/pages/WalletMembersPanel.tsx src/layout/FinanceLayout.tsx src/lib/api.ts
```

Testes do backend usam H2 isolado e SMTP simulado, sem alterar o banco real nem enviar e-mails. Cobrem CRUDs, isolamento, permissões, paginação, resumo, perfil e recuperação de senha.

## Publicação

Consulte [deploy do frontend](frontend/DEPLOY.md). O backend Java e o MySQL precisam de hospedagem própria. Configure HTTPS, CORS com a origem publicada, credenciais por variáveis de ambiente e uma nova chave JWT. Não publique o perfil `dev`. O frontend publicado anteriormente na Vercel não é atualizado automaticamente por estas alterações locais.
