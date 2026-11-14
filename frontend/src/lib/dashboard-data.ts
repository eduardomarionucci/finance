import type { Transaction } from "./api";

export function summarizeTransactions(transactions: Transaction[]) {
  const completed = transactions.filter(transaction => transaction.completed);
  const grouped = new Map<number | null, { id: number | null; name: string; cents: number; transactions: number }>();
  let incomeCents = 0;
  let expenseCents = 0;

  for (const transaction of completed) {
    const cents = Math.round(transaction.amount * 100);
    if (transaction.type === "RECEITA") {
      incomeCents += cents;
      continue;
    }
    expenseCents += cents;
    const category = grouped.get(transaction.categoryId) ?? {
      id: transaction.categoryId,
      name: transaction.categoryName || "Sem categoria",
      cents: 0,
      transactions: 0,
    };
    category.cents += cents;
    category.transactions += 1;
    grouped.set(transaction.categoryId, category);
  }

  return {
    income: incomeCents / 100,
    expenses: expenseCents / 100,
    balance: (incomeCents - expenseCents) / 100,
    categories: [...grouped.values()].sort((a, b) => b.cents - a.cents).map(category => ({
      id: category.id,
      name: category.name,
      amount: category.cents / 100,
      transactions: category.transactions,
      percentage: expenseCents > 0 ? Math.round(category.cents / expenseCents * 1000) / 10 : 0,
    })),
    recent: [...completed].sort((a, b) => b.date.localeCompare(a.date) || b.id - a.id).slice(0, 5),
  };
}
