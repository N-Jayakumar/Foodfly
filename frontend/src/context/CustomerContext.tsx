import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from 'react';
import { addressService } from '../services/addressService';
import { wishlistService } from '../services/wishlistService';
import type { AddressItem } from '../types/address';
import type { WishlistItem } from '../types/restaurant';
import { parseApiError } from '../utils/errorParser';
import { useAuth } from './AuthContext';

interface WishlistActionResult {
  requiresAuth?: boolean;
  added?: boolean;
  removed?: boolean;
  error?: string;
}

interface CustomerContextValue {
  isCustomer: boolean;
  wishlistItems: WishlistItem[];
  wishlistFoodIds: Set<number>;
  isWishlistLoading: boolean;
  wishlistError: string | null;
  refreshWishlist: () => Promise<void>;
  toggleWishlist: (foodId: number) => Promise<WishlistActionResult>;
  removeWishlistFood: (foodId: number) => Promise<WishlistActionResult>;
  addresses: AddressItem[];
  selectedAddressId: number | null;
  selectedAddress: AddressItem | null;
  selectAddress: (addressId: number | null) => void;
  refreshAddresses: () => Promise<void>;
}

const CustomerContext = createContext<CustomerContextValue | null>(null);

export function CustomerProvider({ children }: { children: ReactNode }) {
  const { user, isAuthenticated } = useAuth();
  const isCustomer = Boolean(isAuthenticated && user?.roles.includes('CUSTOMER'));

  const [wishlistItems, setWishlistItems] = useState<WishlistItem[]>([]);
  const [isWishlistLoading, setIsWishlistLoading] = useState(false);
  const [wishlistError, setWishlistError] = useState<string | null>(null);

  const [addresses, setAddresses] = useState<AddressItem[]>([]);
  const [selectedAddressId, setSelectedAddressId] = useState<number | null>(null);

  const refreshWishlist = useCallback(async () => {
    if (!isCustomer) {
      setWishlistItems([]);
      setWishlistError(null);
      return;
    }
    setIsWishlistLoading(true);
    setWishlistError(null);
    try {
      const res = await wishlistService.listWishlist();
      setWishlistItems(Array.isArray(res.data) ? res.data : []);
    } catch (err) {
      setWishlistError(parseApiError(err).message);
    } finally {
      setIsWishlistLoading(false);
    }
  }, [isCustomer]);

  const refreshAddresses = useCallback(async () => {
    if (!isCustomer) {
      setAddresses([]);
      setSelectedAddressId(null);
      return;
    }
    try {
      const res = await addressService.listAddresses();
      const rows = Array.isArray(res.data) ? res.data : [];
      setAddresses(rows);
      setSelectedAddressId((prev) => {
        if (prev && rows.some((a) => a.id === prev)) {
          return prev;
        }
        const def = rows.find((a) => a.defaultAddress) ?? rows[0];
        return def ? def.id : null;
      });
    } catch {
      // Non-blocking for shell header
    }
  }, [isCustomer]);

  useEffect(() => {
    void refreshWishlist();
    void refreshAddresses();
  }, [refreshWishlist, refreshAddresses]);

  const wishlistFoodIds = useMemo(
    () => new Set(wishlistItems.map((item) => item.foodItemId)),
    [wishlistItems]
  );

  const toggleWishlist = useCallback(
    async (foodId: number): Promise<WishlistActionResult> => {
      if (!isCustomer) {
        return { requiresAuth: true };
      }
      try {
        if (wishlistFoodIds.has(foodId)) {
          await wishlistService.removeByFoodId(foodId);
          setWishlistItems((prev) => prev.filter((item) => item.foodItemId !== foodId));
          return { removed: true };
        }
        const res = await wishlistService.addToWishlist(foodId);
        if (res.data) {
          setWishlistItems((prev) => [
            res.data,
            ...prev.filter((item) => item.foodItemId !== foodId),
          ]);
        }
        return { added: true };
      } catch (err) {
        const message = parseApiError(err).message;
        setWishlistError(message);
        return { error: message };
      }
    },
    [isCustomer, wishlistFoodIds]
  );

  const removeWishlistFood = useCallback(
    async (foodId: number): Promise<WishlistActionResult> => {
      if (!isCustomer) {
        return { requiresAuth: true };
      }
      try {
        await wishlistService.removeByFoodId(foodId);
        setWishlistItems((prev) => prev.filter((item) => item.foodItemId !== foodId));
        return { removed: true };
      } catch (err) {
        const message = parseApiError(err).message;
        setWishlistError(message);
        return { error: message };
      }
    },
    [isCustomer]
  );

  const selectedAddress = useMemo(
    () =>
      addresses.find((a) => a.id === selectedAddressId) ??
      addresses.find((a) => a.defaultAddress) ??
      addresses[0] ??
      null,
    [addresses, selectedAddressId]
  );

  return (
    <CustomerContext.Provider
      value={{
        isCustomer,
        wishlistItems,
        wishlistFoodIds,
        isWishlistLoading,
        wishlistError,
        refreshWishlist,
        toggleWishlist,
        removeWishlistFood,
        addresses,
        selectedAddressId,
        selectedAddress,
        selectAddress: setSelectedAddressId,
        refreshAddresses,
      }}
    >
      {children}
    </CustomerContext.Provider>
  );
}

export function useCustomer() {
  const ctx = useContext(CustomerContext);
  if (!ctx) {
    throw new Error('useCustomer must be used within CustomerProvider');
  }
  return ctx;
}
