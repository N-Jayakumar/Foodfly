import { BrowserRouter } from 'react-router-dom';
import { CapacitorBridge } from './components/CapacitorBridge';
import { SplashScreenOverlay } from './components/SplashScreenOverlay';
import { AuthProvider } from './context/AuthContext';
import { CartProvider } from './context/CartContext';
import { CustomerProvider } from './context/CustomerContext';
import { PlatformConfigProvider } from './context/PlatformConfigContext';
import { AppShell } from './layouts/AppShell';
import { AppRoutes } from './routes/AppRoutes';

export function App() {
  return (
    <PlatformConfigProvider>
      <AuthProvider>
        <CustomerProvider>
          <CartProvider>
            <BrowserRouter>
              <CapacitorBridge />
              <SplashScreenOverlay />
              <AppShell>
                <AppRoutes />
              </AppShell>
            </BrowserRouter>
          </CartProvider>
        </CustomerProvider>
      </AuthProvider>
    </PlatformConfigProvider>
  );
}

export default App;
