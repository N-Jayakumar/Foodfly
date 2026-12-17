import type { ApiResponse } from '../types/api';
import type { OrderDetailView, OrderSummaryView, ReorderResult } from '../types/phase5';
import { httpClient } from './httpClient';

export const orderService = {
  async listMyOrders(): Promise<ApiResponse<OrderSummaryView[]>> {
    const res = await httpClient.get<ApiResponse<OrderSummaryView[]>>('/customer/orders');
    return res.data;
  },

  async getOrderDetail(orderId: number): Promise<ApiResponse<OrderDetailView>> {
    const res = await httpClient.get<ApiResponse<OrderDetailView>>(`/customer/orders/${orderId}`);
    return res.data;
  },

  async reorder(orderId: number): Promise<ApiResponse<ReorderResult>> {
    const res = await httpClient.post<ApiResponse<ReorderResult>>(`/customer/orders/${orderId}/reorder`);
    return res.data;
  },

  async cancelOrder(
    orderId: number,
    reason?: string,
    explanation?: string
  ): Promise<ApiResponse<OrderDetailView>> {
    const res = await httpClient.post<ApiResponse<OrderDetailView>>(
      `/customer/orders/${orderId}/cancel`,
      {
        reason: reason?.trim() || undefined,
        explanation: explanation?.trim() || undefined,
      }
    );
    return res.data;
  },

  async placeCodOrder(payload: {
    addressId: number;
    couponCode?: string | null;
    customerInstructions?: string | null;
    redeemPoints?: number | null;
    idempotencyKey: string;
  }): Promise<ApiResponse<OrderDetailView>> {
    const res = await httpClient.post<ApiResponse<OrderDetailView>>('/customer/orders/cod', payload);
    return res.data;
  },
};
