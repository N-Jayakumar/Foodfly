import { useEffect, useState } from 'react';
import { Capacitor } from '@capacitor/core';
import { motion } from 'motion/react';
import { FoodFlyLogo } from './FoodFlyLogo';

const SPLASH_SEEN_KEY = 'foodfly_splash_seen';
const SPLASH_DURATION_MS = 5000;

function hasSeenSplashThisSession(): boolean {
  try {
    return window.sessionStorage.getItem(SPLASH_SEEN_KEY) === '1';
  } catch {
    return true;
  }
}

function markSplashSeen(): void {
  try {
    window.sessionStorage.setItem(SPLASH_SEEN_KEY, '1');
  } catch {
    // ignore storage errors so user is never stuck
  }
}

export function SplashScreenOverlay({
  durationMs = SPLASH_DURATION_MS,
}: {
  durationMs?: number;
}) {
  const isTestMode = import.meta.env.MODE === 'test';
  const isNative = Capacitor.isNativePlatform();
  const [visible, setVisible] = useState<boolean>(
    () => !isTestMode && !isNative && !hasSeenSplashThisSession()
  );

  useEffect(() => {
    if (!visible) {
      return;
    }
    const timer = window.setTimeout(() => {
      markSplashSeen();
      setVisible(false);
    }, durationMs);
    return () => window.clearTimeout(timer);
  }, [visible, durationMs]);

  if (!visible) {
    return null;
  }

  const handleDismiss = () => {
    markSplashSeen();
    setVisible(false);
  };

  return (
    <div
      role="status"
      aria-label="Welcome to FoodFly"
      className="fixed inset-0 z-50 flex flex-col items-center justify-center bg-gradient-to-br from-orange-500 via-brand-600 to-red-600 px-6 text-white"
    >
      <motion.div
        initial={{ opacity: 0, scale: 0.85, y: 12 }}
        animate={{ opacity: 1, scale: 1, y: 0 }}
        transition={{ duration: 0.65, ease: 'easeOut' }}
        className="flex flex-col items-center text-center"
      >
        <div className="rounded-3xl bg-white/95 p-3 shadow-2xl ring-4 ring-white/25">
          <FoodFlyLogo alt="FoodFly logo" size="lg" className="shadow-none" />
        </div>
        <h1 className="mt-5 text-4xl font-extrabold tracking-tight text-white sm:text-5xl">
          FoodFly
        </h1>
        <p className="mt-2 text-sm font-medium text-orange-100 sm:text-base">
          Fresh food from Chennai&apos;s finest kitchens
        </p>

        <div className="mt-8 h-1.5 w-48 overflow-hidden rounded-full bg-white/25">
          <motion.div
            initial={{ width: '0%' }}
            animate={{ width: '100%' }}
            transition={{ duration: durationMs / 1000, ease: 'linear' }}
            className="h-full rounded-full bg-white"
          />
        </div>

        <button
          type="button"
          onClick={handleDismiss}
          className="mt-6 rounded-full border border-white/35 bg-white/10 px-4 py-1.5 text-xs font-semibold text-white backdrop-blur-sm transition hover:bg-white/20"
        >
          Continue to Home
        </button>
      </motion.div>
    </div>
  );
}
