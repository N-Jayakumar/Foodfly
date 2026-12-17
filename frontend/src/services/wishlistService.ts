import type { ApiResponse } from '../types/api';
import type { WishlistItem } from '../types/restaurant';
import { httpClient } from './httpClient';

export const wishlistService = {
  async listWishlist(): Promise<ApiResponse<WishlistItem[]>> {
    const res = await httpClient.get<ApiResponse<WishlistItem[]>>('/customer/wishlist');
    return res.data;
  },

  async addToWishlist(foodId: number): Promise<ApiResponse<WishlistItem>> {
    const res = await httpClient.post<ApiResponse<WishlistItem>>(`/customer/wishlist/${foodId}`);
    return res.data;
  },

  async removeByFoodId(foodId: number): Promise<ApiResponse<null>> {
    const res = await httpClient.delete<ApiResponse<null>>(`/customer/wishlist/${foodId}`);
    return res.data;
  },

  async removeByEntryId(wishlistItemId: number): Promise<ApiResponse<null>> {
    const res = await httpClient.delete<ApiResponse<null>>(
      `/customer/wishlist/items/${wishlistItemId}`
    );
    return res.data;
  },
};
