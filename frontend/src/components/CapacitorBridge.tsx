import { useEffect } from 'react';
import { App as CapacitorApp } from '@capacitor/app';
import { Capacitor } from '@capacitor/core';
import { SplashScreen } from '@capacitor/splash-screen';
import { StatusBar, Style } from '@capacitor/status-bar';
import { useLocation, useNavigate } from 'react-router-dom';

const ROOT_ROUTES = new Set(['/', '/home', '/login']);
const NATIVE_SPLASH_MS = 3500;
let initialSplashHandled = false;

export function CapacitorBridge() {
  const navigate = useNavigate();
  const location = useLocation();

  useEffect(() => {
    if (!Capacitor.isNativePlatform()) {
      return;
    }

    void StatusBar.setStyle({ style: Style.Dark }).catch(() => undefined);
    void StatusBar.setBackgroundColor({ color: '#FFFFFF' }).catch(() => undefined);

    if (initialSplashHandled) {
      return;
    }
    initialSplashHandled = true;

    const timer = window.setTimeout(() => {
      void SplashScreen.hide({ fadeOutDuration: 400 }).catch(() => undefined);
    }, NATIVE_SPLASH_MS);

    return () => window.clearTimeout(timer);
  }, []);

  useEffect(() => {
    if (!Capacitor.isNativePlatform()) {
      return;
    }

    const listenerPromise = CapacitorApp.addListener('backButton', ({ canGoBack }) => {
      if (canGoBack && !ROOT_ROUTES.has(location.pathname)) {
        navigate(-1);
        return;
      }
      void CapacitorApp.minimizeApp();
    });

    return () => {
      void listenerPromise.then((handle) => handle.remove());
    };
  }, [location.pathname, navigate]);

  return null;
}
