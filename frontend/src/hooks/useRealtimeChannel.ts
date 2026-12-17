import { useEffect, useRef, useState } from 'react';
import { API_BASE_URL } from '../services/httpClient';
import type { RealtimeEventMessage } from '../types/phase9';
import { loadStoredSession } from '../utils/sessionStorage';

export type ConnectionStatus = 'CONNECTED' | 'CONNECTING' | 'FALLBACK_POLLING' | 'DISCONNECTED';

export function useRealtimeChannel(
  channel: string | null,
  onEvent: (evt: RealtimeEventMessage) => void,
  onFallbackPoll?: () => void
): ConnectionStatus {
  const [status, setStatus] = useState<ConnectionStatus>('DISCONNECTED');
  const onEventRef = useRef(onEvent);
  const onPollRef = useRef(onFallbackPoll);
  onEventRef.current = onEvent;
  onPollRef.current = onFallbackPoll;

  useEffect(() => {
    const session = loadStoredSession();
    if (!channel || !session?.accessToken) {
      setStatus('DISCONNECTED');
      return;
    }

    let closedByCleanup = false;
    let pollTimer: number | null = null;
    let pingTimer: number | null = null;
    let ws: WebSocket | null = null;

    const startPollingFallback = () => {
      setStatus('FALLBACK_POLLING');
      if (pollTimer === null && onPollRef.current) {
        pollTimer = window.setInterval(() => {
          onPollRef.current?.();
        }, 12000);
      }
    };

    if (typeof WebSocket === 'undefined') {
      startPollingFallback();
      return () => {
        closedByCleanup = true;
        if (pollTimer !== null) window.clearInterval(pollTimer);
      };
    }

    try {
      const baseOrigin = API_BASE_URL.replace(/\/api\/v1\/?$/, '');
      const wsOrigin = baseOrigin.replace(/^http/i, 'ws');
      const wsUrl = `${wsOrigin}/ws/realtime?token=${encodeURIComponent(session.accessToken)}`;
      setStatus('CONNECTING');
      ws = new WebSocket(wsUrl);

      ws.onopen = () => {
        if (closedByCleanup) return;
        setStatus('CONNECTED');
        ws?.send(JSON.stringify({ action: 'SUBSCRIBE', channel }));
        pingTimer = window.setInterval(() => {
          if (ws?.readyState === WebSocket.OPEN) {
            ws.send(JSON.stringify({ action: 'PING' }));
          }
        }, 25000);
      };

      ws.onmessage = (msg) => {
        try {
          const parsed = JSON.parse(msg.data as string) as RealtimeEventMessage;
          if (parsed.eventType && parsed.eventType !== 'PONG') {
            onEventRef.current(parsed);
          }
        } catch {
          // Ignore malformed frame
        }
      };

      ws.onerror = () => {
        if (!closedByCleanup) {
          startPollingFallback();
        }
      };

      ws.onclose = () => {
        if (pingTimer !== null) {
          window.clearInterval(pingTimer);
          pingTimer = null;
        }
        if (!closedByCleanup) {
          startPollingFallback();
        }
      };
    } catch {
      startPollingFallback();
    }

    return () => {
      closedByCleanup = true;
      if (pollTimer !== null) window.clearInterval(pollTimer);
      if (pingTimer !== null) window.clearInterval(pingTimer);
      if (ws && ws.readyState === WebSocket.OPEN) {
        ws.close();
      }
    };
  }, [channel]);

  return status;
}
