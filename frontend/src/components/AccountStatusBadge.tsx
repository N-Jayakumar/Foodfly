import type { UserStatus } from '../types/auth';

const STATUS_STYLES: Record<UserStatus, { label: string; classes: string }> = {
  ACTIVE: {
    label: 'Active',
    classes: 'bg-emerald-50 text-emerald-800 border-emerald-200',
  },
  PENDING_APPROVAL: {
    label: 'Pending Approval',
    classes: 'bg-amber-50 text-amber-800 border-amber-200',
  },
  PENDING_VERIFICATION: {
    label: 'Pending Verification',
    classes: 'bg-amber-50 text-amber-800 border-amber-200',
  },
  REJECTED: {
    label: 'Rejected',
    classes: 'bg-rose-50 text-rose-800 border-rose-200',
  },
  SUSPENDED: {
    label: 'Suspended',
    classes: 'bg-rose-50 text-rose-800 border-rose-200',
  },
  DEACTIVATED: {
    label: 'Deactivated',
    classes: 'bg-slate-100 text-slate-700 border-slate-300',
  },
};

export function AccountStatusBadge({ status }: { status: UserStatus }) {
  const cfg = STATUS_STYLES[status] ?? STATUS_STYLES.PENDING_VERIFICATION;
  return (
    <span
      className={`inline-flex items-center rounded-full border px-2.5 py-0.5 text-xs font-semibold ${cfg.classes}`}
    >
      {cfg.label}
    </span>
  );
}
