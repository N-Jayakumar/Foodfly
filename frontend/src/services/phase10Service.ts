import type { ApiResponse } from '../types/api';
import type { AdminRefundView, AdminSupportTicketView } from '../types/phase8';
import { httpClient } from './httpClient';

export interface OrderReviewView {
  id: number;
  orderId: number;
  orderNumber: string;
  restaurantId: number;
  restaurantName: string;
  customerName: string;
  rating: number;
  comment?: string | null;
  createdAt: string;
}

export const phase10Service = {
  async getOrderReview(orderId: number): Promise<ApiResponse<OrderReviewView | null>> {
    const res = await httpClient.get<ApiResponse<OrderReviewView | null>>(
      `/customer/orders/${orderId}/review`
    );
    return res.data;
  },

  async submitOrderReview(
    orderId: number,
    payload: { rating: number; comment?: string }
  ): Promise<ApiResponse<OrderReviewView>> {
    const res = await httpClient.post<ApiResponse<OrderReviewView>>(
      `/customer/orders/${orderId}/review`,
      payload
    );
    return res.data;
  },

  async listRestaurantReviews(restaurantId: number): Promise<ApiResponse<OrderReviewView[]>> {
    const res = await httpClient.get<ApiResponse<OrderReviewView[]>>(
      `/restaurants/${restaurantId}/reviews`
    );
    return res.data;
  },

  async listMySupportTickets(): Promise<ApiResponse<AdminSupportTicketView[]>> {
    const res = await httpClient.get<ApiResponse<AdminSupportTicketView[]>>('/customer/support-tickets');
    return res.data;
  },

  async createSupportTicket(payload: {
    orderId?: number;
    subject: string;
    description: string;
    category?: string;
    priority?: string;
  }): Promise<ApiResponse<AdminSupportTicketView>> {
    const res = await httpClient.post<ApiResponse<AdminSupportTicketView>>(
      '/customer/support-tickets',
      payload
    );
    return res.data;
  },

  async listMyRefunds(): Promise<ApiResponse<AdminRefundView[]>> {
    const res = await httpClient.get<ApiResponse<AdminRefundView[]>>('/customer/refunds');
    return res.data;
  },

  async requestRefund(payload: {
    orderId: number;
    reason: string;
    amountPaise?: number;
  }): Promise<ApiResponse<AdminRefundView>> {
    const res = await httpClient.post<ApiResponse<AdminRefundView>>('/customer/refunds', payload);
    return res.data;
  },
};
