import { useLiveRefresh } from "@/lib/useLiveRefresh";
import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { Tag, Sparkles } from "lucide-react";
import { Button } from "@/components/ui/button";
import FinanceLayout from "@/layout/FinanceLayout";
import { financeApi, hasSession } from "@/lib/api";
import type { FinancialSummary, Wallet } from "@/lib/api";
import { Input } from "@/components/ui/input";
import { NativeSelect } from "@/components/ui/native-select";

const colors = [
  { bar: "bg-pink-500", icon: "bg-pink-100 text-pink-600" },
  { bar: "bg-violet-500", icon: "bg-violet-100 text-violet-600" },
  { bar: "bg-blue-500", icon: "bg-blue-100 text-blue-600" },
  { bar: "bg-teal-500", icon: "bg-teal-100 text-teal-600" },
  { bar: "bg-emerald-500", icon: "bg-emerald-100 text-emerald-600" },
];
const categoryColor = (id: number | null) => colors[(id ?? 0) % colors.length];
const currency = new Intl.NumberFormat("pt-BR", { style: "currency", currency: "BRL" });
const percentage = new Intl.NumberFormat("pt-BR", { maximumFractionDigits: 1 });
type Category = { id: number | null; name: string; amount: number; transactions: number; percentage: number };

function CategoryChart({ items }: { items: Category[] }) {
  const maxAmount = items.reduce((max, category) => Math.max(max, category.amount), 0.01);
  return (
    <div className="overflow-x-auto pb-2" role="region" aria-label="Gráfico de despesas por categoria" tabIndex={0}>
      <div className="flex h-56 min-w-full items-end gap-3" style={{ minWidth: Math.max(items.length * 76, 240) }}>
        {items.map(category => (
          <div key={category.id ?? "uncategorized"} className="flex h-full min-w-0 flex-1 flex-col items-center gap-3">
            <div className="relative flex min-h-0 w-full max-w-14 flex-1 items-end justify-center">
              <div
                className={`relative w-full rounded-t-3xl transition-[height] duration-500 motion-reduce:transition-none ${categoryColor(category.id).bar}`}
                style={{ height: `${category.amount / maxAmount * 100}%` }}
                title={`${category.name}: ${currency.format(category.amount)}`}
              >
                <span className="absolute inset-x-1 top-1 bottom-1 flex items-start justify-center overflow-hidden">
                  <span className="inline-flex aspect-square h-8 max-h-full max-w-full items-center justify-center rounded-full bg-white shadow-sm">
                    <Tag className="h-1/2 max-h-4 w-1/2 max-w-4 text-slate-700" />
                  </span>
                </span>
              </div>
            </div>
            <span title={category.name} className="w-full truncate text-center text-xs font-medium text-slate-500">{category.name}</span>
          </div>
        ))}
      </div>
    </div>
  );
}

function CategoryList({ items }: { items: Category[] }) {
  return (
    <ul className="divide-y divide-slate-200 rounded-2xl border border-slate-200 bg-slate-50">
      {items.map(category => (
        <li key={category.id ?? "uncategorized"} className="flex flex-wrap items-center gap-3 p-4">
          <div className={`inline-flex size-10 shrink-0 items-center justify-center rounded-2xl ${categoryColor(category.id).icon}`}>
            <Tag className="size-4" />
          </div>
          <div className="min-w-0 flex-1">
            <p className="break-words text-sm font-semibold text-slate-900">{category.name}</p>
            <p className="text-xs text-slate-500">{category.transactions} transação(ões)</p>
          </div>
          <div className="ml-auto text-right tabular-nums">
            <p className="text-sm font-semibold text-rose-600">{currency.format(category.amount)}</p>
            <p className="text-sm font-medium text-slate-500">{percentage.format(category.percentage)}%</p>
          </div>
        </li>
      ))}
    </ul>
  );
}

export default function DashboardPage() {
  const [data, setData] = useState<FinancialSummary>({ totalIncome: 0, totalExpense: 0, balance: 0, transactionCount: 0, byCategory: [], byMonth: [], recent: [] });
  const [wallets, setWallets] = useState<Wallet[]>([]);
  const [wallet, setWallet] = useState("");
  const [from, setFrom] = useState("");
  const [to, setTo] = useState("");
  const [status, setStatus] = useState("");
  const invalidRange = Boolean(from && to && from > to);
  const [loading, setLoading] = useState(hasSession);
  const [error, setError] = useState("");
  const [reload, setReload] = useState(0);
  const liveRevision = useLiveRefresh();

  useEffect(() => {
    if (!hasSession()) return;
    let active = true;
    if (invalidRange) return;
    const controller = new AbortController();
    const params = new URLSearchParams();
    if (from) params.set("startDate", from);
    if (to) params.set("endDate", to);
    if (status) params.set("completed", String(status === "completed"));
    Promise.all([financeApi.summary(wallet, params, controller.signal), financeApi.wallets()])
      .then(([summary, accounts]) => { if (active) { setData(summary); setWallets(accounts); setError(""); } })
      .catch(reason => { if (active) setError(reason instanceof Error ? reason.message : "Não foi possível carregar o dashboard."); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; controller.abort(); };
  }, [liveRevision, reload, wallet, from, to, status, invalidRange]);

  const summary = { income: data.totalIncome, expenses: data.totalExpense, balance: data.balance, recent: data.recent,
    categories: data.byCategory.filter(c => c.type === "DESPESA").map(c => ({ id: c.categoryId, name: c.categoryName, amount: c.total, transactions: c.transactionCount, percentage: data.totalExpense > 0 ? c.total / data.totalExpense * 100 : 0 })) };
  const cards = [
    { title: "Receitas", amount: summary.income, color: "text-emerald-600" },
    { title: "Despesas", amount: summary.expenses, color: "text-rose-600" },
    { title: status === "completed" ? "Saldo realizado" : "Saldo previsto", amount: summary.balance, color: "text-blue-600" },
  ];

  return (
    <FinanceLayout>
      <main className="p-4 sm:p-6 lg:p-8">
        <section className="mb-6 flex flex-col gap-4 rounded-2xl border border-slate-200 bg-gradient-to-r from-blue-600 to-indigo-600 p-6 text-white shadow-sm md:flex-row md:items-center md:justify-between">
          <div>
            <div className="mb-2 flex items-center gap-2 text-sm text-blue-100"><Sparkles className="size-4" />Seu controle financeiro</div>
            <h1 className="text-2xl font-semibold">Suas finanças em um só lugar.</h1>
            <p className="mt-2 max-w-xl text-sm text-blue-100">Acompanhe receitas e despesas realizadas e pendentes. Use os filtros para consultar cada período.</p>
          </div>
          <Button asChild className="rounded-lg bg-white px-4 py-2 text-sm font-medium text-slate-900 hover:bg-slate-100"><Link to="/transactions">Ver transações</Link></Button>
        </section>

        {hasSession() && <section aria-label="Filtros do resumo" className="mb-6 grid gap-4 rounded-2xl border bg-white p-5 sm:grid-cols-2 lg:grid-cols-4">
          <label className="flex flex-col gap-2 text-sm">Carteira<NativeSelect value={wallet} onChange={e => { setWallet(e.target.value); setLoading(true); }}><option value="">Todas as carteiras</option>{wallets.map(w => <option key={w.id} value={w.id}>{w.name}</option>)}</NativeSelect></label>
          <label className="flex flex-col gap-2 text-sm">De<Input type="date" value={from} onChange={e => { setFrom(e.target.value); setLoading(true); }} /></label>
          <label className="flex flex-col gap-2 text-sm">Até<Input type="date" value={to} onChange={e => { setTo(e.target.value); setLoading(true); }} /></label>
          <label className="flex flex-col gap-2 text-sm">Status<NativeSelect value={status} onChange={e => { setStatus(e.target.value); setLoading(true); }}><option value="">Realizadas e pendentes</option><option value="completed">Apenas realizadas</option><option value="pending">Apenas pendentes</option></NativeSelect></label>
        </section>}
        {invalidRange ? <p role="alert" className="text-red-600">A data final deve ser igual ou posterior à inicial.</p> : !hasSession() ? (
          <div className="rounded-2xl border border-slate-200 bg-white p-8 text-center">
            <h2 className="font-semibold">Entre para visualizar seu resumo financeiro</h2>
            <Link to="/login" className="mt-3 inline-block text-blue-600 underline">Entrar na conta</Link>
          </div>
        ) : error ? (
          <div role="alert" className="rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
            <p>{error}</p>
            <Button variant="outline" className="mt-3" onClick={() => { setLoading(true); setError(""); setReload(value => value + 1); }}>Tentar novamente</Button>
            <Link to="/login" className="ml-3 underline">Entrar novamente</Link>
          </div>
        ) : loading ? (
          <p role="status" className="rounded-2xl border border-slate-200 bg-white p-12 text-center text-slate-500">Carregando seus dados financeiros…</p>
        ) : (
          <>
            <section aria-label="Resumo financeiro" className="grid gap-4 md:grid-cols-3">
              {cards.map(card => (
                <article key={card.title} className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
                  <h2 className="text-sm text-slate-500">{card.title}</h2>
                  <p className={`mt-3 break-words text-2xl font-semibold tabular-nums ${card.color}`}>{currency.format(card.amount)}</p>
                  <p className="mt-2 text-xs text-slate-500">Conforme os filtros · {status === "completed" ? "realizadas" : status === "pending" ? "pendentes" : "inclui pendências"}</p>
                </article>
              ))}
            </section>
            <section className="mt-6 grid gap-4 xl:grid-cols-[1.5fr_0.9fr]">
              <article className="min-w-0 rounded-3xl border border-slate-200 bg-white p-6 shadow-sm">
                <div className="mb-5 flex flex-wrap items-center justify-between gap-3">
                  <div><h2 className="text-sm font-medium text-slate-900">Despesas por categoria</h2><p className="text-sm text-slate-500">Valores conforme o período e status selecionados.</p></div>
                  <span className="rounded-full bg-slate-100 px-3 py-1 text-sm font-medium text-slate-700">{summary.categories.length} categorias</span>
                </div>
                {summary.categories.length > 0 ? (
                  <>
                    <CategoryChart items={summary.categories} />
                    <p className="my-4 text-sm font-semibold text-slate-900">Total: {currency.format(summary.expenses)}</p>
                    <CategoryList items={summary.categories} />
                  </>
                ) : <p className="py-12 text-center text-sm text-slate-500">Nenhuma despesa encontrada para estes filtros.</p>}
              </article>
              <article className="min-w-0 rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
                <h2 className="text-sm font-medium text-slate-900">Últimas transações</h2>
                {summary.recent.length === 0 ? <p className="mt-4 text-sm text-slate-500">Nenhuma transação encontrada.</p> : (
                  <ul className="mt-4 space-y-3 text-sm">
                    {summary.recent.map(transaction => (
                      <li key={transaction.id} className="rounded-lg bg-slate-50 p-3">
                        <div className="flex flex-wrap items-start justify-between gap-2">
                          <p className="min-w-0 flex-1 break-words font-medium text-slate-900">{transaction.description || "Sem descrição"}</p>
                          <p className={`font-semibold tabular-nums ${transaction.type === "RECEITA" ? "text-emerald-600" : "text-rose-600"}`}>{transaction.type === "RECEITA" ? "+" : "−"} {currency.format(transaction.amount)}</p>
                        </div>
                        <p className="mt-1 break-words text-xs text-slate-500">{transaction.date.split("-").reverse().join("/")} · {transaction.walletName} · {transaction.completed ? "Realizada" : "Pendente"}</p>
                      </li>
                    ))}
                  </ul>
                )}
              </article>
            </section>
            <section className="mt-6 overflow-x-auto rounded-2xl border bg-white p-5"><h2 className="mb-4 font-semibold">Resumo por mês</h2><p className="mb-3 text-sm text-slate-500">{data.transactionCount} transação(ões) no período.</p>
              {data.byMonth.length === 0 ? <p className="text-sm text-slate-500">Nenhuma movimentação.</p> : <table className="w-full text-left text-sm"><thead><tr><th className="p-2">Mês</th><th className="p-2">Receitas</th><th className="p-2">Despesas</th></tr></thead><tbody>{data.byMonth.map(month => <tr key={month.month} className="border-t"><td className="p-2">{month.month.split("-").reverse().join("/")}</td><td className="p-2 text-emerald-600">{currency.format(month.income)}</td><td className="p-2 text-rose-600">{currency.format(month.expense)}</td></tr>)}</tbody></table>}
            </section>
          </>
        )}
      </main>
    </FinanceLayout>
  );
}
