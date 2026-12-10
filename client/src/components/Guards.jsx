import { Navigate, Outlet, useLocation } from 'react-router';
import { useAuth } from '../auth/AuthContext';
import { Loading } from './Feedback';

export function RequireAuth() {
  const { user, ready } = useAuth();
  const location = useLocation();
  if (!ready) return <Loading text="Verificando sesión…" />;
  if (!user) return <Navigate to="/login" replace state={{ from: location.pathname + location.search }} />;
  return <Outlet />;
}

/** Solo oculta pantallas; los permisos reales se validan en el backend. */
export function RequireRole({ moderate, admin }) {
  const { isAdmin, canModerate } = useAuth();
  const ok = admin ? isAdmin : moderate ? canModerate : true;
  return ok ? <Outlet /> : <Navigate to="/" replace />;
}
