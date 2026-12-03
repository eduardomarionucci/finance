import { useEffect, useState } from "react";
import { useLiveRefresh } from "@/lib/useLiveRefresh";
import type { FormEvent } from "react";
import { financeApi } from "@/lib/api";
import type { Wallet, WalletMember, MemberRole } from "@/lib/api";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { NativeSelect } from "@/components/ui/native-select";
import { Sheet, SheetContent, SheetHeader, SheetTitle, SheetDescription } from "@/components/ui/sheet";

export default function WalletMembersPanel({ wallet, onClose }: { wallet: Wallet; onClose: () => void }) {
  const [members, setMembers] = useState<WalletMember[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const [email, setEmail] = useState("");
  const [role, setRole] = useState<MemberRole>("VISUALIZADOR");
  const [removing, setRemoving] = useState<number | null>(null);
  const [retry, setRetry] = useState(0);
  const liveRevision = useLiveRefresh();
  useEffect(() => {
    let active = true;
    financeApi.members(wallet.id).then(data => { if (active) setMembers(data); })
      .catch(e => { if (active) setError(e instanceof Error ? e.message : "Não foi possível carregar os membros."); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [wallet.id, retry, liveRevision]);
  async function mutate(action: () => Promise<void>) {
    if (busy) return;
    setBusy(true); setError("");
    try { await action(); } catch (e) { setError(e instanceof Error ? e.message : "Não foi possível salvar."); }
    finally { setBusy(false); }
  }
  function add(event: FormEvent) {
    event.preventDefault();
    void mutate(async () => {
      const saved = await financeApi.addMember(wallet.id, email.trim(), role);
      setMembers(current => [...current, saved]); setEmail("");
    });
  }
  return <Sheet open onOpenChange={open => { if (!open && !busy) onClose(); }}>
    <SheetContent className="overflow-y-auto bg-white data-[side=right]:w-full data-[side=right]:sm:max-w-lg">
      <SheetHeader className="border-b p-6"><SheetTitle>Membros de {wallet.name}</SheetTitle><SheetDescription>Editores podem alterar transações. Visualizadores podem apenas consultar. Somente o dono gerencia os membros.</SheetDescription></SheetHeader>
      <div className="space-y-5 p-6">
        {error && <p role="alert" className="rounded-lg bg-red-50 p-3 text-sm text-red-700">{error}</p>}
        {loading ? <p role="status">Carregando…</p> : members.length === 0 ? <Button onClick={() => { setLoading(true); setError(""); setRetry(n => n + 1); }}>Tentar novamente</Button> : <ul className="space-y-4">{members.map(member => <li key={member.userId} className="space-y-3 rounded-xl border p-4">
          <div><p className="font-semibold">{member.name}</p><p className="break-all text-sm text-slate-500">{member.email}</p></div>
          {wallet.owned && member.role !== "DONO" ? <>
            <NativeSelect aria-label={`Papel de ${member.name}`} disabled={busy} value={member.role} onChange={e => {
              const nextRole = e.target.value as MemberRole;
              void mutate(async () => { const saved = await financeApi.updateMember(wallet.id, member.userId, nextRole); setMembers(current => current.map(m => m.userId === saved.userId ? saved : m)); });
            }}><option value="EDITOR">Editor</option><option value="VISUALIZADOR">Visualizador</option></NativeSelect>
            {removing === member.userId ? <div className="space-y-2"><p className="text-sm">Remover o acesso desta pessoa à carteira?</p><Button disabled={busy} variant="destructive" onClick={() => void mutate(async () => { await financeApi.removeMember(wallet.id, member.userId); setMembers(current => current.filter(m => m.userId !== member.userId)); setRemoving(null); })}>Confirmar remoção</Button><Button disabled={busy} variant="ghost" onClick={() => setRemoving(null)}>Cancelar</Button></div> : <Button disabled={busy} variant="ghost" className="text-red-600" onClick={() => setRemoving(member.userId)}>Remover acesso</Button>}
          </> : <p className="text-sm text-slate-500">{member.role === "DONO" ? "Dono" : member.role === "EDITOR" ? "Editor" : "Visualizador"}</p>}
        </li>)}</ul>}
        {wallet.owned && !loading && members.length > 0 && <form onSubmit={add} className="space-y-4 border-t pt-5"><h2 className="font-semibold">Adicionar pessoa</h2><p className="text-sm text-slate-500">A pessoa precisa ter uma conta. O acesso será liberado imediatamente.</p><fieldset disabled={busy} className="space-y-4">
          <label className="flex flex-col gap-2 text-sm">E-mail<Input required type="email" maxLength={255} value={email} onChange={e => setEmail(e.target.value)} /></label>
          <label className="flex flex-col gap-2 text-sm">Permissão<NativeSelect value={role} onChange={e => setRole(e.target.value as MemberRole)}><option value="VISUALIZADOR">Visualizador</option><option value="EDITOR">Editor</option></NativeSelect></label>
          <Button type="submit">{busy ? "Salvando…" : "Adicionar membro"}</Button>
        </fieldset></form>}
      </div>
    </SheetContent>
  </Sheet>;
}
