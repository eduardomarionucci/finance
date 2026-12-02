import { useEffect, useState } from "react";
import type { FormEvent } from "react";
import { Link } from "react-router-dom";
import FinanceLayout from "@/layout/FinanceLayout";
import { getCurrentUser, updateProfile, changePassword, hasSession } from "@/lib/api";
import { Input } from "@/components/ui/input";
import { Button } from "@/components/ui/button";

export default function ProfilePage() {
  const [name, setName] = useState("");
  const [email, setEmail] = useState("");
  const [loading, setLoading] = useState(hasSession);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [busy, setBusy] = useState(false);
  const [currentPassword, setCurrentPassword] = useState("");
  const [password, setPassword] = useState("");
  const [confirmation, setConfirmation] = useState("");
  useEffect(() => {
    let active = true;
    if (!hasSession()) return;
    getCurrentUser().then(user => { if (active) { setName(user.name); setEmail(user.email); } })
      .catch(e => { if (active) setError(e instanceof Error ? e.message : "Erro ao carregar perfil."); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, []);
  async function save(event: FormEvent, passwordChange: boolean) {
    event.preventDefault();
    if (busy) return;
    setError(""); setNotice("");
    if (passwordChange && password !== confirmation) { setError("As senhas não coincidem."); return; }
    if (!passwordChange && name.trim().length < 2) { setError("Informe um nome com pelo menos 2 caracteres."); return; }
    setBusy(true);
    try {
      if (passwordChange) {
        await changePassword(currentPassword, password);
        setCurrentPassword(""); setPassword(""); setConfirmation(""); setNotice("Senha alterada com sucesso.");
      } else {
        const user = await updateProfile(name.trim()); setName(user.name);
        window.dispatchEvent(new Event("finance:profile-updated")); setNotice("Perfil atualizado.");
      }
    } catch (e) { setError(e instanceof Error ? e.message : "Não foi possível salvar."); }
    finally { setBusy(false); }
  }
  return <FinanceLayout><main className="mx-auto max-w-3xl space-y-6 p-6"><h1 className="text-3xl font-semibold">Minha conta</h1>
    {!hasSession() ? <Link to="/login" className="text-blue-600 underline">Entre para acessar seu perfil</Link> : loading ? <p role="status">Carregando…</p> : <>
      {error && <p role="alert" className="rounded-lg bg-red-50 p-3 text-red-700">{error}</p>}
      {notice && <p role="status" className="rounded-lg bg-emerald-50 p-3 text-emerald-700">{notice}</p>}
      <form onSubmit={event => save(event, false)} className="space-y-4 rounded-2xl border bg-white p-6"><h2 className="font-semibold">Dados pessoais</h2><fieldset disabled={busy || !email} className="space-y-4">
        <label className="flex flex-col gap-2 text-sm">Nome<Input required minLength={2} maxLength={100} autoComplete="name" value={name} onChange={e => setName(e.target.value)} /></label>
        <label className="flex flex-col gap-2 text-sm">E-mail<Input readOnly type="email" value={email} /></label><Button type="submit">Salvar perfil</Button>
      </fieldset></form>
      <form onSubmit={event => save(event, true)} className="space-y-4 rounded-2xl border bg-white p-6"><h2 className="font-semibold">Alterar senha</h2><fieldset disabled={busy || !email} className="space-y-4">
        <label className="flex flex-col gap-2 text-sm">Senha atual<Input required type="password" autoComplete="current-password" value={currentPassword} onChange={e => setCurrentPassword(e.target.value)} /></label>
        <label className="flex flex-col gap-2 text-sm">Nova senha<Input required minLength={8} maxLength={100} type="password" autoComplete="new-password" value={password} onChange={e => setPassword(e.target.value)} /></label>
        <label className="flex flex-col gap-2 text-sm">Confirmar senha<Input required minLength={8} maxLength={100} type="password" autoComplete="new-password" value={confirmation} onChange={e => setConfirmation(e.target.value)} /></label><Button type="submit">Alterar senha</Button>
      </fieldset></form>
    </>}
  </main></FinanceLayout>;
}
