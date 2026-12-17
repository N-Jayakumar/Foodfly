import { Users } from 'lucide-react';
import { Link } from 'react-router-dom';
import { ChangePasswordCard } from '../components/ChangePasswordCard';
import { ProfileEditorCard } from '../components/ProfileEditorCard';
import { useAuth } from '../context/AuthContext';

export function AdminProfilePage() {
  const { user } = useAuth();
  if (!user) return null;

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <p className="text-xs font-semibold uppercase tracking-wider text-brand-600">
            Admin Portal
          </p>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">Administrator Profile</h1>
        </div>
        <Link
          to="/admin/users"
          className="inline-flex items-center gap-2 rounded-xl border border-slate-200 bg-white px-4 py-2 text-sm font-semibold text-slate-800 shadow-sm transition hover:bg-slate-50"
        >
          <Users className="h-4 w-4 text-brand-600" aria-hidden="true" />
          Open User Governance
        </Link>
      </div>

      <ProfileEditorCard user={user} portalRole="ADMIN" />
      <ChangePasswordCard />
    </div>
  );
}
