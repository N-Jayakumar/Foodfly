import { useState, type MouseEvent } from 'react';
import { Heart } from 'lucide-react';
import { useLocation, useNavigate } from 'react-router-dom';
import { useCustomer } from '../context/CustomerContext';

interface WishlistButtonProps {
  foodId: number;
  foodName?: string;
  size?: 'sm' | 'md';
  showLabel?: boolean;
  onFeedback?: (message: string, variant?: 'success' | 'error') => void;
}

export function WishlistButton({
  foodId,
  foodName,
  size = 'sm',
  showLabel = false,
  onFeedback,
}: WishlistButtonProps) {
  const { wishlistFoodIds, toggleWishlist } = useCustomer();
  const [isBusy, setIsBusy] = useState(false);
  const navigate = useNavigate();
  const location = useLocation();

  const saved = wishlistFoodIds.has(foodId);

  const handleClick = async (e: MouseEvent<HTMLButtonElement>) => {
    e.preventDefault();
    e.stopPropagation();
    if (isBusy) return;

    setIsBusy(true);
    try {
      const result = await toggleWishlist(foodId);
      if (result.requiresAuth) {
        navigate('/login', {
          state: {
            from: location.pathname + location.search,
            registeredNotice: 'Sign in with a Customer account to save items to your wishlist.',
          },
        });
        return;
      }
      if (result.error) {
        onFeedback?.(result.error, 'error');
      } else if (result.added) {
        onFeedback?.(`${foodName || 'Dish'} added to wishlist`, 'success');
      } else if (result.removed) {
        onFeedback?.(`${foodName || 'Dish'} removed from wishlist`, 'success');
      }
    } finally {
      setIsBusy(false);
    }
  };

  return (
    <button
      type="button"
      disabled={isBusy}
      aria-label={saved ? `Remove ${foodName || 'item'} from wishlist` : `Save ${foodName || 'item'} to wishlist`}
      aria-pressed={saved}
      onClick={(e) => void handleClick(e)}
      className={`inline-flex items-center justify-center gap-1.5 rounded-full border transition ${
        size === 'md' ? 'px-3.5 py-2 text-xs font-semibold' : 'h-8 w-8'
      } ${
        saved
          ? 'border-rose-200 bg-rose-50 text-rose-600 hover:bg-rose-100'
          : 'border-slate-200 bg-white/95 text-slate-500 hover:border-rose-200 hover:text-rose-600'
      } disabled:opacity-50`}
    >
      <Heart
        className={`${size === 'md' ? 'h-4 w-4' : 'h-4 w-4'} ${saved ? 'fill-rose-600' : ''}`}
        aria-hidden="true"
      />
      {showLabel ? <span>{saved ? 'Saved in Wishlist' : 'Save to Wishlist'}</span> : null}
    </button>
  );
}
