import type { ApiResponse } from '../types/api';
import type {
  AddCartItemRequest,
  CartResponse,
  UpdateCartItemRequest,
} from '../types/phase5';
import { httpClient } from './httpClient';

export const cartService = {
  async getCart(): Promise<ApiResponse<CartResponse>> {
    const res = await httpClient.get<ApiResponse<CartResponse>>('/customer/cart');
    return res.data;
  },

  async addItem(payload: AddCartItemRequest): Promise<ApiResponse<CartResponse>> {
    const res = await httpClient.post<ApiResponse<CartResponse>>('/customer/cart/items', payload);
    return res.data;
  },

  async updateItem(
    itemId: number,
    payload: UpdateCartItemRequest
  ): Promise<ApiResponse<CartResponse>> {
    const res = await httpClient.put<ApiResponse<CartResponse>>(
      `/customer/cart/items/${itemId}`,
      payload
    );
    return res.data;
  },

  async removeItem(itemId: number): Promise<ApiResponse<CartResponse>> {
    const res = await httpClient.delete<ApiResponse<CartResponse>>(`/customer/cart/items/${itemId}`);
    return res.data;
  },

  async clearCart(): Promise<ApiResponse<CartResponse>> {
    const res = await httpClient.delete<ApiResponse<CartResponse>>('/customer/cart');
    return res.data;
  },

  async applyCoupon(couponCode: string): Promise<ApiResponse<CartResponse>> {
    const res = await httpClient.post<ApiResponse<CartResponse>>('/customer/cart/coupon', {
      couponCode,
    });
    return res.data;
  },

  async removeCoupon(): Promise<ApiResponse<CartResponse>> {
    const res = await httpClient.delete<ApiResponse<CartResponse>>('/customer/cart/coupon');
    return res.data;
  },
};
