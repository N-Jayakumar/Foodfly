import { Heart, LogOut, Menu, ShoppingBag, X } from 'lucide-react';
import { useState } from 'react';
import { Link, NavLink, useMatch, useNavigate } from 'react-router-dom';
import { FoodFlyLogo } from './FoodFlyLogo';
import { useAuth } from '../context/AuthContext';
import { useCart } from '../context/CartContext';
import { useCustomer } from '../context/CustomerContext';
import { usePlatformConfig } from '../context/PlatformConfigContext';
import { NotificationBell } from './NotificationBell';

export function Navbar() {
  const { appName } = usePlatformConfig();
  const { user, isAuthenticated, logout } = useAuth();
  const { isCustomer, wishlistItems } = useCustomer();
  const { itemCount } = useCart();
  const navigate = useNavigate();
  const [mobileOpen, setMobileOpen] = useState(false);

  const ownerRestMatch = useMatch('/restaurant/manage/:restaurantId/*');
  const ownerRestId = ownerRestMatch?.params?.restaurantId;

  const handleLogout = async () => {
    setMobileOpen(false);
    navigate('/home', { replace: true });
    await logout();
  };

  const navLinkClass = ({ isActive }: { isActive: boolean }) =>
    `whitespace-nowrap rounded-xl px-3 py-2 text-sm transition-colors ${
      isActive
        ? 'bg-brand-50 font-semibold text-brand-700'
        : 'font-medium text-slate-600 hover:bg-slate-100 hover:text-slate-900'
    }`;

  const closeMobile = () => setMobileOpen(false);

  const renderRoleLinks = () => {
    if (!isAuthenticated || !user) {
      return (
        <>
          <NavLink to="/home" className={navLinkClass} onClick={closeMobile}>
            Home
          </NavLink>
          <NavLink to="/restaurants" end className={navLinkClass} onClick={closeMobile}>
            Restaurants
          </NavLink>
          <NavLink to="/restaurants?tab=foods" className={navLinkClass} onClick={closeMobile}>
            Search
          </NavLink>
          <NavLink
            to="/restaurants?tab=foods&discountedOnly=true"
            className={navLinkClass}
            onClick={closeMobile}
          >
            Offers
          </NavLink>
        </>
      );
    }

    const roles = user.roles;

    if (roles.includes('ADMIN')) {
      return (
        <>
          <NavLink to="/admin/dashboard" className={navLinkClass} onClick={closeMobile}>
            Dashboard
          </NavLink>
          <NavLink to="/admin/users" className={navLinkClass} onClick={closeMobile}>
            Users
          </NavLink>
          <NavLink to="/admin/restaurants" className={navLinkClass} onClick={closeMobile}>
            Restaurants
          </NavLink>
          <NavLink to="/admin/orders" className={navLinkClass} onClick={closeMobile}>
            Orders
          </NavLink>
          <NavLink to="/admin/payments-refunds" className={navLinkClass} onClick={closeMobile}>
            Payments
          </NavLink>
          <NavLink to="/admin/analytics" className={navLinkClass} onClick={closeMobile}>
            Reports
          </NavLink>
        </>
      );
    }

    if (roles.includes('RESTAURANT_OWNER')) {
      const base = ownerRestId ? `/restaurant/manage/${ownerRestId}` : null;
      return (
        <>
          <NavLink to="/restaurant/dashboard" className={navLinkClass} onClick={closeMobile}>
            Dashboard
          </NavLink>
          <NavLink
            to={base ? `${base}/foods` : '/restaurant/dashboard'}
            className={navLinkClass}
            onClick={closeMobile}
          >
            Menu Management
          </NavLink>
          <NavLink
            to={base ? `${base}/orders` : '/restaurant/dashboard'}
            className={navLinkClass}
            onClick={closeMobile}
          >
            Orders
          </NavLink>
          <NavLink
            to={base ? `${base}/inventory` : '/restaurant/dashboard'}
            className={navLinkClass}
            onClick={closeMobile}
          >
            Inventory
          </NavLink>
          <NavLink
            to={base ? `${base}/analytics` : '/restaurant/dashboard'}
            className={navLinkClass}
            onClick={closeMobile}
          >
            Analytics
          </NavLink>
          <NavLink to="/restaurant/profile" className={navLinkClass} onClick={closeMobile}>
            Profile
          </NavLink>
        </>
      );
    }

    if (roles.includes('DELIVERY_PARTNER')) {
      return (
        <>
          <NavLink to="/delivery/dashboard" end className={navLinkClass} onClick={closeMobile}>
            Dashboard
          </NavLink>
          <NavLink to="/delivery/dashboard#assignments" className={navLinkClass} onClick={closeMobile}>
            Assigned Deliveries
          </NavLink>
          <NavLink to="/delivery/history" className={navLinkClass} onClick={closeMobile}>
            Delivery History
          </NavLink>
          <NavLink to="/delivery/earnings" className={navLinkClass} onClick={closeMobile}>
            Earnings
          </NavLink>
          <NavLink to="/delivery/profile" className={navLinkClass} onClick={closeMobile}>
            Profile
          </NavLink>
        </>
      );
    }

    // CUSTOMER
    return (
      <>
        <NavLink to="/home" className={navLinkClass} onClick={closeMobile}>
          Dashboard
        </NavLink>
        <NavLink to="/restaurants" className={navLinkClass} onClick={closeMobile}>
          Restaurants
        </NavLink>
        <NavLink to="/customer/cart" className={navLinkClass} onClick={closeMobile}>
          <span className="inline-flex items-center gap-1.5">
            <ShoppingBag className="h-4 w-4 text-brand-600" aria-hidden="true" />
            <span>Cart</span>
            {itemCount > 0 ? (
              <span className="rounded-full bg-brand-600 px-1.5 py-0.5 text-[10px] font-bold leading-none text-white">
                {itemCount}
              </span>
            ) : null}
          </span>
        </NavLink>
        <NavLink to="/customer/wishlist" className={navLinkClass} onClick={closeMobile}>
          <span className="inline-flex items-center gap-1.5">
            <Heart className="h-4 w-4 text-rose-500" aria-hidden="true" />
            <span>Wishlist</span>
            {wishlistItems.length > 0 ? (
              <span className="rounded-full bg-slate-200 px-1.5 py-0.5 text-[10px] font-bold leading-none text-slate-800">
                {wishlistItems.length}
              </span>
            ) : null}
          </span>
        </NavLink>
        <NavLink to="/customer/orders" className={navLinkClass} onClick={closeMobile}>
          My Orders
        </NavLink>
        <NavLink to="/customer/profile" className={navLinkClass} onClick={closeMobile}>
          Profile
        </NavLink>
      </>
    );
  };

  const brandHref =
    !isAuthenticated || !user
      ? '/home'
      : user.roles.includes('ADMIN')
      ? '/admin/dashboard'
      : user.roles.includes('RESTAURANT_OWNER')
      ? '/restaurant/dashboard'
      : user.roles.includes('DELIVERY_PARTNER')
      ? '/delivery/dashboard'
      : isCustomer
      ? '/home'
      : '/home';

  return (
    <header className="sticky top-0 z-30 border-b border-slate-200/80 bg-white/95 backdrop-blur-md">
      <div className="mx-auto flex h-16 max-w-7xl items-center justify-between gap-4 px-4 sm:px-6 lg:px-8">
        <Link to={brandHref} className="flex shrink-0 items-center gap-2 sm:gap-2.5">
          <FoodFlyLogo alt={`${appName} logo`} size="sm" />
          <span className="text-base sm:text-lg font-bold tracking-tight text-slate-900 whitespace-nowrap">
            {appName}
          </span>
          <span className="hidden sm:inline-flex rounded-full border border-brand-200 bg-brand-50 px-2.5 py-0.5 text-[11px] font-semibold text-brand-700 whitespace-nowrap">
            Chennai
          </span>
        </Link>

        <nav aria-label="Primary Navigation" className="hidden lg:flex items-center gap-1">
          {renderRoleLinks()}
        </nav>

        <div className="flex shrink-0 items-center gap-2">
          {(!isAuthenticated || isCustomer) ? (
            <Link
              to={isCustomer ? '/customer/cart' : '/login'}
              aria-label="Open Cart"
              className="lg:hidden relative inline-flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border border-slate-200 bg-white text-slate-700 hover:bg-slate-50"
            >
              <ShoppingBag className="h-4 w-4 text-brand-600" aria-hidden="true" />
              {isCustomer && itemCount > 0 ? (
                <span className="absolute -right-1 -top-1 flex h-4 min-w-[16px] items-center justify-center rounded-full bg-brand-600 px-1 text-[10px] font-bold text-white">
                  {itemCount}
                </span>
              ) : null}
            </Link>
          ) : null}
          {isAuthenticated && user ? <NotificationBell /> : null}
          <div className="hidden lg:flex items-center gap-2.5">
            {isAuthenticated && user ? (
              <>
                <span className="max-w-[130px] truncate text-xs font-medium text-slate-600">
                  {user.fullName}
                </span>
                <button
                  type="button"
                  onClick={() => void handleLogout()}
                  className="inline-flex h-9 items-center gap-1.5 rounded-xl border border-slate-200 bg-white px-3 text-xs font-semibold text-slate-700 transition hover:bg-slate-50"
                >
                  <LogOut className="h-3.5 w-3.5 text-rose-600" aria-hidden="true" />
                  Logout
                </button>
              </>
            ) : (
              <>
                <NavLink to="/login" className={navLinkClass}>
                  Login
                </NavLink>
                <NavLink
                  to="/register/customer"
                  className="inline-flex h-9 items-center rounded-xl bg-brand-600 px-4 text-sm font-semibold text-white transition hover:bg-brand-700 whitespace-nowrap"
                >
                  Register
                </NavLink>
              </>
            )}
          </div>

          <button
            type="button"
            aria-label="Toggle navigation menu"
            aria-expanded={mobileOpen}
            onClick={() => setMobileOpen((prev) => !prev)}
            className="lg:hidden inline-flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border border-slate-200 text-slate-700 hover:bg-slate-50"
          >
            {mobileOpen ? <X className="h-5 w-5" /> : <Menu className="h-5 w-5" />}
          </button>
        </div>
      </div>

      {mobileOpen ? (
        <div className="lg:hidden border-t border-slate-100 bg-white px-4 py-3 space-y-3">
          <nav aria-label="Mobile Navigation" className="flex flex-col gap-1">
            {renderRoleLinks()}
          </nav>
          <div className="flex flex-wrap items-center justify-between gap-2 border-t border-slate-100 pt-3">
            {isAuthenticated && user ? (
              <button
                type="button"
                onClick={() => void handleLogout()}
                className="inline-flex h-10 items-center gap-1.5 rounded-xl border border-slate-200 px-3.5 text-xs font-semibold text-rose-700"
              >
                <LogOut className="h-4 w-4" aria-hidden="true" />
                Logout ({user.fullName})
              </button>
            ) : (
              <div className="flex w-full gap-2">
                <NavLink
                  to="/login"
                  onClick={closeMobile}
                  className="inline-flex h-10 flex-1 items-center justify-center rounded-xl border border-slate-200 text-sm font-semibold text-slate-700"
                >
                  Login
                </NavLink>
                <NavLink
                  to="/register/customer"
                  onClick={closeMobile}
                  className="inline-flex h-10 flex-1 items-center justify-center rounded-xl bg-brand-600 text-sm font-semibold text-white"
                >
                  Register
                </NavLink>
              </div>
            )}
          </div>
        </div>
      ) : null}
    </header>
  );
}
