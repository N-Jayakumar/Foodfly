import { Heart, Home, ReceiptText, Search, User } from 'lucide-react';
import { NavLink, useLocation } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { useCustomer } from '../context/CustomerContext';

export function MobileBottomNav() {
  const { isAuthenticated, user } = useAuth();
  const { isCustomer, wishlistItems } = useCustomer();
  const location = useLocation();

  const roles = user?.roles ?? [];
  const isPortalRole =
    isAuthenticated &&
    (roles.includes('ADMIN') ||
      roles.includes('RESTAURANT_OWNER') ||
      roles.includes('DELIVERY_PARTNER'));

  if (isPortalRole) {
    return null;
  }

  const isSearchTab =
    location.pathname.startsWith('/restaurants') &&
    new URLSearchParams(location.search).get('tab') === 'foods';

  const items = [
    {
      label: 'Home',
      to: '/home',
      icon: Home,
      isActive: location.pathname === '/' || location.pathname === '/home',
      badge: 0,
    },
    {
      label: 'Search',
      to: '/restaurants?tab=foods',
      icon: Search,
      isActive: isSearchTab || location.pathname.startsWith('/restaurants'),
      badge: 0,
    },
    {
      label: 'Orders',
      to: isCustomer ? '/customer/orders' : '/login',
      icon: ReceiptText,
      isActive: location.pathname.startsWith('/customer/orders'),
      badge: 0,
    },
    {
      label: 'Wishlist',
      to: isCustomer ? '/customer/wishlist' : '/login',
      icon: Heart,
      isActive: location.pathname.startsWith('/customer/wishlist'),
      badge: isCustomer ? wishlistItems.length : 0,
    },
    {
      label: 'Account',
      to: isCustomer ? '/customer/profile' : '/login',
      icon: User,
      isActive:
        location.pathname.startsWith('/customer/profile') ||
        location.pathname.startsWith('/customer/addresses') ||
        location.pathname.startsWith('/customer/rewards') ||
        location.pathname === '/login',
      badge: 0,
    },
  ];

  return (
    <nav
      aria-label="Mobile Bottom Navigation"
      className="lg:hidden fixed bottom-0 inset-x-0 z-40 border-t border-slate-200/90 bg-white/95 backdrop-blur-md shadow-[0_-4px_20px_rgba(15,23,42,0.06)] pb-[env(safe-area-inset-bottom,0px)]"
    >
      <div className="mx-auto grid max-w-md grid-cols-5">
        {items.map((item) => {
          const Icon = item.icon;
          return (
            <NavLink
              key={item.label}
              to={item.to}
              className={`relative flex min-h-[56px] flex-col items-center justify-center gap-0.5 px-1 py-1.5 text-[11px] font-semibold transition-colors ${
                item.isActive ? 'text-brand-600' : 'text-slate-500 hover:text-slate-900'
              }`}
            >
              {item.isActive ? (
                <span
                  aria-hidden="true"
                  className="absolute top-0 h-0.5 w-8 rounded-b-full bg-brand-600"
                />
              ) : null}
              <span className="relative inline-flex items-center justify-center">
                <Icon className="h-5 w-5" aria-hidden="true" />
                {item.badge > 0 ? (
                  <span className="absolute -right-2 -top-1 flex h-4 min-w-[16px] items-center justify-center rounded-full bg-brand-600 px-1 text-[9px] font-bold text-white">
                    {item.badge}
                  </span>
                ) : null}
              </span>
              <span className="leading-tight">{item.label}</span>
            </NavLink>
          );
        })}
      </div>
    </nav>
  );
}
