import { useSyncExternalStore } from "react";
import { Navigate, Outlet } from "react-router-dom";
import { hasSession, subscribeSession } from "@/lib/api";

export default function PrivateRoute() {
  const authenticated = useSyncExternalStore(subscribeSession, hasSession, () => false);
  return authenticated ? <Outlet /> : <Navigate to="/login" replace />;
}
