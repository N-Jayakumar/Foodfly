import type { PaginationMeta } from '../types/admin';
import type { ApiResponse } from '../types/api';
import type {
  RestaurantApprovalStatus,
  RestaurantDetailPayload,
  RestaurantItem,
} from '../types/restaurant';
import { httpClient } from './httpClient';

export const adminRestaurantService = {
  async listRestaurants(params: {
    page?: number;
    size?: number;
    approvalStatus?: RestaurantApprovalStatus | '';
    active?: '' | 'true' | 'false';
    search?: string;
  }): Promise<ApiResponse<RestaurantItem[]> & { meta?: PaginationMeta }> {
    const res = await httpClient.get<ApiResponse<RestaurantItem[]> & { meta?: PaginationMeta }>(
      '/admin/restaurants',
      {
        params: {
          page: params.page ?? 0,
          size: params.size ?? 15,
          ...(params.approvalStatus ? { approvalStatus: params.approvalStatus } : {}),
          ...(params.active ? { active: params.active === 'true' } : {}),
          ...(params.search?.trim() ? { search: params.search.trim() } : {}),
        },
      }
    );
    return res.data;
  },

  async getRestaurantDetail(restaurantId: number): Promise<ApiResponse<RestaurantDetailPayload>> {
    const res = await httpClient.get<ApiResponse<RestaurantDetailPayload>>(
      `/admin/restaurants/${restaurantId}`
    );
    return res.data;
  },

  async decideApproval(
    restaurantId: number,
    decision: 'APPROVE' | 'REJECT',
    notes?: string
  ): Promise<ApiResponse<RestaurantItem>> {
    const res = await httpClient.patch<ApiResponse<RestaurantItem>>(
      `/admin/restaurants/${restaurantId}/approval`,
      { decision, notes }
    );
    return res.data;
  },

  async updateActiveStatus(
    restaurantId: number,
    active: boolean,
    notes?: string
  ): Promise<ApiResponse<RestaurantItem>> {
    const res = await httpClient.patch<ApiResponse<RestaurantItem>>(
      `/admin/restaurants/${restaurantId}/status`,
      { active, notes }
    );
    return res.data;
  },
};
