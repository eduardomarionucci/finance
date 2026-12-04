import { BrowserRouter, Routes, Route, Navigate } from "react-router-dom";
import AuthPage from "@/pages/AuthPage";
import SingUpPage from "./pages/SingUpPage";
import DashboardPage from "./pages/DashboardPage";
import TransactionsPage from "./pages/TransactionsPage";
import CatalogPage from "./pages/CatalogPage";
import PasswordRecoveryPage from "./pages/PasswordRecoveryPage";
import ProfilePage from "./pages/ProfilePage";
import PrivateRoute from "@/components/PrivateRoute";

export function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route path="/login" element={<AuthPage />} />
        <Route path="/forgot-password" element={<PasswordRecoveryPage key="forgot" />} />
        <Route path="/reset-password" element={<PasswordRecoveryPage key="reset" reset />} />
        <Route path="/signup" element={<SingUpPage />} />
        <Route path="/sign" element={<Navigate to="/signup" replace />} />
        <Route element={<PrivateRoute />}>
        <Route path="/dashboard" element={<DashboardPage />} />
        <Route path="/profile" element={<ProfilePage />} />
        <Route path="/transactions" element={<TransactionsPage />} />
        <Route path="/wallets" element={<CatalogPage key="wallets" kind="wallets" />} />
        <Route path="/categories" element={<CatalogPage key="categories" kind="categories" />} />
        </Route>
        <Route path="/" element={<Navigate to="/dashboard" replace />} />
      </Routes>
    </BrowserRouter>
  );
}
