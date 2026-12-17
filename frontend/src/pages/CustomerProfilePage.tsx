import { useEffect, useState } from 'react';
import { Award, LifeBuoy, LogOut, MapPin } from 'lucide-react';
import { Link, useNavigate } from 'react-router-dom';
import { ChangePasswordCard } from '../components/ChangePasswordCard';
import { ProfileEditorCard } from '../components/ProfileEditorCard';
import { useAuth } from '../context/AuthContext';
import { loyaltyService, type CustomerRewardsSummary } from '../services/loyaltyService';
import { formatInr } from '../utils/formatters';

export function CustomerProfilePage() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const [rewards, setRewards] = useState<CustomerRewardsSummary | null>(null);

  useEffect(() => {
    if (!user?.id) return;
    loyaltyService
      .getCustomerRewards?.()
      ?.then((res) => {
        if (res.success && res.data) {
          setRewards(res.data);
        }
      })
      .catch(() => {
        // Non-blocking rewards preview
      });
  }, [user?.id]);

  if (!user) return null;

  return (
    <div className="space-y-6 pb-24 sm:pb-8">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <p className="text-xs font-semibold uppercase tracking-wider text-brand-600">
            Customer Portal
          </p>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">My Profile</h1>
        </div>
        <div className="flex flex-wrap gap-2">
          <Link
            to="/customer/rewards"
            className="inline-flex items-center gap-2 rounded-xl border border-amber-200 bg-amber-50 px-4 py-2 text-sm font-semibold text-amber-800 shadow-sm transition hover:bg-amber-100"
          >
            <Award className="h-4 w-4 text-amber-600" aria-hidden="true" />
            <span>
              Loyalty &amp; Rewards
              {rewards ? ` (${rewards.pointsBalance} pts · ${rewards.tier})` : ''}
            </span>
          </Link>
          <Link
            to="/customer/addresses"
            className="inline-flex items-center gap-2 rounded-xl border border-slate-200 bg-white px-4 py-2 text-sm font-semibold text-slate-800 shadow-sm transition hover:bg-slate-50"
          >
            <MapPin className="h-4 w-4 text-brand-600" aria-hidden="true" />
            Manage Delivery Addresses
          </Link>
          <Link
            to="/customer/support"
            className="inline-flex items-center gap-2 rounded-xl border border-slate-200 bg-white px-4 py-2 text-sm font-semibold text-slate-800 shadow-sm transition hover:bg-slate-50"
          >
            <LifeBuoy className="h-4 w-4 text-brand-600" aria-hidden="true" />
            Help &amp; Support
          </Link>
          <button
            type="button"
            onClick={() => {
              void logout().finally(() => navigate('/login'));
            }}
            className="inline-flex items-center gap-2 rounded-xl border border-rose-200 bg-rose-50 px-4 py-2 text-sm font-semibold text-rose-700 shadow-sm transition hover:bg-rose-100"
          >
            <LogOut className="h-4 w-4" aria-hidden="true" />
            Logout
          </button>
        </div>
      </div>

      {rewards ? (
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-brand-200 bg-gradient-to-r from-brand-50 to-amber-50 px-4 py-3 text-xs">
          <div className="flex items-center gap-2.5">
            <Award className="h-5 w-5 text-brand-600" aria-hidden="true" />
            <div>
              <p className="font-bold text-slate-900">
                {rewards.pointsBalance} Reward Points ({rewards.tier})
              </p>
              <p className="text-slate-600">
                Worth {formatInr(rewards.pointsValueInr)} at checkout
              </p>
            </div>
          </div>
          <Link
            to="/customer/rewards"
            className="rounded-xl bg-brand-600 px-3 py-1.5 font-semibold text-white hover:bg-brand-700"
          >
            View Rewards
          </Link>
        </div>
      ) : null}

      <ProfileEditorCard user={user} portalRole="CUSTOMER" />
      <ChangePasswordCard />
    </div>
  );
}
