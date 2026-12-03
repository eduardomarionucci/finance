import { useLiveRefresh } from "@/lib/useLiveRefresh";
import { useEffect, useState } from "react";
import type { FormEvent } from "react";
import { Link } from "react-router-dom";
import { Pencil, Plus, Trash2, Users } from "lucide-react";
import WalletMembersPanel from "./WalletMembersPanel";
import FinanceLayout from "@/layout/FinanceLayout";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { NativeSelect } from "@/components/ui/native-select";
import { Sheet, SheetContent, SheetHeader, SheetTitle, SheetDescription } from "@/components/ui/sheet";
import { financeApi, hasSession } from "@/lib/api";
import type { Category, Wallet, TransactionType } from "@/lib/api";

type Item = Category | Wallet;
type Props = { kind: "wallets" | "categories" };
const message = (error: unknown) => error instanceof Error ? error.message : "Não foi possível concluir a operação.";

// These two small catalogs share the same list and side-panel interaction.
export default function CatalogPage({ kind }: Props) {
  const isWallet = kind === "wallets";
  const title = isWallet ? "Carteiras" : "Categorias";
  const singular = isWallet ? "carteira" : "categoria";
  const [items, setItems] = useState<Item[]>([]);
  const [loading, setLoading] = useState(hasSession);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [reload, setReload] = useState(0);
  const liveRevision = useLiveRefresh();
  const [editor, setEditor] = useState<{ item?: Item } | null>(null);
  const [deleting, setDeleting] = useState<Item | null>(null);
  const [busy, setBusy] = useState(false);
  const [deleteError, setDeleteError] = useState("");
  const [sharing, setSharing] = useState<Wallet | null>(null);

  useEffect(() => {
    if (!hasSession()) return;
    let active = true;
    const request = isWallet ? financeApi.wallets() : financeApi.categories();
    request.then(data => { if (active) setItems(data); })
      .catch(e => { if (active) setError(message(e)); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [isWallet, liveRevision, reload]);

  async function remove() {
    if (!deleting || busy) return;
    setBusy(true); setDeleteError("");
    try {
      if (isWallet) await financeApi.deleteWallet(deleting.id);
      else await financeApi.deleteCategory(deleting.id);
      setItems(current => current.filter(item => item.id !== deleting.id));
      setDeleting(null); setNotice("Exclusão concluída.");
    } catch (e) { setDeleteError(message(e)); }
    finally { setBusy(false); }
  }

  return <FinanceLayout><main className="mx-auto w-full max-w-5xl space-y-6 p-4 sm:p-6 lg:p-8">
    <div className="flex flex-wrap items-center justify-between gap-4">
      <div><h1 className="text-3xl font-semibold">{title}</h1><p className="mt-2 text-sm text-slate-500">{isWallet ? "Organize suas movimentações em carteiras." : "Organize suas receitas e despesas por categoria."}</p></div>
      <Button disabled={!hasSession() || loading || !!error} onClick={() => setEditor({})} className="rounded-lg bg-blue-600 text-white hover:bg-blue-700"><Plus className="size-4" />Nova {singular}</Button>
    </div>
    {!hasSession() ? <p className="rounded-2xl border border-slate-200 bg-white p-6"><Link to="/login" className="text-blue-600 underline">Entre na sua conta</Link> para acessar seus dados.</p> : <>
      {notice && <p role="status" className="rounded-xl bg-emerald-50 p-3 text-sm text-emerald-800">{notice}</p>}
      {error ? <div role="alert" className="rounded-xl bg-red-50 p-4 text-red-700"><p>{error}</p><Button variant="outline" onClick={() => { setLoading(true); setError(""); setReload(n => n + 1); }}>Tentar novamente</Button></div>
        : loading ? <p role="status">Carregando…</p>
        : items.length === 0 ? <p className="rounded-2xl border border-slate-200 bg-white p-10 text-center text-slate-500">Nenhuma {singular} cadastrada. Use o botão acima para começar.</p>
        : <ul className="divide-y divide-slate-100 overflow-hidden rounded-2xl border border-slate-200 bg-white">{items.map(item => <li key={item.id} className="flex items-center gap-3 p-5">
          <div className="min-w-0 flex-1"><p className="break-words font-semibold">{item.name}</p><p className="mt-1 break-words text-sm text-slate-500">{"type" in item ? (item.type === "RECEITA" ? "Receita" : "Despesa") : item.description || "Sem descrição"}</p></div>
          {isWallet && "editable" in item && <Button variant="ghost" size="icon" aria-label={`Membros de ${item.name}`} onClick={() => setSharing(item)}><Users className="size-4" /></Button>}
          {item.owned ? <div className="flex shrink-0 gap-1"><Button variant="ghost" size="icon" aria-label={`Editar ${item.name}`} onClick={() => setEditor({ item })}><Pencil className="size-4" /></Button><Button variant="ghost" size="icon" aria-label={`Excluir ${item.name}`} onClick={() => { setDeleting(item); setDeleteError(""); }}><Trash2 className="size-4 text-red-600" /></Button></div> : <span className="text-xs text-slate-500">Compartilhada</span>}
        </li>)}</ul>}
    </>}
    {sharing && <WalletMembersPanel key={sharing.id} wallet={sharing} onClose={() => setSharing(null)} />}
    {editor && <CatalogEditor kind={kind} item={editor.item} onClose={() => setEditor(null)} onSave={item => {
      setItems(current => [...current.filter(existing => existing.id !== item.id), item].sort((a, b) => a.name.localeCompare(b.name, "pt-BR")));
      setEditor(null); setNotice("Dados salvos com sucesso.");
    }} />}
    <Sheet open={!!deleting} onOpenChange={open => { if (!open && !busy) setDeleting(null); }}>
      <SheetContent className="bg-white p-6"><SheetHeader className="p-0"><SheetTitle>Excluir {singular}?</SheetTitle><SheetDescription>{isWallet ? `A carteira “${deleting?.name}” e todas as suas transações e associações de membros serão excluídas permanentemente.` : `A categoria “${deleting?.name}” só pode ser excluída se não possuir transações vinculadas.`}</SheetDescription></SheetHeader>
        {deleteError && <p role="alert" className="mt-4 text-sm text-red-600">{deleteError}</p>}
        <div className="mt-6 flex gap-3"><Button variant="outline" disabled={busy} onClick={() => setDeleting(null)}>Cancelar</Button><Button disabled={busy} onClick={remove} className="rounded-lg bg-red-600 text-white hover:bg-red-700">{busy ? "Excluindo…" : "Confirmar exclusão"}</Button></div>
      </SheetContent>
    </Sheet>
  </main></FinanceLayout>;
}

function CatalogEditor({ kind, item, onClose, onSave }: Props & { item?: Item; onClose: () => void; onSave: (item: Item) => void }) {
  const isWallet = kind === "wallets";
  const [name, setName] = useState(item?.name ?? "");
  const [description, setDescription] = useState(item && "description" in item ? item.description ?? "" : "");
  const [type, setType] = useState<TransactionType>(item && "type" in item ? item.type : "DESPESA");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");

  async function submit(event: FormEvent) {
    event.preventDefault();
    if (busy) return;
    if (!name.trim()) { setError("Informe um nome."); return; }
    setBusy(true); setError("");
    try {
      const saved = isWallet
        ? item ? await financeApi.updateWallet(item.id, name.trim(), description.trim()) : await financeApi.createWallet(name.trim(), description.trim())
        : item ? await financeApi.updateCategory(item.id, name.trim(), type) : await financeApi.createCategory(name.trim(), type);
      onSave(saved);
    } catch (e) { setError(message(e)); setBusy(false); }
  }

  return <Sheet open onOpenChange={open => { if (!open && !busy) onClose(); }}><SheetContent className="overflow-y-auto bg-white data-[side=right]:w-full data-[side=right]:sm:max-w-lg">
    <SheetHeader className="border-b border-slate-100 p-6"><SheetTitle>{item ? "Editar" : "Nova"} {isWallet ? "carteira" : "categoria"}</SheetTitle><SheetDescription>Preencha os dados abaixo para salvar.</SheetDescription></SheetHeader>
    <form onSubmit={submit} className="space-y-5 p-6"><fieldset disabled={busy} className="space-y-5">
      <label className="flex flex-col gap-2 text-sm font-medium">Nome<Input autoFocus required maxLength={isWallet ? 100 : 80} value={name} onChange={e => setName(e.target.value)} /></label>
      {isWallet ? <label className="flex flex-col gap-2 text-sm font-medium">Descrição (opcional)<Input maxLength={500} value={description} onChange={e => setDescription(e.target.value)} /></label> : <label className="flex flex-col gap-2 text-sm font-medium">Tipo<NativeSelect value={type} onChange={e => setType(e.target.value as TransactionType)}><option value="DESPESA">Despesa</option><option value="RECEITA">Receita</option></NativeSelect></label>}
    </fieldset>{error && <p role="alert" className="rounded-lg bg-red-50 p-3 text-sm text-red-700">{error}</p>}
      <div className="flex justify-end gap-3"><Button type="button" variant="outline" disabled={busy} onClick={onClose}>Cancelar</Button><Button disabled={busy} type="submit" className="rounded-lg bg-blue-600 text-white hover:bg-blue-700">{busy ? "Salvando…" : "Salvar"}</Button></div>
    </form>
  </SheetContent></Sheet>;
}
