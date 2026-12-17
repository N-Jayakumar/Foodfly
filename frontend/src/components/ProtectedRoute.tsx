import type { ReactNode } from 'react';
import { Navigate, useLocation } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import type { RoleCode } from '../types/auth';

interface ProtectedRouteProps {
  allowedRoles: RoleCode[];
  children: ReactNode;
}

export function ProtectedRoute({ allowedRoles, children }: ProtectedRouteProps) {
  const { user, isAuthenticated, isHydrating } = useAuth();
  const location = useLocation();

  if (isHydrating) {
    return (
      <div className="flex min-h-[40vh] items-center justify-center">
        <div className="h-8 w-8 animate-spin rounded-full border-4 border-brand-200 border-t-brand-600" />
      </div>
    );
  }

  if (!isAuthenticated || !user) {
    return <Navigate to="/login" state={{ from: location.pathname }} replace />;
  }

  const hasAuthorizedRole = allowedRoles.some((role) => user.roles.includes(role));
  if (!hasAuthorizedRole) {
    return (
      <Navigate
        to="/access-denied"
        state={{ attemptedPath: location.pathname, userRoles: user.roles }}
        replace
      />
    );
  }

  return <>{children}</>;
}
