import {
  Activity,
  CheckCircle2,
  Database,
  Globe,
  Layers,
  RefreshCw,
  Server,
  ShieldCheck,
} from 'lucide-react';
import { motion } from 'motion/react';
import { ErrorBanner } from '../components/ErrorBanner';
import { HealthMetricCard } from '../components/HealthMetricCard';
import { LoadingSkeleton } from '../components/LoadingSkeleton';
import { StatusBadge } from '../components/StatusBadge';
import { usePlatformConfig } from '../context/PlatformConfigContext';
import { useBackendHealth } from '../hooks/useBackendHealth';
import type { HealthDetailMode } from '../types/health';
import { formatUtcTimestamp } from '../utils/formatters';

export function SystemHealthPage() {
  const { apiBaseUrl } = usePlatformConfig();
  const {
    state,
    detailMode,
    setDetailMode,
    health,
    responseMessage,
    error,
    lastCheckedAt,
    recheck,
  } = useBackendHealth('full');

  const handleDetailChange = (mode: HealthDetailMode) => {
    setDetailMode(mode);
  };

  return (
    <div className="space-y-6">
      <motion.section
        initial={{ opacity: 0, y: 12 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ duration: 0.3 }}
        className="rounded-3xl border border-slate-200/90 bg-white p-6 shadow-card sm:p-8"
      >
        <div className="flex flex-col gap-5 lg:flex-row lg:items-center lg:justify-between">
          <div className="space-y-2">
            <div className="flex flex-wrap items-center gap-3">
              <StatusBadge state={state} />
              <span className="font-mono text-xs text-slate-500">
                GET {apiBaseUrl}/health?detail={detailMode}
              </span>
            </div>
            <h1 className="text-2xl font-bold tracking-tight text-slate-900 sm:text-3xl">
              Platform Connectivity &amp; Health Verification
            </h1>
            <p className="max-w-2xl text-sm leading-relaxed text-slate-600">
              Live Phase 1 verification console confirming real-time communication between the React
              frontend, Quarkus REST API, MySQL 8.0 database, and Flyway schema migrations.
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-3">
            <div
              role="group"
              aria-label="Health payload detail level"
              className="inline-flex rounded-xl border border-slate-200 bg-surface-muted p-1"
            >
              {(['full', 'basic'] as const).map((mode) => {
                const active = detailMode === mode;
                return (
                  <button
                    key={mode}
                    type="button"
                    onClick={() => handleDetailChange(mode)}
                    aria-pressed={active}
                    className={`rounded-lg px-3 py-1.5 text-xs font-semibold capitalize transition ${
                      active
                        ? 'bg-white text-slate-900 shadow-sm'
                        : 'text-slate-600 hover:text-slate-900'
                    }`}
                  >
                    {mode}
                  </button>
                );
              })}
            </div>

            <button
              type="button"
              onClick={() => void recheck()}
              disabled={state === 'loading'}
              className="inline-flex items-center gap-2 rounded-xl bg-brand-600 px-4 py-2.5 text-sm font-semibold text-white shadow-sm transition hover:bg-brand-700 disabled:cursor-not-allowed disabled:opacity-60 focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-brand-600"
            >
              <RefreshCw
                className={`h-4 w-4 ${state === 'loading' ? 'animate-spin' : ''}`}
                aria-hidden="true"
              />
              {state === 'loading' ? 'Checking...' : 'Recheck Connection'}
            </button>
          </div>
        </div>

        <div className="mt-5 flex flex-wrap items-center gap-x-6 gap-y-2 border-t border-slate-100 pt-4 text-xs text-slate-500">
          <span>
            Last checked: <strong className="font-medium text-slate-700">{formatUtcTimestamp(lastCheckedAt)}</strong>
          </span>
          {responseMessage ? (
            <span className="inline-flex items-center gap-1.5 text-emerald-700">
              <CheckCircle2 className="h-3.5 w-3.5" aria-hidden="true" />
              {responseMessage}
            </span>
          ) : null}
        </div>
      </motion.section>

      {state === 'loading' && <LoadingSkeleton />}

      {state === 'disconnected' && error && (
        <ErrorBanner
          error={error}
          apiBaseUrl={apiBaseUrl}
          onRetry={() => void recheck()}
        />
      )}

      {state === 'connected' && health && (
        <section aria-label="Live backend telemetry" className="space-y-6">
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <HealthMetricCard
              label="Backend Service"
              value={`${health.service} (${health.status})`}
              hint={`Version ${health.version} • Env: ${health.environment}`}
              icon={<Server className="h-5 w-5" aria-hidden="true" />}
              delay={0.02}
            />
            <HealthMetricCard
              label="MySQL Database"
              value={health.database.status}
              hint={health.database.engine}
              icon={<Database className="h-5 w-5" aria-hidden="true" />}
              delay={0.06}
            />
            <HealthMetricCard
              label="Flyway Migrations"
              value={
                health.database.schemaVersion
                  ? `Schema v${health.database.schemaVersion}`
                  : 'Basic Ping OK'
              }
              hint={
                health.database.appliedMigrations != null
                  ? `${health.database.appliedMigrations} applied migrations`
                  : 'Switch to Full detail for migration metadata'
              }
              icon={<Layers className="h-5 w-5" aria-hidden="true" />}
              delay={0.1}
            />
            <HealthMetricCard
              label="Service Region"
              value={health.serviceRegion}
              hint={`Server time: ${formatUtcTimestamp(health.timestamp)}`}
              icon={<Globe className="h-5 w-5" aria-hidden="true" />}
              delay={0.14}
            />
          </div>

          {detailMode === 'full' && (
            <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
              <div className="rounded-2xl border border-slate-200/80 bg-white p-5 shadow-card">
                <div className="flex items-center gap-2.5 text-sm font-semibold text-slate-900">
                  <ShieldCheck className="h-4 w-4 text-brand-600" aria-hidden="true" />
                  Seeded Reference Integrity
                </div>
                <dl className="mt-4 grid grid-cols-2 gap-4 text-sm">
                  <div className="rounded-xl bg-surface-canvas p-3.5">
                    <dt className="text-xs text-slate-500">Active Portal Roles</dt>
                    <dd className="mt-1 text-xl font-bold text-slate-900">
                      {health.database.activeRolesCount ?? '—'}
                    </dd>
                  </div>
                  <div className="rounded-xl bg-surface-canvas p-3.5">
                    <dt className="text-xs text-slate-500">Active Service Zones</dt>
                    <dd className="mt-1 text-xl font-bold text-slate-900">
                      {health.database.activeServiceZonesCount ?? '—'}
                    </dd>
                  </div>
                </dl>
              </div>

              <div className="rounded-2xl border border-slate-200/80 bg-white p-5 shadow-card">
                <div className="flex items-center gap-2.5 text-sm font-semibold text-slate-900">
                  <Activity className="h-4 w-4 text-brand-600" aria-hidden="true" />
                  Phase 1 Scope Boundary
                </div>
                <p className="mt-3 text-sm leading-relaxed text-slate-600">
                  Phase 1 establishes the monorepo, relational MySQL schema, Flyway migrations,
                  Quarkus REST + OpenAPI foundation, and verified React connectivity. Portal
                  authentication and ordering workflows begin in Phase 2.
                </p>
              </div>
            </div>
          )}
        </section>
      )}
    </div>
  );
}
