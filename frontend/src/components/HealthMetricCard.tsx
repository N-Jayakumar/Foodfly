import type { ReactNode } from 'react';
import { motion } from 'motion/react';

interface HealthMetricCardProps {
  label: string;
  value: string;
  hint?: string;
  icon: ReactNode;
  delay?: number;
}

export function HealthMetricCard({
  label,
  value,
  hint,
  icon,
  delay = 0,
}: HealthMetricCardProps) {
  return (
    <motion.div
      initial={{ opacity: 0, y: 10 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.28, delay }}
      className="rounded-2xl border border-slate-200/80 bg-surface-card p-5 shadow-card"
    >
      <div className="flex items-start justify-between gap-3">
        <div>
          <p className="text-xs font-semibold uppercase tracking-wider text-slate-500">
            {label}
          </p>
          <p className="mt-2 text-lg font-semibold text-slate-900 break-words">
            {value}
          </p>
          {hint ? <p className="mt-1 text-xs text-slate-500">{hint}</p> : null}
        </div>
        <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-brand-50 text-brand-600">
          {icon}
        </div>
      </div>
    </motion.div>
  );
}
