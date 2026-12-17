import { NavLink } from 'react-router-dom';

export function DeliverySubnav() {
  const linkClass = ({ isActive }: { isActive: boolean }) =>
    `rounded-xl px-3.5 py-2 text-xs font-semibold transition ${
      isActive
        ? 'bg-brand-600 text-white shadow-sm'
        : 'bg-white text-slate-700 border border-slate-200 hover:bg-slate-50'
    }`;

  return (
    <nav aria-label="Delivery Partner Navigation" className="flex flex-wrap gap-2">
      <NavLink to="/delivery/dashboard" className={linkClass}>
        Dashboard
      </NavLink>
      <NavLink to="/delivery/history" className={linkClass}>
        History
      </NavLink>
      <NavLink to="/delivery/earnings" className={linkClass}>
        Earnings
      </NavLink>
      <NavLink to="/delivery/profile" className={linkClass}>
        Profile
      </NavLink>
    </nav>
  );
}
