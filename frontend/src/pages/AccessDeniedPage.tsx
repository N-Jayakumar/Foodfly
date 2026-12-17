import { ShieldAlert } from 'lucide-react';
import { Link, useLocation } from 'react-router-dom';
import { getDefaultRouteForRoles, useAuth } from '../context/AuthContext';

export function AccessDeniedPage() {
  const { user, isAuthenticated } = useAuth();
  const location = useLocation();
  const state = (location.state as { attemptedPath?: string } | null) || null;
  const fallbackRoute = isAuthenticated && user ? getDefaultRouteForRoles(user.roles) : '/login';

  return (
    <div
      role="alert"
      className="mx-auto max-w-lg rounded-3xl border border-rose-200 bg-white p-8 text-center shadow-card"
    >
      <div className="mx-auto flex h-12 w-12 items-center justify-center rounded-2xl bg-rose-100 text-rose-600">
        <ShieldAlert className="h-6 w-6" aria-hidden="true" />
      </div>
      <p className="mt-4 font-mono text-xs font-semibold uppercase tracking-widest text-rose-600">
        403 &bull; Access Denied
      </p>
      <h1 className="mt-2 text-2xl font-bold text-slate-900">Portal Access Restricted</h1>
      <p className="mt-2 text-sm text-slate-600">
        Your account does not have permission to view{' '}
        <span className="font-mono text-slate-800">{state?.attemptedPath || 'this route'}</span>.
      </p>
      <Link
        to={fallbackRoute}
        className="mt-6 inline-flex items-center justify-center rounded-xl bg-brand-600 px-5 py-2.5 text-sm font-semibold text-white transition hover:bg-brand-700"
      >
        {isAuthenticated ? 'Go to My Portal' : 'Sign In'}
      </Link>
    </div>
  );
}
