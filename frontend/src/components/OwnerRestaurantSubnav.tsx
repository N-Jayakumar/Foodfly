import { NavLink } from 'react-router-dom';

export function OwnerRestaurantSubnav({ restaurantId }: { restaurantId: number }) {
  const linkClass = ({ isActive }: { isActive: boolean }) =>
    `rounded-xl px-3.5 py-2 text-xs font-semibold transition ${
      isActive
        ? 'bg-brand-600 text-white shadow-sm'
        : 'bg-white text-slate-700 border border-slate-200 hover:bg-slate-50'
    }`;

  return (
    <nav aria-label="Restaurant Management Navigation" className="flex flex-wrap gap-2">
      <NavLink to="/restaurant/dashboard" className={linkClass}>
        Overview
      </NavLink>
      <NavLink to={`/restaurant/manage/${restaurantId}/orders`} className={linkClass}>
        Orders
      </NavLink>
      <NavLink to={`/restaurant/manage/${restaurantId}/analytics`} className={linkClass}>
        Analytics
      </NavLink>
      <NavLink to={`/restaurant/manage/${restaurantId}/edit`} className={linkClass}>
        Edit Restaurant
      </NavLink>
      <NavLink to={`/restaurant/manage/${restaurantId}/hours`} className={linkClass}>
        Operating Hours
      </NavLink>
      <NavLink to={`/restaurant/manage/${restaurantId}/categories`} className={linkClass}>
        Food Categories
      </NavLink>
      <NavLink to={`/restaurant/manage/${restaurantId}/foods`} className={linkClass}>
        Food Menu
      </NavLink>
      <NavLink to={`/restaurant/manage/${restaurantId}/inventory`} className={linkClass}>
        Inventory
      </NavLink>
    </nav>
  );
}
