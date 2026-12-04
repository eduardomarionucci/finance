const API_URL = import.meta.env.VITE_API_URL ?? "http://localhost:8081";
const AUTH_STORAGE_KEY = "finance.jwt";

export function connectLiveUpdates(onChange: () => void) {
  const controller = new AbortController();
  let retry: ReturnType<typeof setTimeout> | undefined;
  async function connect() {
    const token = localStorage.getItem(AUTH_STORAGE_KEY);
    if (!token || controller.signal.aborted) return;
    try {
      const response = await fetch(`${API_URL}/api/v1/events`, {
        headers: { Authorization: `Bearer ${token}`, Accept: "text/event-stream" }, signal: controller.signal,
      });
      if (response.status === 401) { logout(); onChange(); return; }
      if (!response.ok || !response.body) throw new Error("Conexão indisponível");
      const reader = response.body.getReader();
      const decoder = new TextDecoder();
      let buffer = "";
      try {
        while (!controller.signal.aborted) {
          const { done, value } = await reader.read();
          if (done) break;
          buffer += decoder.decode(value, { stream: true }).replace(/\r/g, "");
          let end: number;
          while ((end = buffer.indexOf("\n\n")) !== -1) {
            const event = buffer.slice(0, end); buffer = buffer.slice(end + 2);
            if (/^event: ?changed$/m.test(event)) onChange();
          }
        }
      } finally { reader.releaseLock(); }
    } catch { /* A reconnect also refreshes changes missed while offline. */ }
    if (!controller.signal.aborted) retry = setTimeout(connect, 3000);
  }
  void connect();
  return () => { controller.abort(); clearTimeout(retry); };
}

export async function downloadReport(params: URLSearchParams) {
  const response = await fetch(`${API_URL}/api/v1/reports/transactions.csv?${params}`, {
    headers: { Authorization: `Bearer ${localStorage.getItem(AUTH_STORAGE_KEY) ?? ""}` },
  });
  if (response.status === 401) logout();
  if (!response.ok) {
    const error = await response.json().catch(() => null) as ApiError | null;
    throw new Error(error?.message ?? "Não foi possível exportar o extrato.");
  }
  const url = URL.createObjectURL(await response.blob());
  const link = document.createElement("a");
  link.href = url; link.download = "extrato.csv"; link.click();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}

type ApiError = { message?: string };

async function request<T>(path: string, options: RequestInit = {}): Promise<T> {
  const headers = new Headers(options.headers);
  headers.set("Content-Type", "application/json");
  const isPublicAuth = path.startsWith("/api/v1/auth/");
  const credentials = isPublicAuth ? null : localStorage.getItem(AUTH_STORAGE_KEY);
  if (credentials) headers.set("Authorization", `Bearer ${credentials}`);

  const response = await fetch(`${API_URL}${path}`, { ...options, headers });
  if (response.status === 401 && !isPublicAuth) {
    logout();
    throw new Error("Sua sessão expirou. Entre novamente para continuar.");
  }
  if (!response.ok) {
    const error = (await response.json().catch(() => null)) as ApiError | null;
    throw new Error(error?.message ?? "Não foi possível concluir a operação.");
  }
  return response.status === 204 ? undefined as T : response.json() as Promise<T>;
}

export type User = { id: number; name: string; email: string };
type AuthResponse = { accessToken: string; token: string; user: User };

function saveToken(token: string) {
  localStorage.setItem(AUTH_STORAGE_KEY, token);
  window.dispatchEvent(new Event("finance:session-changed"));
}

export async function register(name: string, email: string, password: string) {
  const response = await request<AuthResponse>("/api/v1/auth/register", {
    method: "POST",
    body: JSON.stringify({ name, email, password }),
  });
  saveToken(response.accessToken ?? response.token);
  return response.user;
}

export async function login(email: string, password: string) {
  const response = await request<AuthResponse>("/api/v1/auth/login", {
    method: "POST",
    body: JSON.stringify({ email, password }),
  });
  saveToken(response.accessToken ?? response.token);
  return response.user;
}

export function getCurrentUser() {
  return request<User>("/api/v1/users/me");
}

export function updateProfile(name: string) {
  return request<User>("/api/v1/users/me", { method: "PUT", body: JSON.stringify({ name }) });
}
export function changePassword(currentPassword: string, newPassword: string) {
  return request<{ message: string }>("/api/v1/users/me/password", { method: "PATCH", body: JSON.stringify({ currentPassword, newPassword }) });
}

export type RecoveryResponse = { message: string; debugToken?: string };
export function forgotPassword(email: string) {
  return request<RecoveryResponse>("/api/v1/auth/forgot-password", { method: "POST", body: JSON.stringify({ email }) });
}
export function resetPassword(token: string, newPassword: string) {
  return request<{ message: string }>("/api/v1/auth/reset-password", { method: "POST", body: JSON.stringify({ token, newPassword }) });
}

export function logout() {
  localStorage.removeItem(AUTH_STORAGE_KEY);
  window.dispatchEvent(new Event("finance:session-changed"));
}

export function subscribeSession(onChange: () => void) {
  const onStorage = (event: StorageEvent) => {
    if (event.key === AUTH_STORAGE_KEY || event.key === null) onChange();
  };
  window.addEventListener("finance:session-changed", onChange);
  window.addEventListener("storage", onStorage);
  return () => {
    window.removeEventListener("finance:session-changed", onChange);
    window.removeEventListener("storage", onStorage);
  };
}

export function hasSession() { return Boolean(localStorage.getItem(AUTH_STORAGE_KEY)); }

export type TransactionType = "RECEITA" | "DESPESA";
export type FinancialSummary = {
  totalIncome: number; totalExpense: number; balance: number; transactionCount: number;
  byCategory: { categoryId: number | null; categoryName: string; type: TransactionType; total: number; transactionCount: number }[];
  byMonth: { month: string; income: number; expense: number }[];
  recent: Transaction[];
};
export type MemberRole = "EDITOR" | "VISUALIZADOR";
export type WalletMember = { userId: number; name: string; email: string; role: MemberRole | "DONO" };
export type Wallet = { id: number; name: string; editable: boolean; description: string | null; owned: boolean };
export type Category = { id: number; name: string; type: TransactionType; owned: boolean };
export type TransactionInput = {
  description: string; amount: number; type: TransactionType; date: string;
  walletId: number; categoryId: number | null; completed: boolean;
};
export type Transaction = Omit<TransactionInput, "categoryId"> & {
  id: number; categoryId: number | null; walletName: string; categoryName: string; editable: boolean;
};
export const financeApi = {
  summary: (walletId: string, params: URLSearchParams, signal?: AbortSignal) => request<FinancialSummary>(`/api/v1/${walletId ? `wallets/${walletId}/` : ""}summary?${params}`, { signal }),
  transactionPage: (params: URLSearchParams, signal?: AbortSignal) => request<{ content: Transaction[]; number: number; totalElements: number; totalPages: number; income: number; expenses: number }>(`/api/v1/transactions/page?${params}`, { signal }),
  members: (id: number) => request<WalletMember[]>(`/api/v1/wallets/${id}/members`),
  addMember: (id: number, email: string, role: MemberRole) => request<WalletMember>(`/api/v1/wallets/${id}/members`, { method: "POST", body: JSON.stringify({ email, role }) }),
  updateMember: (id: number, userId: number, role: MemberRole) => request<WalletMember>(`/api/v1/wallets/${id}/members/${userId}`, { method: "PATCH", body: JSON.stringify({ role }) }),
  removeMember: (id: number, userId: number) => request<void>(`/api/v1/wallets/${id}/members/${userId}`, { method: "DELETE" }),
  transactions: () => request<Transaction[]>("/api/v1/transactions"),
  wallets: () => request<Wallet[]>("/api/v1/wallets"),
  categories: () => request<Category[]>("/api/v1/categories"),
  createWallet: (name: string, description = "") => request<Wallet>("/api/v1/wallets", { method: "POST", body: JSON.stringify({ name, description }) }),
  updateWallet: (id: number, name: string, description: string) => request<Wallet>(`/api/v1/wallets/${id}`, { method: "PUT", body: JSON.stringify({ name, description }) }),
  deleteWallet: (id: number) => request<void>(`/api/v1/wallets/${id}`, { method: "DELETE" }),
  updateCategory: (id: number, name: string, type: TransactionType) => request<Category>(`/api/v1/categories/${id}`, { method: "PUT", body: JSON.stringify({ name, type }) }),
  deleteCategory: (id: number) => request<void>(`/api/v1/categories/${id}`, { method: "DELETE" }),
  createCategory: (name: string, type: TransactionType) => request<Category>("/api/v1/categories", { method: "POST", body: JSON.stringify({ name, type }) }),
  save: (data: TransactionInput, id?: number, originalWalletId?: number) => request<Transaction>(
    id && originalWalletId !== undefined && originalWalletId !== data.walletId
      ? `/api/v1/transactions/${id}`
      : `/api/v1/wallets/${data.walletId}/transactions${id ? `/${id}` : ""}`,
    { method: id ? "PUT" : "POST", body: JSON.stringify(data) }),
  delete: (id: number, walletId: number) => request<void>(`/api/v1/wallets/${walletId}/transactions/${id}`, { method: "DELETE" }),
};
