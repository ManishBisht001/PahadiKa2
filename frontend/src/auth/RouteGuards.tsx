import { Navigate, useLocation } from 'react-router';
import type { ReactNode } from 'react';
import { useAuth } from './AuthContext';
import StatePanel from '../components/ui/StatePanel';

export function RequireAuth({ children }: { children: ReactNode }) {
  const { user, ready } = useAuth();
  const location = useLocation();
  if (!ready) return <StatePanel kind="loading" title="Checking your session" detail="Your PahadiKa account is being checked." />;
  if (!user) return <Navigate to={`/login?returnTo=${encodeURIComponent(location.pathname)}`} replace />;
  return children;
}

export function RequireAdmin({ children }: { children: ReactNode }) {
  const { user, ready } = useAuth();
  if (!ready) return <StatePanel kind="loading" title="Checking your session" detail="Your PahadiKa account is being checked." />;
  if (!user) return <Navigate to="/login?returnTo=%2Fadmin" replace />;
  if (!user.roles.some((role) => ['ADMIN', 'MODERATOR', 'SUPER_ADMIN'].includes(role))) return <Navigate to="/" replace />;
  return children;
}
