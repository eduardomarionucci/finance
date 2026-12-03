import { useLiveRefresh } from "@/lib/useLiveRefresh";
import { useEffect, useState } from "react";
import type { FormEvent, ReactNode } from "react";
import { Link } from "react-router-dom";
import { ArrowDownLeft, ArrowUpRight, ArrowLeftRight, Pencil, Plus, Trash2, Wallet as WalletIcon } from "lucide-react";
import FinanceLayout from "@/layout/FinanceLayout";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { NativeSelect } from "@/components/ui/native-select";
import { Sheet, SheetContent, SheetDescription, SheetHeader, SheetTitle } from "@/components/ui/sheet";
import { downloadReport, financeApi, hasSession } from "@/lib/api";
import type { Category, Transaction, TransactionType, Wallet } from "@/lib/api";

const money = (value: number) => new Intl.NumberFormat("pt-BR", { style: "currency", currency: "BRL" }).format(value);
const today = () => { const d = new Date(); return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`; };
const errorMessage = (error: unknown) => error instanceof Error ? error.message : "Não foi possível concluir. Tente novamente.";
function Field({ label, children }: { label: string; children: ReactNode }) { return <label className="flex min-w-0 flex-col gap-1.5 text-sm font-medium text-slate-700">{label}{children}</label>; }

export default function TransactionsPage() {
  const [transactions, setTransactions] = useState<Transaction[]>([]);
  const [wallets, setWallets] = useState<Wallet[]>([]);
  const [categories, setCategories] = useState<Category[]>([]);
  const [loading, setLoading] = useState(hasSession);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [reload, setReload] = useState(0);
  const liveRevision = useLiveRefresh();
  const [search, setSearch] = useState("");
  const [from, setFrom] = useState(today().slice(0, 7) + "-01");
  const [to, setTo] = useState("");
  const [type, setType] = useState("");
  const [wallet, setWallet] = useState("");
  const [category, setCategory] = useState("");
  const [status, setStatus] = useState("");
  const [page, setPage] = useState(0);
  const [size, setSize] = useState(20);
  const [sort, setSort] = useState("date,desc");
  const [totals, setTotals] = useState({ totalElements: 0, totalPages: 0, income: 0, expenses: 0 });
  const [editor, setEditor] = useState<{ transaction?: Transaction } | null>(null);
  const [deleting, setDeleting] = useState<Transaction | null>(null);
  const [exportBusy, setExportBusy] = useState(false);
  const [deleteBusy, setDeleteBusy] = useState(false);
  const [deleteError, setDeleteError] = useState("");

  useEffect(() => {
    let active = true;
    if (!hasSession()) return;
    const controller = new AbortController();
    const params = new URLSearchParams({ page: String(page), size: String(size), sort, search });
    for (const [key, value] of Object.entries({ startDate: from, endDate: to, type, walletId: wallet, categoryId: category, completed: status ? String(status === "completed") : "" })) {
      if (value) params.set(key, value);
    }
    if (from && to && from > to) return;
    const timer = setTimeout(() => {
    setLoading(true); setError("");
    Promise.all([financeApi.transactionPage(params, controller.signal), financeApi.wallets(), financeApi.categories()])
      .then(([result, accounts, labels]) => { if (active) {
        if (page > 0 && page >= result.totalPages) { setPage(Math.max(0, result.totalPages - 1)); return; }
        setTransactions(result.content); setTotals(result); setWallets(accounts); setCategories(labels);
      } })
      .catch(e => { if (active) setError(errorMessage(e)); })
      .finally(() => { if (active) setLoading(false); });
    }, 250);
    return () => { active = false; clearTimeout(timer); controller.abort(); };
  }, [liveRevision, reload, page, size, sort, search, from, to, type, wallet, category, status]);

  const invalidRange = Boolean(from && to && from > to);
  const filtered = invalidRange ? [] : transactions;
  const income = invalidRange ? 0 : totals.income;
  const expenses = invalidRange ? 0 : totals.expenses;

  async function exportReport() {
    if (exportBusy || invalidRange) return;
    setExportBusy(true); setError("");
    const params = new URLSearchParams({ sort, search });
    for (const [key, value] of Object.entries({ startDate: from, endDate: to, type, walletId: wallet, categoryId: category, completed: status ? String(status === "completed") : "" })) {
      if (value) params.set(key, value);
    }
    try { await downloadReport(params); setNotice("Extrato exportado com todos os resultados dos filtros."); }
    catch (error) { setError(errorMessage(error)); }
    finally { setExportBusy(false); }
  }

  async function remove() {
    if (!deleting || deleteBusy) return;
    setDeleteBusy(true); setDeleteError("");
    try { await financeApi.delete(deleting.id, deleting.walletId); setReload(n => n + 1); setDeleting(null); setNotice("Transação excluída."); }
    catch (e) { setDeleteError(errorMessage(e)); }
    finally { setDeleteBusy(false); }
  }

  return <FinanceLayout><main className="mx-auto w-full max-w-7xl space-y-6 p-4 sm:p-6 lg:p-8">
    <div className="flex flex-wrap items-center justify-between gap-4"><div><h1 className="text-3xl font-semibold tracking-tight">Transações</h1><p className="mt-2 text-sm text-slate-500">Suas receitas e despesas, organizadas em um só lugar.</p></div><Button disabled={loading || !!error || !hasSession()} onClick={() => setEditor({})} className="bg-blue-600 text-white hover:bg-blue-700"><Plus className="size-4" />Nova transação</Button></div>
    {!hasSession() ? <div className="rounded-2xl border bg-white p-8 text-center"><h2 className="font-semibold">Entre para acessar suas transações</h2><p className="my-3 text-sm text-slate-500">Seus dados ficam vinculados à sua conta.</p><Link to="/login" className="font-medium text-blue-600 underline">Entrar na conta</Link></div> : <>
      {notice && <p role="status" className="rounded-xl bg-emerald-50 p-3 text-sm text-emerald-800">{notice}</p>}
      {error ? <div role="alert" className="rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">{error}<Button variant="outline" className="ml-3" onClick={() => { setLoading(true); setError(""); setReload(n => n + 1); }}>Tentar novamente</Button><Link to="/login" className="ml-3 underline">Entrar novamente</Link></div> : <>
        <section aria-label="Resumo das transações filtradas" className="grid gap-4 sm:grid-cols-3">
          {[{ title: "Receitas recebidas", value: income, icon: ArrowDownLeft, color: "text-emerald-600 bg-emerald-50" }, { title: "Despesas pagas", value: expenses, icon: ArrowUpRight, color: "text-rose-600 bg-rose-50" }, { title: "Saldo realizado", value: (Math.round(income * 100) - Math.round(expenses * 100)) / 100, icon: WalletIcon, color: "text-blue-600 bg-blue-50" }].map(({ title, value, icon: Icon, color }) => <article key={title} className="rounded-2xl border border-slate-200 bg-white p-5"><div className="flex items-center justify-between"><h2 className="text-sm text-slate-500">{title}</h2><span className={`rounded-xl p-2 ${color}`}><Icon className="size-5" /></span></div><p className="mt-4 text-2xl font-semibold tabular-nums">{loading && !invalidRange ? "—" : money(value)}</p><p className="mt-2 text-xs text-slate-400">Conforme os filtros · sem pendências</p></article>)}
        </section>
        <section className="overflow-hidden rounded-2xl border border-slate-200 bg-white">
          <div className="grid gap-3 border-b border-slate-100 p-5 sm:grid-cols-2 lg:grid-cols-4">
            <Field label="Buscar descrição"><Input placeholder="Ex.: mercado, salário…" value={search} onChange={e => { setSearch(e.target.value); setPage(0); }} /></Field>
            <Field label="De"><Input type="date" value={from} onChange={e => { setFrom(e.target.value); setPage(0); }} /></Field><Field label="Até"><Input type="date" value={to} onChange={e => { setTo(e.target.value); setPage(0); }} /></Field>
            <Field label="Tipo"><NativeSelect value={type} onChange={e => { setType(e.target.value); setPage(0); }}><option value="">Todos os tipos</option><option value="RECEITA">Receitas</option><option value="DESPESA">Despesas</option></NativeSelect></Field>
            <Field label="Carteira"><NativeSelect value={wallet} onChange={e => { setWallet(e.target.value); setPage(0); }}><option value="">Todas as carteiras</option>{wallets.map(w => <option key={w.id} value={w.id}>{w.name}</option>)}</NativeSelect></Field>
            <Field label="Categoria"><NativeSelect value={category} onChange={e => { setCategory(e.target.value); setPage(0); }}><option value="">Todas as categorias</option>{categories.map(c => <option key={c.id} value={c.id}>{c.name}</option>)}</NativeSelect></Field>
            <Field label="Ordenar por"><NativeSelect value={sort} onChange={e => { setSort(e.target.value); setPage(0); }}><option value="date,desc">Mais recentes</option><option value="date,asc">Mais antigas</option><option value="amount,desc">Maior valor</option><option value="amount,asc">Menor valor</option></NativeSelect></Field><Field label="Status"><NativeSelect value={status} onChange={e => { setStatus(e.target.value); setPage(0); }}><option value="">Todos os status</option><option value="completed">Realizadas</option><option value="pending">Pendentes</option></NativeSelect></Field>
            <Button variant="outline" disabled={exportBusy || invalidRange || loading} onClick={exportReport}>{exportBusy ? "Exportando…" : "Exportar CSV"}</Button>
            <Button variant="ghost" className="self-end" onClick={() => { setPage(0); setSearch(""); setFrom(""); setTo(""); setType(""); setWallet(""); setCategory(""); setStatus(""); }}>Limpar filtros</Button>
          </div>
          {invalidRange && <p role="alert" className="px-5 pt-3 text-sm text-red-600">A data final deve ser igual ou posterior à inicial.</p>}
          {loading && !invalidRange ? <p role="status" className="p-12 text-center text-slate-500">Carregando transações…</p> : filtered.length === 0 ? <div className="p-12 text-center"><ArrowLeftRight className="mx-auto mb-3 size-8 text-slate-300" /><h2 className="font-semibold">Nenhuma transação encontrada</h2><p className="mt-2 text-sm text-slate-500">Cadastre sua primeira transação ou ajuste os filtros.</p></div> : <div className="overflow-x-auto"><table className="w-full text-left text-sm"><caption className="sr-only">Receitas e despesas do período selecionado</caption><thead className="bg-slate-50 text-xs text-slate-500"><tr>{["Descrição", "Data", "Categoria", "Carteira", "Status", "Valor", "Ações"].map(h => <th key={h} scope="col" className="whitespace-nowrap px-5 py-3 font-medium">{h}</th>)}</tr></thead><tbody className="divide-y divide-slate-100">{filtered.map(t => <tr key={t.id} className="hover:bg-slate-50/60"><td className="max-w-64 px-5 py-4"><p className="break-words font-medium">{t.description || "Sem descrição"}</p><p className="mt-1 text-xs text-slate-400">{t.type === "RECEITA" ? "Receita" : "Despesa"}</p></td><td className="whitespace-nowrap px-5 py-4 text-slate-500">{t.date.split("-").reverse().join("/")}</td><td className="px-5 py-4 text-slate-500">{t.categoryName}</td><td className="px-5 py-4 text-slate-500">{t.walletName}</td><td className="px-5 py-4"><span className={`whitespace-nowrap rounded-full px-2.5 py-1 text-xs ${t.completed ? "bg-emerald-50 text-emerald-700" : "bg-amber-50 text-amber-700"}`}>{t.completed ? (t.type === "RECEITA" ? "Recebido" : "Pago") : (t.type === "RECEITA" ? "A receber" : "A pagar")}</span></td><td className={`whitespace-nowrap px-5 py-4 font-semibold tabular-nums ${t.type === "RECEITA" ? "text-emerald-600" : "text-rose-600"}`}>{t.type === "RECEITA" ? "+" : "−"} {money(t.amount)}</td><td className="whitespace-nowrap px-5 py-4">{t.editable ? <><Button variant="ghost" size="icon" aria-label={`Editar ${t.description || "transação sem descrição"}`} onClick={() => setEditor({ transaction: t })}><Pencil className="size-4" /></Button><Button variant="ghost" size="icon" aria-label={`Excluir ${t.description || "transação sem descrição"}`} onClick={() => { setDeleting(t); setDeleteError(""); }}><Trash2 className="size-4 text-slate-400" /></Button></> : <span className="text-xs text-slate-400">Somente leitura</span>}</td></tr>)}</tbody></table></div>}
          <div className="flex flex-wrap items-center justify-between gap-3 border-t border-slate-100 p-5">
            <p role="status" className="text-sm text-slate-500">{invalidRange ? 0 : totals.totalElements} transação(ões) · Página {totals.totalPages ? page + 1 : 0} de {totals.totalPages}</p>
            <div className="flex flex-wrap items-end gap-3"><Field label="Por página"><NativeSelect value={size} onChange={e => { setSize(Number(e.target.value)); setPage(0); }}><option value="10">10</option><option value="20">20</option><option value="50">50</option></NativeSelect></Field>
              <Button variant="outline" disabled={loading || invalidRange || page === 0} onClick={() => setPage(p => p - 1)}>Anterior</Button>
              <Button variant="outline" disabled={loading || invalidRange || page + 1 >= totals.totalPages} onClick={() => setPage(p => p + 1)}>Próxima</Button>
            </div>
          </div>
        </section>
      </>}
    </>}
    {editor && <TransactionEditor transaction={editor.transaction} wallets={wallets} categories={categories} onWallet={w => setWallets(items => [...items, w])} onCategory={c => setCategories(items => [...items, c])} onClose={() => setEditor(null)} onSaved={() => { setReload(n => n + 1); setEditor(null); setNotice("Transação salva com sucesso."); }} />}
    <Sheet open={!!deleting} onOpenChange={open => { if (!open && !deleteBusy) setDeleting(null); }}><SheetContent className="bg-white p-6"><SheetHeader className="p-0"><SheetTitle>Excluir transação?</SheetTitle><SheetDescription>“{deleting?.description || "Transação sem descrição"}” será removida permanentemente. Esta ação não pode ser desfeita.</SheetDescription></SheetHeader>{deleteError && <p role="alert" className="text-sm text-red-600">{deleteError}</p>}<div className="mt-6 flex gap-3"><Button variant="outline" disabled={deleteBusy} onClick={() => setDeleting(null)}>Cancelar</Button><Button className="bg-red-600 text-white hover:bg-red-700" disabled={deleteBusy} onClick={remove}>{deleteBusy ? "Excluindo…" : "Excluir transação"}</Button></div></SheetContent></Sheet>
  </main></FinanceLayout>;
}

function TransactionEditor({ transaction, wallets, categories, onWallet, onCategory, onClose, onSaved }: {
  transaction?: Transaction; wallets: Wallet[]; categories: Category[];
  onWallet: (wallet: Wallet) => void; onCategory: (category: Category) => void; onClose: () => void; onSaved: (transaction: Transaction) => void;
}) {
  const [description, setDescription] = useState(transaction?.description ?? "");
  const [amount, setAmount] = useState(transaction ? String(transaction.amount) : "");
  const [type, setType] = useState<TransactionType>(transaction?.type ?? "DESPESA");
  const [date, setDate] = useState(transaction?.date ?? today());
  const [walletId, setWalletId] = useState(String(transaction?.walletId ?? wallets.find(w => w.editable)?.id ?? ""));
  const [categoryId, setCategoryId] = useState(String(transaction?.categoryId ?? ""));
  const [completed, setCompleted] = useState(transaction?.completed ?? true);
  const [newWallet, setNewWallet] = useState<string | null>(null);
  const [newCategory, setNewCategory] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");

  async function createOption(kind: "wallet" | "category") {
    const name = (kind === "wallet" ? newWallet : newCategory)?.trim();
    if (!name || busy) return;
    setBusy(true); setError("");
    try {
      if (kind === "wallet") { const w = await financeApi.createWallet(name); onWallet(w); setWalletId(String(w.id)); setNewWallet(null); }
      else { const c = await financeApi.createCategory(name, type); onCategory(c); setCategoryId(String(c.id)); setNewCategory(null); }
    } catch (e) { setError(errorMessage(e)); }
    finally { setBusy(false); }
  }

  async function submit(event: FormEvent) {
    event.preventDefault();
    if (busy) return;

    if (newWallet !== null || newCategory !== null) { setError("Salve ou cancele a criação da carteira/categoria antes de continuar."); return; }
    setBusy(true); setError("");
    try { onSaved(await financeApi.save({ description: description.trim(), amount: Number(amount), type, date, walletId: Number(walletId), categoryId: categoryId ? Number(categoryId) : null, completed }, transaction?.id, transaction?.walletId)); }
    catch (e) { setError(errorMessage(e)); setBusy(false); }
  }

  return <Sheet open onOpenChange={open => { if (!open && !busy) onClose(); }}><SheetContent className="overflow-y-auto bg-white data-[side=right]:w-full data-[side=right]:sm:max-w-lg">
    <SheetHeader className="border-b border-slate-100 p-6"><SheetTitle className="text-xl font-semibold">{transaction ? "Editar transação" : "Nova transação"}</SheetTitle><SheetDescription>Registre uma movimentação da sua carteira.</SheetDescription></SheetHeader>
    <form onSubmit={submit} className="space-y-5 p-6"><fieldset disabled={busy} className="space-y-5 disabled:opacity-60">
      <Field label="Tipo"><NativeSelect value={type} onChange={e => { setType(e.target.value as TransactionType); setCategoryId(""); }}><option value="DESPESA">Despesa</option><option value="RECEITA">Receita</option></NativeSelect></Field>
      <Field label="Descrição (opcional)"><Input autoFocus maxLength={255} value={description} onChange={e => setDescription(e.target.value)} placeholder="Ex.: compras do mês" /></Field>
      <div className="grid grid-cols-2 gap-4"><Field label="Valor (R$)"><Input required type="number" inputMode="decimal" min="0.01" max="999999999999.99" step="0.01" value={amount} onChange={e => setAmount(e.target.value)} placeholder="0,00" /></Field><Field label={completed ? "Data da realização" : "Data prevista"}><Input required type="date" value={date} onChange={e => setDate(e.target.value)} /></Field></div>
      <Field label="Carteira"><NativeSelect required value={walletId} onChange={e => setWalletId(e.target.value)}><option value="">Selecione uma carteira</option>{wallets.filter(w => w.editable).map(w => <option key={w.id} value={w.id}>{w.name}</option>)}</NativeSelect></Field>
      {newWallet === null ? <button type="button" className="text-sm font-medium text-blue-600" onClick={() => setNewWallet("")}>+ Criar carteira</button> : <div className="space-y-2 rounded-xl bg-slate-50 p-3"><Field label="Nome da nova carteira"><Input maxLength={100} value={newWallet} onChange={e => setNewWallet(e.target.value)} /></Field><div className="flex gap-2"><Button type="button" variant="outline" disabled={!newWallet.trim()} onClick={() => createOption("wallet")}>Criar carteira</Button><Button type="button" variant="ghost" onClick={() => setNewWallet(null)}>Cancelar</Button></div></div>}
      <Field label="Categoria (opcional)"><NativeSelect value={categoryId} onChange={e => setCategoryId(e.target.value)}><option value="">Sem categoria</option>{transaction?.categoryId && !categories.some(c => c.id === transaction.categoryId) && transaction.type === type && <option value={transaction.categoryId}>{transaction.categoryName} (atual)</option>}{categories.filter(c => c.type === type).map(c => <option key={c.id} value={c.id}>{c.name}</option>)}</NativeSelect></Field>
      {newCategory === null ? <button type="button" className="text-sm font-medium text-blue-600" onClick={() => setNewCategory("")}>+ Criar categoria</button> : <div className="space-y-2 rounded-xl bg-slate-50 p-3"><Field label={`Nome da categoria de ${type === "RECEITA" ? "receita" : "despesa"}`}><Input maxLength={80} value={newCategory} onChange={e => setNewCategory(e.target.value)} /></Field><div className="flex gap-2"><Button type="button" variant="outline" disabled={!newCategory.trim()} onClick={() => createOption("category")}>Criar categoria</Button><Button type="button" variant="ghost" onClick={() => setNewCategory(null)}>Cancelar</Button></div></div>}
      <Field label="Status"><NativeSelect value={completed ? "completed" : "pending"} onChange={e => setCompleted(e.target.value === "completed")}><option value="completed">{type === "RECEITA" ? "Recebido" : "Pago"}</option><option value="pending">{type === "RECEITA" ? "A receber" : "A pagar"}</option></NativeSelect></Field>
      <p className="text-xs text-slate-500">Somente transações pagas ou recebidas entram no saldo realizado.</p>
    </fieldset>{error && <p role="alert" className="rounded-lg bg-red-50 p-3 text-sm text-red-700">{error}</p>}<div className="flex justify-end gap-3 border-t border-slate-100 pt-5"><Button type="button" variant="outline" disabled={busy} onClick={onClose}>Cancelar</Button><Button type="submit" disabled={busy} className="bg-blue-600 text-white hover:bg-blue-700">{busy ? "Salvando…" : "Salvar transação"}</Button></div></form>
  </SheetContent></Sheet>;
}
