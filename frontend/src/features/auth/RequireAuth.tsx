import { Navigate, Outlet, useLocation } from 'react-router-dom';
import { FullPageLoader } from '../../shared/ui/FullPageLoader';
import { useAuth } from './AuthContext';

export function RequireAuth() {
  const { status } = useAuth();
  const location = useLocation();

  if (status === 'loading') {
    return <FullPageLoader label="Проверяем сессию…" />;
  }

  if (status !== 'authenticated') {
    return <Navigate to="/login" replace state={{ from: location.pathname }} />;
  }

  return <Outlet />;
}
