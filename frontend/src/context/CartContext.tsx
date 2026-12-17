import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useState,
  type ReactNode,
} from 'react';
import { cartService } from '../services/cartService';
import type { AddCartItemRequest, CartResponse, UpdateCartItemRequest } from '../types/phase5';
import { useAuth } from './AuthContext';

interface CartContextValue {
  cart: CartResponse | null;
  loading: boolean;
  itemCount: number;
  refreshCart: () => Promise<CartResponse | null>;
  addToCart: (payload: AddCartItemRequest) => Promise<CartResponse>;
  updateCartItem: (itemId: number, payload: UpdateCartItemRequest) => Promise<CartResponse>;
  removeCartItem: (itemId: number) => Promise<CartResponse>;
  clearCart: () => Promise<CartResponse>;
  applyCoupon: (couponCode: string) => Promise<CartResponse>;
  removeCoupon: () => Promise<CartResponse>;
}

const CartContext = createContext<CartContextValue | null>(null);

export function CartProvider({ children }: { children: ReactNode }) {
  const { isAuthenticated, user } = useAuth();
  const isCustomer = Boolean(isAuthenticated && user?.roles.includes('CUSTOMER'));

  const [cart, setCart] = useState<CartResponse | null>(null);
  const [loading, setLoading] = useState(false);

  const refreshCart = useCallback(async (): Promise<CartResponse | null> => {
    if (!isCustomer) {
      setCart(null);
      return null;
    }
    setLoading(true);
    try {
      const res = await cartService.getCart();
      if (res.success && res.data) {
        setCart(res.data);
        return res.data;
      }
      return null;
    } catch {
      return null;
    } finally {
      setLoading(false);
    }
  }, [isCustomer]);

  useEffect(() => {
    if (isCustomer) {
      void refreshCart();
    } else {
      setCart(null);
    }
  }, [isCustomer, refreshCart]);

  const addToCart = useCallback(async (payload: AddCartItemRequest): Promise<CartResponse> => {
    const res = await cartService.addItem(payload);
    if (!res.success || !res.data) {
      throw new Error(res.message || 'Unable to add item to cart');
    }
    setCart(res.data);
    return res.data;
  }, []);

  const updateCartItem = useCallback(
    async (itemId: number, payload: UpdateCartItemRequest): Promise<CartResponse> => {
      const res = await cartService.updateItem(itemId, payload);
      if (!res.success || !res.data) {
        throw new Error(res.message || 'Unable to update cart item');
      }
      setCart(res.data);
      return res.data;
    },
    []
  );

  const removeCartItem = useCallback(async (itemId: number): Promise<CartResponse> => {
    const res = await cartService.removeItem(itemId);
    if (!res.success || !res.data) {
      throw new Error(res.message || 'Unable to remove item from cart');
    }
    setCart(res.data);
    return res.data;
  }, []);

  const clearCart = useCallback(async (): Promise<CartResponse> => {
    const res = await cartService.clearCart();
    if (!res.success || !res.data) {
      throw new Error(res.message || 'Unable to clear cart');
    }
    setCart(res.data);
    return res.data;
  }, []);

  const applyCoupon = useCallback(async (couponCode: string): Promise<CartResponse> => {
    const res = await cartService.applyCoupon(couponCode);
    if (!res.success || !res.data) {
      throw new Error(res.message || 'Unable to apply coupon');
    }
    setCart(res.data);
    return res.data;
  }, []);

  const removeCoupon = useCallback(async (): Promise<CartResponse> => {
    const res = await cartService.removeCoupon();
    if (!res.success || !res.data) {
      throw new Error(res.message || 'Unable to remove coupon');
    }
    setCart(res.data);
    return res.data;
  }, []);

  return (
    <CartContext.Provider
      value={{
        cart,
        loading,
        itemCount: cart?.totalItemsCount ?? 0,
        refreshCart,
        addToCart,
        updateCartItem,
        removeCartItem,
        clearCart,
        applyCoupon,
        removeCoupon,
      }}
    >
      {children}
    </CartContext.Provider>
  );
}

export function useCart(): CartContextValue {
  const ctx = useContext(CartContext);
  if (!ctx) {
    throw new Error('useCart must be used within CartProvider');
  }
  return ctx;
}
