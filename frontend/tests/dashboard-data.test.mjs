import test from "node:test";
import assert from "node:assert/strict";
import { summarizeTransactions } from "../src/lib/dashboard-data.ts";

const transaction = (overrides = {}) => ({
  id: 1, description: "Compras", amount: 10, type: "DESPESA", date: "2026-11-12",
  walletId: 1, walletName: "Pessoal", categoryId: 1, categoryName: "Mercado",
  completed: true, editable: true, ...overrides,
});

test("counts completed transactions only, preserving cents and negative balances", () => {
  const summary = summarizeTransactions([
    transaction({ id: 1, amount: 0.1 }),
    transaction({ id: 2, amount: 0.2 }),
    transaction({ id: 3, amount: 0.2, type: "RECEITA" }),
    transaction({ id: 4, amount: 999, completed: false }),
    transaction({ id: 5, amount: 999, type: "RECEITA", completed: false }),
  ]);
  assert.equal(summary.expenses, 0.3);
  assert.equal(summary.income, 0.2);
  assert.equal(summary.balance, -0.1);
  assert.equal(summary.categories[0].transactions, 2);
  assert.equal(summary.categories[0].percentage, 100);
  assert.equal(summary.recent.length, 3);
});

test("groups by category ID across wallets, keeping equal names and uncategorized expenses distinct", () => {
  const summary = summarizeTransactions([
    transaction({ amount: 10 }),
    transaction({ id: 2, amount: 20, walletId: 2 }),
    transaction({ id: 3, amount: 50, categoryId: 2 }),
    transaction({ id: 4, amount: 20, categoryId: null, categoryName: "" }),
  ]);
  assert.deepEqual(summary.categories.map(c => [c.id, c.amount, c.percentage]), [
    [2, 50, 50], [1, 30, 30], [null, 20, 20],
  ]);
  assert.equal(summary.categories[2].name, "Sem categoria");
});

test("empty accounts have zero totals and no fabricated chart or activity data", () => {
  assert.deepEqual(summarizeTransactions([]), { income: 0, expenses: 0, balance: 0, categories: [], recent: [] });
});

test("recent transactions are sorted by date and ID and limited to five", () => {
  const items = Array.from({ length: 7 }, (_, i) => transaction({ id: i + 1 }));
  items.push(transaction({ id: 8, date: "2025-01-01" }));
  assert.deepEqual(summarizeTransactions(items).recent.map(t => t.id), [7, 6, 5, 4, 3]);
  assert.deepEqual(items.map(t => t.id), [1, 2, 3, 4, 5, 6, 7, 8]);
});
