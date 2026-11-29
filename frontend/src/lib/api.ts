const API_URL = import.meta.env.VITE_API_URL ?? "http://localhost:8081";
const AUTH_STORAGE_KEY = "finance.jwt";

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
type AuthResponse = { token: string; user: User };

function saveToken(token: string) {
  localStorage.setItem(AUTH_STORAGE_KEY, token);
}

export async function register(name: string, email: string, password: string) {
  const response = await request<AuthResponse>("/api/v1/auth/register", {
    method: "POST",
    body: JSON.stringify({ name, email, password }),
  });
  saveToken(response.token);
  return response.user;
}

export async function login(email: string, password: string) {
  const response = await request<AuthResponse>("/api/v1/auth/login", {
    method: "POST",
    body: JSON.stringify({ email, password }),
  });
  saveToken(response.token);
  return response.user;
}

export function getCurrentUser() {
  return request<User>("/api/v1/users/me");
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
}

export function hasSession() { return Boolean(localStorage.getItem(AUTH_STORAGE_KEY)); }

export type TransactionType = "RECEITA" | "DESPESA";
export type Wallet = { id: number; name: string; editable: boolean; description: string | null; owned: boolean };
export type Category = { id: number; name: string; type: TransactionType; owned: boolean };
export type TransactionInput = {
  description: string; amount: number; type: TransactionType; date: string;
  walletId: number; categoryId: number; completed: boolean;
};
export type Transaction = Omit<TransactionInput, "categoryId"> & {
  id: number; categoryId: number | null; walletName: string; categoryName: string; editable: boolean;
};
export const financeApi = {
  transactions: () => request<Transaction[]>("/api/v1/transactions"),
  wallets: () => request<Wallet[]>("/api/v1/wallets"),
  categories: () => request<Category[]>("/api/v1/categories"),
  createWallet: (name: string, description = "") => request<Wallet>("/api/v1/wallets", { method: "POST", body: JSON.stringify({ name, description }) }),
  updateWallet: (id: number, name: string, description: string) => request<Wallet>(`/api/v1/wallets/${id}`, { method: "PUT", body: JSON.stringify({ name, description }) }),
  deleteWallet: (id: number) => request<void>(`/api/v1/wallets/${id}`, { method: "DELETE" }),
  updateCategory: (id: number, name: string, type: TransactionType) => request<Category>(`/api/v1/categories/${id}`, { method: "PUT", body: JSON.stringify({ name, type }) }),
  deleteCategory: (id: number) => request<void>(`/api/v1/categories/${id}`, { method: "DELETE" }),
  createCategory: (name: string, type: TransactionType) => request<Category>("/api/v1/categories", { method: "POST", body: JSON.stringify({ name, type }) }),
  save: (data: TransactionInput, id?: number) => request<Transaction>(`/api/v1/transactions${id ? `/${id}` : ""}`, { method: id ? "PUT" : "POST", body: JSON.stringify(data) }),
  delete: (id: number) => request<void>(`/api/v1/transactions/${id}`, { method: "DELETE" }),
};
