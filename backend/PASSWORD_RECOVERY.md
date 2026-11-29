# Recuperação de senha (atividade)

- `POST /api/v1/auth/forgot-password`: `{ "email": "usuario@exemplo.com" }`.
- `POST /api/v1/auth/reset-password`: `{ "token": "...", "newPassword": "NovaSenha123" }`.
- Rotas públicas; token aleatório, hash SHA-256 no banco, validade de 1 hora e uso único.
- Nova solicitação invalida os tokens anteriores. A senha é armazenada com o encoder BCrypt já utilizado pela aplicação.
- Token inválido, expirado ou utilizado retorna HTTP 400. A nova senha deve ter entre 8 e 100 caracteres.

## Configurar Gmail

Edite `backend/config/mail.properties` (ignorado pelo Git). Preencha `spring.mail.username` com seu Gmail completo e `spring.mail.password` com uma senha de app do Google, sem espaços. Mantenha `app.mail.enabled=true` e ajuste `app.frontend-url` para o endereço do frontend. Nunca use a senha normal da conta.

Ative a verificação em duas etapas e gere uma senha de app em https://myaccount.google.com/apppasswords. Algumas contas administradas não permitem senhas de app. Configuração SMTP: smtp.gmail.com, porta 587, STARTTLS obrigatório.

Execute o backend a partir da pasta `backend`, pois o arquivo externo é carregado de `./config/mail.properties`. Reinicie após alterar as credenciais. Em hospedagem, use MAIL_ENABLED, MAIL_USERNAME, MAIL_PASSWORD e FRONTEND_URL como variáveis de ambiente.

O link enviado abre `/reset-password#token=...` e permite escolher a nova senha sem copiar códigos. Se o SMTP falhar, a transação é revertida, os tokens anteriores são preservados e o log registra o tipo do erro sem credenciais. A resposta permanece neutra para não revelar contas cadastradas.

## Teste local

Inicie o backend com Java 21 e o perfil explícito `dev`:

```powershell
java -jar target/backend-0.0.1-SNAPSHOT.jar --server.port=8081 --server.address=127.0.0.1 --spring.profiles.active=dev
```

No login, clique em **Esqueceu a senha?**, informe um e-mail cadastrado e abra o link recebido (confira também o spam). Depois entre com a nova senha.

Somente com envio desativado (`app.mail.enabled=false`), o perfil `dev` inclui `debugToken` na resposta. E-mails inexistentes recebem a mesma mensagem e um token aleatório que não está associado a nenhuma conta. Sem `dev`, o campo é omitido. Os perfis `prod` e `production` sempre impedem sua exposição, mesmo combinados com `dev`.

Com envio habilitado, o token nunca é exposto na resposta, inclusive no perfil `dev`. Sem credenciais configuradas, a entrega real não pode ser validada. Não publique o perfil `dev` em ambiente público.

Limitação atual: redefinir a senha não revoga JWTs já emitidos, que continuam sujeitos à validade configurada de 24 horas. Não é feito login automático após a redefinição.

Testes isolados (H2, sem alterar o MySQL):

```powershell
.\mvnw.cmd '-Dtest=PasswordResetApiTests,PasswordResetProfileTests,PasswordResetMailTests,FinanceApiTests' test
```
