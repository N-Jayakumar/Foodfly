import type { ApiResponse } from '../types/api';
import type { CheckoutQuoteResponse, CouponSummaryView } from '../types/phase5';
import { httpClient } from './httpClient';

export const checkoutService = {
  async getQuote(payload: {
    addressId?: number | null;
    couponCode?: string | null;
    redeemPoints?: number | null;
  }): Promise<ApiResponse<CheckoutQuoteResponse>> {
    const res = await httpClient.post<ApiResponse<CheckoutQuoteResponse>>(
      '/customer/checkout/quote',
      payload
    );
    return res.data;
  },

  async listCoupons(restaurantId?: number): Promise<ApiResponse<CouponSummaryView[]>> {
    const res = await httpClient.get<ApiResponse<CouponSummaryView[]>>('/customer/checkout/coupons', {
      params: restaurantId ? { restaurantId } : undefined,
    });
    return res.data;
  },
};
