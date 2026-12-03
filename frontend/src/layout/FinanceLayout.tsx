import { useEffect, useState } from "react";
import type { ReactNode } from "react";
import { NavLink, useNavigate } from "react-router-dom";
import { ArrowLeftRight, Home, LogIn, LogOut, UserRound, Wallet, Tags } from "lucide-react";
import { connectLiveUpdates, getCurrentUser, hasSession, logout } from "@/lib/api";
import type { User } from "@/lib/api";
import { Button } from "@/components/ui/button";
import { Sidebar, SidebarContent, SidebarHeader, SidebarInset, SidebarMenu, SidebarMenuButton, SidebarMenuItem, SidebarProvider, SidebarTrigger } from "@/components/ui/sidebar";

export default function FinanceLayout({ children }: { children: ReactNode }) {
  const navigate = useNavigate();
  const [user, setUser] = useState<User | null | undefined>(undefined);

  useEffect(() => connectLiveUpdates(() => window.dispatchEvent(new Event("finance:data-changed"))), []);

  useEffect(() => {
    if (!hasSession()) return;
    let active = true;
    const refresh = () => getCurrentUser()
      .then(currentUser => { if (active) setUser(currentUser); })
      .catch(() => { if (active) setUser(null); });
    void refresh();
    window.addEventListener("finance:profile-updated", refresh);
    return () => { active = false; window.removeEventListener("finance:profile-updated", refresh); };
  }, []);

  function signOut() {
    logout();
    setUser(null);
    navigate("/login", { replace: true });
  }

  return <SidebarProvider><div className="flex min-h-screen w-full bg-slate-50 text-slate-900">
    <Sidebar className="border-r border-slate-200 bg-white">
      <SidebarHeader className="border-b border-slate-200 p-5">
        <div className="flex items-center gap-3"><span className="flex size-10 items-center justify-center rounded-xl bg-blue-600 font-bold text-white">F</span><div><p className="font-semibold">Finance</p><p className="text-xs text-slate-500">Seu controle financeiro</p></div></div>
      </SidebarHeader>
      <SidebarContent className="p-3"><SidebarMenu>
        {[{ to: "/dashboard", label: "Dashboard", icon: Home }, { to: "/transactions", label: "Transações", icon: ArrowLeftRight }, { to: "/wallets", label: "Carteiras", icon: Wallet }, { to: "/categories", label: "Categorias", icon: Tags }].map(({ to, label, icon: Icon }) =>
          <SidebarMenuItem key={to}><NavLink to={to}>{({ isActive }) => <SidebarMenuButton asChild isActive={isActive}><span><Icon /><span>{label}</span></span></SidebarMenuButton>}</NavLink></SidebarMenuItem>)}
      </SidebarMenu></SidebarContent>
    </Sidebar>
    <SidebarInset className="min-w-0 flex-1 bg-slate-50">
      <header className="flex h-16 items-center justify-between gap-3 border-b border-slate-200 bg-white px-4 sm:px-6">
        <div className="flex items-center gap-3"><SidebarTrigger /></div>
        {hasSession() ? (
          <div className="flex min-w-0 items-center gap-3">
            <NavLink to="/profile" className="flex min-w-0 items-center gap-2 text-sm text-slate-700 hover:text-blue-600" aria-live="polite">
              <UserRound className="size-4 shrink-0" aria-hidden="true" />
              <span className="max-w-40 truncate sm:max-w-64" title={user?.name}>
                {user === undefined ? "Carregando conta…" : user?.name ?? "Minha conta"}
              </span>
            </NavLink>
            <Button variant="ghost" onClick={signOut} className="rounded-lg text-slate-600">
              <LogOut className="size-4" aria-hidden="true" />Sair
            </Button>
          </div>
        ) : (
          <NavLink to="/login" className="flex items-center gap-2 text-sm text-slate-600"><LogIn className="size-4" />Acessar conta</NavLink>
        )}
      </header>
      {children}
    </SidebarInset>  </div></SidebarProvider>;
}
