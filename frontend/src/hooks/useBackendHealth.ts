import { useCallback, useEffect, useState } from 'react';
import { healthService } from '../services/healthService';
import type { NormalizedApiError } from '../types/api';
import type {
  ConnectionState,
  HealthDetailMode,
  HealthStatusData,
} from '../types/health';
import { parseApiError } from '../utils/errorParser';

export interface UseBackendHealthResult {
  state: ConnectionState;
  detailMode: HealthDetailMode;
  setDetailMode: (mode: HealthDetailMode) => void;
  health: HealthStatusData | null;
  responseMessage: string | null;
  error: NormalizedApiError | null;
  lastCheckedAt: string | null;
  recheck: () => Promise<void>;
}

export function useBackendHealth(initialDetail: HealthDetailMode = 'full'): UseBackendHealthResult {
  const [detailMode, setDetailMode] = useState<HealthDetailMode>(initialDetail);
  const [state, setState] = useState<ConnectionState>('loading');
  const [health, setHealth] = useState<HealthStatusData | null>(null);
  const [responseMessage, setResponseMessage] = useState<string | null>(null);
  const [error, setError] = useState<NormalizedApiError | null>(null);
  const [lastCheckedAt, setLastCheckedAt] = useState<string | null>(null);

  const checkConnection = useCallback(async () => {
    setState('loading');
    setError(null);

    try {
      const payload = await healthService.fetchHealth(detailMode);
      const isUp = payload.success && payload.data?.status === 'UP';

      setHealth(payload.data);
      setResponseMessage(payload.message);
      setLastCheckedAt(new Date().toISOString());

      if (isUp) {
        setState('connected');
      } else {
        setState('disconnected');
        setError({
          message:
            payload.data?.database?.error ||
            payload.message ||
            'Backend reported degraded health status.',
          errorCode: 'BACKEND_DEGRADED',
          status: 503,
          isNetworkError: false,
        });
      }
    } catch (err) {
      setHealth(null);
      setResponseMessage(null);
      setLastCheckedAt(new Date().toISOString());
      setState('disconnected');
      setError(parseApiError(err));
    }
  }, [detailMode]);

  useEffect(() => {
    void checkConnection();
  }, [checkConnection]);

  return {
    state,
    detailMode,
    setDetailMode,
    health,
    responseMessage,
    error,
    lastCheckedAt,
    recheck: checkConnection,
  };
}
