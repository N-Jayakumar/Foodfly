import { motion } from 'motion/react';
import type { ConnectionState } from '../types/health';

interface StatusBadgeProps {
  state: ConnectionState;
}

const STATE_CONFIG: Record<
  ConnectionState,
  { label: string; containerClass: string; dotClass: string }
> = {
  loading: {
    label: 'Checking Backend',
    containerClass: 'bg-amber-50 text-amber-800 border-amber-200',
    dotClass: 'bg-amber-500',
  },
  connected: {
    label: 'Connected',
    containerClass: 'bg-emerald-50 text-emerald-800 border-emerald-200',
    dotClass: 'bg-emerald-500',
  },
  disconnected: {
    label: 'Disconnected',
    containerClass: 'bg-rose-50 text-rose-800 border-rose-200',
    dotClass: 'bg-rose-500',
  },
};

export function StatusBadge({ state }: StatusBadgeProps) {
  const cfg = STATE_CONFIG[state];

  return (
    <span
      role="status"
      aria-live="polite"
      className={`inline-flex items-center gap-2 rounded-full border px-3 py-1 text-xs font-semibold tracking-wide ${cfg.containerClass}`}
    >
      <motion.span
        aria-hidden="true"
        className={`h-2 w-2 rounded-full ${cfg.dotClass}`}
        animate={state === 'loading' ? { scale: [1, 1.35, 1], opacity: [0.6, 1, 0.6] } : { scale: 1 }}
        transition={state === 'loading' ? { repeat: Infinity, duration: 1.2 } : { duration: 0.2 }}
      />
      {cfg.label}
    </span>
  );
}
