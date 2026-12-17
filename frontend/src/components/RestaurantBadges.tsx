import type { DietaryType, RestaurantApprovalStatus } from '../types/restaurant';

const APPROVAL_STYLES: Record<RestaurantApprovalStatus, { label: string; classes: string }> = {
  DRAFT: {
    label: 'Draft',
    classes: 'bg-slate-100 text-slate-700 border-slate-300',
  },
  PENDING_APPROVAL: {
    label: 'Pending Approval',
    classes: 'bg-amber-50 text-amber-800 border-amber-200',
  },
  APPROVED: {
    label: 'Approved',
    classes: 'bg-emerald-50 text-emerald-800 border-emerald-200',
  },
  REJECTED: {
    label: 'Rejected',
    classes: 'bg-rose-50 text-rose-800 border-rose-200',
  },
};

export function RestaurantApprovalBadge({ status }: { status: RestaurantApprovalStatus }) {
  const cfg = APPROVAL_STYLES[status];
  return (
    <span
      className={`inline-flex items-center rounded-full border px-2.5 py-0.5 text-xs font-semibold ${cfg.classes}`}
    >
      {cfg.label}
    </span>
  );
}

const DIET_STYLES: Record<DietaryType, { label: string; classes: string }> = {
  VEG: { label: 'VEG', classes: 'border-emerald-600 text-emerald-700 bg-emerald-50' },
  NON_VEG: { label: 'NON-VEG', classes: 'border-rose-600 text-rose-700 bg-rose-50' },
  VEGAN: { label: 'VEGAN', classes: 'border-teal-600 text-teal-700 bg-teal-50' },
  EGG: { label: 'EGG', classes: 'border-amber-600 text-amber-700 bg-amber-50' },
};

export function DietaryBadge({ type }: { type: DietaryType }) {
  const cfg = DIET_STYLES[type];
  return (
    <span
      className={`inline-flex items-center rounded border px-1.5 py-0.5 text-[10px] font-bold tracking-wide ${cfg.classes}`}
    >
      {cfg.label}
    </span>
  );
}
