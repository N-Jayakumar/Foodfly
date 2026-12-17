import type { ReactNode } from 'react';
import { Link } from 'react-router-dom';
import { FoodFlyLogo } from '../components/FoodFlyLogo';
import { MobileBottomNav } from '../components/MobileBottomNav';
import { Navbar } from '../components/Navbar';
import { useAuth } from '../context/AuthContext';
import { usePlatformConfig } from '../context/PlatformConfigContext';

interface AppShellProps {
  children: ReactNode;
}

export function AppShell({ children }: AppShellProps) {
  const { appName, defaultCity } = usePlatformConfig();
  const { user, isAuthenticated } = useAuth();

  const roles = user?.roles ?? [];
  const isAdmin = isAuthenticated && roles.includes('ADMIN');
  const isOwner = isAuthenticated && roles.includes('RESTAURANT_OWNER');
  const isDelivery = isAuthenticated && roles.includes('DELIVERY_PARTNER');
  const showCustomerBottomNav = !isAdmin && !isOwner && !isDelivery;

  return (
    <div className="min-h-screen flex flex-col bg-surface-canvas text-slate-900 overflow-x-hidden">
      <Navbar />

      <main
        className={`mx-auto w-full max-w-7xl flex-1 px-3.5 py-5 sm:px-6 sm:py-8 lg:px-8 ${
          showCustomerBottomNav ? 'pb-24 lg:pb-8' : ''
        }`}
      >
        {children}
      </main>

      <footer
        className={`border-t border-slate-200/80 bg-white py-10 ${
          showCustomerBottomNav ? 'pb-24 lg:pb-10' : ''
        }`}
      >
        <div className="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8">
          <div className="grid grid-cols-1 gap-8 sm:grid-cols-2 lg:grid-cols-4">
            {/* Brand */}
            <div className="space-y-3">
              <Link to="/home" className="inline-flex items-center gap-2.5">
                <FoodFlyLogo alt={`${appName} logo`} size="sm" />
                <span className="text-lg font-bold tracking-tight text-slate-900">
                  {appName}
                </span>
              </Link>
              <p className="text-xs leading-relaxed text-slate-600">
                Delicious food. Delivered to your doorstep.
              </p>
              <p className="text-xs font-medium text-slate-500">
                Service Area: <span className="text-slate-700">{defaultCity}</span>
              </p>
            </div>

            {/* Explore */}
            <div className="space-y-2.5">
              <h3 className="text-xs font-bold uppercase tracking-wider text-slate-900">
                Explore
              </h3>
              <ul className="space-y-2 text-xs text-slate-600">
                <li>
                  <Link to="/home" className="hover:text-brand-600 transition-colors">
                    Home
                  </Link>
                </li>
                <li>
                  <Link to="/restaurants" className="hover:text-brand-600 transition-colors">
                    Restaurants
                  </Link>
                </li>
                <li>
                  <Link
                    to="/restaurants?tab=foods"
                    className="hover:text-brand-600 transition-colors"
                  >
                    Search
                  </Link>
                </li>
                <li>
                  <Link
                    to="/restaurants?tab=foods&discountedOnly=true"
                    className="hover:text-brand-600 transition-colors"
                  >
                    Offers
                  </Link>
                </li>
              </ul>
            </div>

            {/* Account */}
            <div className="space-y-2.5">
              <h3 className="text-xs font-bold uppercase tracking-wider text-slate-900">
                Account
              </h3>
              <ul className="space-y-2 text-xs text-slate-600">
                {!isAuthenticated || !user ? (
                  <>
                    <li>
                      <Link to="/login" className="hover:text-brand-600 transition-colors">
                        Login
                      </Link>
                    </li>
                    <li>
                      <Link
                        to="/register/customer"
                        className="hover:text-brand-600 transition-colors"
                      >
                        Register
                      </Link>
                    </li>
                  </>
                ) : isAdmin ? (
                  <>
                    <li>
                      <Link
                        to="/admin/dashboard"
                        className="hover:text-brand-600 transition-colors"
                      >
                        Admin Dashboard
                      </Link>
                    </li>
                    <li>
                      <Link
                        to="/admin/profile"
                        className="hover:text-brand-600 transition-colors"
                      >
                        Admin Profile
                      </Link>
                    </li>
                  </>
                ) : isOwner ? (
                  <>
                    <li>
                      <Link
                        to="/restaurant/dashboard"
                        className="hover:text-brand-600 transition-colors"
                      >
                        Owner Dashboard
                      </Link>
                    </li>
                    <li>
                      <Link
                        to="/restaurant/profile"
                        className="hover:text-brand-600 transition-colors"
                      >
                        Owner Profile
                      </Link>
                    </li>
                  </>
                ) : isDelivery ? (
                  <>
                    <li>
                      <Link
                        to="/delivery/dashboard"
                        className="hover:text-brand-600 transition-colors"
                      >
                        Delivery Dashboard
                      </Link>
                    </li>
                    <li>
                      <Link
                        to="/delivery/profile"
                        className="hover:text-brand-600 transition-colors"
                      >
                        Partner Profile
                      </Link>
                    </li>
                  </>
                ) : (
                  <>
                    <li>
                      <Link
                        to="/customer/orders"
                        className="hover:text-brand-600 transition-colors"
                      >
                        My Orders
                      </Link>
                    </li>
                    <li>
                      <Link
                        to="/customer/addresses"
                        className="hover:text-brand-600 transition-colors"
                      >
                        Saved Addresses
                      </Link>
                    </li>
                    <li>
                      <Link
                        to="/customer/profile"
                        className="hover:text-brand-600 transition-colors"
                      >
                        My Profile
                      </Link>
                    </li>
                  </>
                )}
              </ul>
            </div>

            {/* Help & Support */}
            <div className="space-y-2.5">
              <h3 className="text-xs font-bold uppercase tracking-wider text-slate-900">
                Help &amp; Support
              </h3>
              <ul className="space-y-2 text-xs text-slate-600">
                {isAdmin ? (
                  <>
                    <li>
                      <Link
                        to="/admin/support-audit"
                        className="hover:text-brand-600 transition-colors"
                      >
                        Support &amp; Audit
                      </Link>
                    </li>
                    <li>
                      <Link
                        to="/system-status"
                        className="hover:text-brand-600 transition-colors"
                      >
                        System Status
                      </Link>
                    </li>
                  </>
                ) : isAuthenticated ? (
                  <li>
                    <Link
                      to={isOwner ? '/restaurant/profile' : isDelivery ? '/delivery/profile' : '/customer/support'}
                      className="hover:text-brand-600 transition-colors"
                    >
                      Help &amp; Support
                    </Link>
                  </li>
                ) : (
                  <li>
                    <Link to="/customer/support" className="hover:text-brand-600 transition-colors">
                      Help &amp; Support
                    </Link>
                  </li>
                )}
                <li className="text-slate-500">Fresh Chennai Kitchens</li>
              </ul>
            </div>
          </div>

          <div className="mt-8 flex flex-col gap-2 border-t border-slate-100 pt-6 text-xs text-slate-500 sm:flex-row sm:items-center sm:justify-between">
            <p>&copy; {new Date().getFullYear()} {appName}. All rights reserved.</p>
            <p>Serving {defaultCity}</p>
          </div>
        </div>
      </footer>

      <MobileBottomNav />
    </div>
  );
}
