import { AlertTriangle, RefreshCw } from 'lucide-react';
import type { NormalizedApiError } from '../types/api';

interface ErrorBannerProps {
  error: NormalizedApiError;
  apiBaseUrl: string;
  onRetry: () => void;
}

export function ErrorBanner({ error, apiBaseUrl, onRetry }: ErrorBannerProps) {
  return (
    <div
      role="alert"
      className="rounded-2xl border border-rose-200 bg-rose-50/90 p-5 text-rose-950"
    >
      <div className="flex flex-col gap-4 sm:flex-row sm:items-start sm:justify-between">
        <div className="flex items-start gap-3">
          <div className="mt-0.5 flex h-9 w-9 shrink-0 items-center justify-center rounded-xl bg-rose-100 text-rose-600">
            <AlertTriangle className="h-5 w-5" aria-hidden="true" />
          </div>
          <div>
            <div className="flex flex-wrap items-center gap-2">
              <h2 className="text-sm font-semibold text-rose-950">
                Backend Connection Unavailable
              </h2>
              <span className="rounded-md bg-rose-100 px-2 py-0.5 font-mono text-xs font-medium text-rose-800">
                {error.errorCode}
              </span>
              {error.status !== null ? (
                <span className="rounded-md bg-rose-100 px-2 py-0.5 font-mono text-xs font-medium text-rose-800">
                  HTTP {error.status}
                </span>
              ) : null}
            </div>
            <p className="mt-1.5 text-sm text-rose-800">{error.message}</p>
            <p className="mt-2 font-mono text-xs text-rose-700">
              Target endpoint: {apiBaseUrl}/health
            </p>
          </div>
        </div>

        <button
          type="button"
          onClick={onRetry}
          className="inline-flex shrink-0 items-center justify-center gap-2 rounded-xl bg-rose-600 px-4 py-2 text-sm font-semibold text-white transition hover:bg-rose-700 focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-rose-600"
        >
          <RefreshCw className="h-4 w-4" aria-hidden="true" />
          Retry Check
        </button>
      </div>
    </div>
  );
}
