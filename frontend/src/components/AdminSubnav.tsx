import { NavLink } from 'react-router-dom';

export function AdminSubnav() {
  const linkClass = ({ isActive }: { isActive: boolean }) =>
    `rounded-xl px-3 py-1.5 text-xs font-semibold transition ${
      isActive
        ? 'bg-brand-600 text-white shadow-sm'
        : 'bg-white text-slate-700 border border-slate-200 hover:bg-slate-50'
    }`;

  return (
    <nav aria-label="Admin Portal Navigation" className="flex flex-wrap gap-2">
      <NavLink to="/admin/dashboard" className={linkClass}>
        Overview
      </NavLink>
      <NavLink to="/admin/users" className={linkClass}>
        Users
      </NavLink>
      <NavLink to="/admin/restaurants" className={linkClass}>
        Restaurants
      </NavLink>
      <NavLink to="/admin/delivery-partners" className={linkClass}>
        Delivery Partners
      </NavLink>
      <NavLink to="/admin/orders" className={linkClass}>
        Orders
      </NavLink>
      <NavLink to="/admin/payments-refunds" className={linkClass}>
        Payments &amp; Refunds
      </NavLink>
      <NavLink to="/admin/coupons" className={linkClass}>
        Coupons
      </NavLink>
      <NavLink to="/admin/support-audit" className={linkClass}>
        Support &amp; Audit
      </NavLink>
      <NavLink to="/admin/analytics" className={linkClass}>
        Analytics
      </NavLink>
      <NavLink to="/admin/profile" className={linkClass}>
        Profile
      </NavLink>
      <NavLink to="/system-status" className={linkClass}>
        System Status
      </NavLink>
    </nav>
  );
}
