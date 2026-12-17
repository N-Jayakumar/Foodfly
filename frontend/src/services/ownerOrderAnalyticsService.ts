import type { ApiResponse } from '../types/api';
import type { OrderStatus } from '../types/phase5';
import type {
  OwnerAnalyticsResponse,
  OwnerDashboardOverview,
  OwnerOrderDetail,
  PagedOwnerOrdersResponse,
} from '../types/phase6';
import { httpClient } from './httpClient';

export const ownerOrderAnalyticsService = {
  async getOverview(restaurantId: number): Promise<ApiResponse<OwnerDashboardOverview>> {
    const res = await httpClient.get<ApiResponse<OwnerDashboardOverview>>(
      `/owner/restaurants/${restaurantId}/overview`
    );
    return res.data;
  },

  async getAnalytics(restaurantId: number): Promise<ApiResponse<OwnerAnalyticsResponse>> {
    const res = await httpClient.get<ApiResponse<OwnerAnalyticsResponse>>(
      `/owner/restaurants/${restaurantId}/analytics`
    );
    return res.data;
  },

  async listOrders(
    restaurantId: number,
    params: {
      status?: OrderStatus | '';
      search?: string;
      sortBy?: string;
      page?: number;
      size?: number;
    }
  ): Promise<ApiResponse<PagedOwnerOrdersResponse>> {
    const res = await httpClient.get<ApiResponse<PagedOwnerOrdersResponse>>(
      `/owner/restaurants/${restaurantId}/orders`,
      {
        params: {
          status: params.status || undefined,
          search: params.search || undefined,
          sortBy: params.sortBy || 'newest',
          page: params.page ?? 0,
          size: params.size ?? 10,
        },
      }
    );
    return res.data;
  },

  async getOrderDetail(
    restaurantId: number,
    orderId: number
  ): Promise<ApiResponse<OwnerOrderDetail>> {
    const res = await httpClient.get<ApiResponse<OwnerOrderDetail>>(
      `/owner/restaurants/${restaurantId}/orders/${orderId}`
    );
    return res.data;
  },

  async transitionStatus(
    restaurantId: number,
    orderId: number,
    payload: { targetStatus: OrderStatus; notes?: string }
  ): Promise<ApiResponse<OwnerOrderDetail>> {
    const res = await httpClient.patch<ApiResponse<OwnerOrderDetail>>(
      `/owner/restaurants/${restaurantId}/orders/${orderId}/status`,
      payload
    );
    return res.data;
  },
};
