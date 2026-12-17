import { useEffect, useState } from 'react';
import { Bike, Lock, ShieldCheck } from 'lucide-react';
import { AccountStatusBadge } from '../components/AccountStatusBadge';
import { ChangePasswordCard } from '../components/ChangePasswordCard';
import { ProfileEditorCard } from '../components/ProfileEditorCard';
import { useAuth } from '../context/AuthContext';
import { profileService } from '../services/profileService';
import { parseApiError } from '../utils/errorParser';

export function DeliveryProfilePage() {
  const { user } = useAuth();
  const [gateState, setGateState] = useState<{
    unlocked: boolean;
    message: string;
  } | null>(null);

  useEffect(() => {
    let active = true;
    profileService
      .checkDeliveryAssignmentGate()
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
      <div>
        <p className="text-xs font-semibold uppercase tracking-wider text-brand-600">
          Delivery Partner Portal
        </p>
        <h1 className="text-2xl font-bold tracking-tight text-slate-900">
          Partner Profile &amp; Verification Status
        </h1>
      </div>

      <section className="rounded-3xl border border-slate-200/90 bg-white p-6 shadow-card">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-3">
            <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-brand-50 text-brand-600">
              <Bike className="h-5 w-5" aria-hidden="true" />
            </div>
            <div>
              <h2 className="text-base font-bold text-slate-900">
                {user.vehicleType || 'Vehicle'} &bull;{' '}
                <span className="font-mono text-sm">{user.vehicleNumber || '—'}</span>
              </h2>
              <p className="text-xs text-slate-500">
                Driving License: <span className="font-mono">{user.drivingLicenseNumber || '—'}</span>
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

      <ProfileEditorCard user={user} portalRole="DELIVERY_PARTNER" />
      <ChangePasswordCard />
    </div>
  );
}
