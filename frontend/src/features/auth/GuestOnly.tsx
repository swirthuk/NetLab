import { Navigate, Outlet, useLocation } from 'react-router-dom';
import { readRedirectTarget } from '../../shared/lib/redirect';
import { FullPageLoader } from '../../shared/ui/FullPageLoader';
import { useAuth } from './AuthContext';

export function GuestOnly() {
  const { status } = useAuth();
  const location = useLocation();

  if (status === 'loading') {
    return <FullPageLoader label="Проверяем сессию…" />;
  }

  if (status === 'authenticated') {
    return <Navigate to={readRedirectTarget(location.state)} replace />;
  }

  return <Outlet />;
}
