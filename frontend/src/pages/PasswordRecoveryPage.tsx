import { useState } from "react";
import type { FormEvent } from "react";
import { Link, useLocation } from "react-router-dom";
import { ArrowLeft, KeyRound } from "lucide-react";
import { Input } from "@/components/ui/input";
import { Button } from "@/components/ui/button";
import { forgotPassword, resetPassword } from "@/lib/api";
import type { RecoveryResponse } from "@/lib/api";

export default function PasswordRecoveryPage({ reset = false }: { reset?: boolean }) {
  const location = useLocation();
  const initialToken = new URLSearchParams(location.hash.slice(1)).get("token")
    ?? (typeof location.state?.token === "string" ? location.state.token : "");
  const [email, setEmail] = useState("");
  const [token, setToken] = useState(initialToken);
  const [password, setPassword] = useState("");
  const [confirmation, setConfirmation] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [result, setResult] = useState<RecoveryResponse | null>(null);

  async function submit(event: FormEvent) {
    event.preventDefault();
    if (busy) return;
    setError("");
    if (reset && password !== confirmation) { setError("As senhas não coincidem."); return; }
    if (reset && !password.trim()) { setError("Informe uma senha válida."); return; }
    setBusy(true);
    try {
      const response = reset ? await resetPassword(token.trim(), password) : await forgotPassword(email.trim());
      setResult(response);
      setPassword(""); setConfirmation("");
      if (reset) setToken("");
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Não foi possível concluir. Tente novamente.");
    } finally { setBusy(false); }
  }

  return <main className="flex min-h-screen items-center justify-center bg-slate-50 px-4 py-12">
    <section className="w-full max-w-md rounded-2xl border border-slate-200 bg-white p-6 shadow-sm sm:p-8">
      <div className="mb-5 inline-flex rounded-xl bg-blue-50 p-3 text-blue-600"><KeyRound className="size-6" /></div>
      <h1 className="text-2xl font-semibold text-slate-900">{reset ? "Definir nova senha" : "Esqueceu a senha?"}</h1>
      <p className="mt-2 text-sm text-slate-500">{reset ? "Escolha sua nova senha para voltar a acessar sua conta." : "Informe o e-mail usado no cadastro. Enviaremos um link para redefinir sua senha."}</p>
      {result ? <div className="mt-6 space-y-4">
        <p role="status" className="rounded-lg bg-emerald-50 p-3 text-sm text-emerald-800">{result.message}</p>
        {result.debugToken && <div className="space-y-3 rounded-lg border border-amber-200 bg-amber-50 p-4 text-sm text-amber-900">
          <p className="font-semibold">Ambiente de desenvolvimento</p>
          <p>Nenhum e-mail foi enviado. Use este token para testar. Para contas cadastradas, ele vale por 1 hora; uma nova solicitação invalida o anterior.</p>
          <code className="block break-all select-all rounded bg-white p-2">{result.debugToken}</code>
          <Link to="/reset-password" state={{ token: result.debugToken }} className="inline-block font-semibold underline">Definir nova senha</Link>
        </div>}
        {!reset && <><Link to="/reset-password" className="block text-sm text-blue-600 underline">Já tenho um token</Link><Button variant="outline" onClick={() => { setResult(null); setError(""); }}>Fazer nova solicitação</Button></>}
      </div> : <form onSubmit={submit} className="mt-6 space-y-4">
        <fieldset disabled={busy} className="space-y-4">
          {reset ? <>
            {!initialToken && <label className="flex flex-col gap-2 text-sm font-medium">Token de recuperação<Input required autoComplete="off" maxLength={128} value={token} onChange={e => setToken(e.target.value)} /></label>}
            <label className="flex flex-col gap-2 text-sm font-medium">Nova senha<Input required type="password" autoComplete="new-password" minLength={8} maxLength={100} value={password} onChange={e => setPassword(e.target.value)} aria-describedby="password-hint" /></label>
            <p id="password-hint" className="text-xs text-slate-500">Use entre 8 e 100 caracteres.</p>
            <label className="flex flex-col gap-2 text-sm font-medium">Confirmar nova senha<Input required type="password" autoComplete="new-password" minLength={8} maxLength={100} value={confirmation} onChange={e => setConfirmation(e.target.value)} /></label>
          </> : <label className="flex flex-col gap-2 text-sm font-medium">E-mail<Input required type="email" autoComplete="email" maxLength={255} value={email} onChange={e => setEmail(e.target.value)} placeholder="voce@exemplo.com" /></label>}
        </fieldset>
        {error && <p role="alert" className="rounded-lg bg-red-50 p-3 text-sm text-red-700">{error}</p>}
        <Button type="submit" disabled={busy} className="h-10 w-full rounded-lg bg-blue-600 text-white hover:bg-blue-700">{busy ? "Aguarde…" : reset ? "Salvar nova senha" : "Solicitar recuperação"}</Button>
        {reset && <Link to="/forgot-password" className="block text-center text-sm text-blue-600 underline">Solicitar novo token</Link>}
      </form>}
      <Link to="/login" className="mt-6 inline-flex items-center gap-2 text-sm text-slate-600 hover:text-blue-600"><ArrowLeft className="size-4" />{reset && result ? "Entrar com a nova senha" : "Voltar para o login"}</Link>
    </section>
  </main>;
}
