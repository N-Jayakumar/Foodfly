import { useEffect, useState } from 'react';
import { LayoutDashboard, Lock, ShieldCheck, Store } from 'lucide-react';
import { Link } from 'react-router-dom';
import { AccountStatusBadge } from '../components/AccountStatusBadge';
import { ChangePasswordCard } from '../components/ChangePasswordCard';
import { ProfileEditorCard } from '../components/ProfileEditorCard';
import { useAuth } from '../context/AuthContext';
import { profileService } from '../services/profileService';
import { parseApiError } from '../utils/errorParser';

export function RestaurantProfilePage() {
  const { user } = useAuth();
  const [gateState, setGateState] = useState<{
    unlocked: boolean;
    message: string;
  } | null>(null);

  useEffect(() => {
    let active = true;
    profileService
      .checkRestaurantOperationalGate()
      .then((res) => {
        if (active) {
          setGateState({ unlocked: true, message: res.message });
        }
      })
      .catch((err) => {
        if (active) {
          setGateState({ unlocked: false, message: parseApiError(err).message });
        }
      });
    return () => {
      active = false;
    };
  }, [user?.status]);

  if (!user) return null;

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <p className="text-xs font-semibold uppercase tracking-wider text-brand-600">
            Restaurant Owner Portal
          </p>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">
            Owner Profile &amp; Onboarding Status
          </h1>
        </div>
        {user.status === 'ACTIVE' ? (
          <Link
            to="/restaurant/dashboard"
            className="inline-flex items-center gap-2 rounded-xl bg-brand-600 px-4 py-2 text-sm font-semibold text-white shadow-sm hover:bg-brand-700"
          >
            <LayoutDashboard className="h-4 w-4" aria-hidden="true" />
            Open Restaurant Dashboard
          </Link>
        ) : null}
      </div>

      <section className="rounded-3xl border border-slate-200/90 bg-white p-6 shadow-card">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-3">
            <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-brand-50 text-brand-600">
              <Store className="h-5 w-5" aria-hidden="true" />
            </div>
            <div>
              <h2 className="text-base font-bold text-slate-900">
                {user.businessName || 'Restaurant Onboarding'}
              </h2>
              <p className="text-xs text-slate-500">
                FSSAI: <span className="font-mono">{user.fssaiLicenseNumber || '—'}</span>
              </p>
            </div>
          </div>
          <AccountStatusBadge status={user.status} />
        </div>

        {user.onboardingNotes ? (
          <p className="mt-3 rounded-xl bg-surface-canvas px-4 py-2.5 text-xs text-slate-700">
            Admin Review Note: {user.onboardingNotes}
          </p>
        ) : null}

        {gateState ? (
          <div
            className={`mt-4 flex items-center gap-2.5 rounded-2xl border px-4 py-3 text-xs font-medium ${
              gateState.unlocked
                ? 'border-emerald-200 bg-emerald-50 text-emerald-900'
                : 'border-amber-200 bg-amber-50 text-amber-900'
            }`}
          >
            {gateState.unlocked ? (
              <ShieldCheck className="h-4 w-4 shrink-0 text-emerald-600" aria-hidden="true" />
            ) : (
              <Lock className="h-4 w-4 shrink-0 text-amber-600" aria-hidden="true" />
            )}
            <span>{gateState.message}</span>
          </div>
        ) : null}
      </section>

      <ProfileEditorCard user={user} portalRole="RESTAURANT_OWNER" />
      <ChangePasswordCard />
    </div>
  );
}
