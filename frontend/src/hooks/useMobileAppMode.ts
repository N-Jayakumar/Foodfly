import { useEffect, useState } from 'react';
import { Capacitor } from '@capacitor/core';

export function useMobileAppMode(): boolean {
  const getMatch = () => {
    if (Capacitor.isNativePlatform()) return true;
    if (typeof window === 'undefined' || typeof window.matchMedia !== 'function') {
      return false;
    }
    return window.matchMedia('(max-width: 767px)').matches;
  };

  const [isMobileApp, setIsMobileApp] = useState<boolean>(getMatch);

  useEffect(() => {
    if (Capacitor.isNativePlatform()) {
      setIsMobileApp(true);
      return;
    }
    if (typeof window === 'undefined' || typeof window.matchMedia !== 'function') {
      return;
    }
    const mq = window.matchMedia('(max-width: 767px)');
    const onChange = () => setIsMobileApp(mq.matches);
    onChange();
    mq.addEventListener?.('change', onChange);
    return () => mq.removeEventListener?.('change', onChange);
  }, []);

  return isMobileApp;
}
