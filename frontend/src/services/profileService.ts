import type { ApiResponse } from '../types/api';
import type {
  ChangePasswordPayload,
  UpdateProfilePayload,
  UserProfileSummary,
} from '../types/auth';
import { httpClient } from './httpClient';

export const profileService = {
  async getMyProfile(): Promise<ApiResponse<UserProfileSummary>> {
    const res = await httpClient.get<ApiResponse<UserProfileSummary>>('/users/me');
    return res.data;
  },

  async updateMyProfile(
    payload: UpdateProfilePayload
  ): Promise<ApiResponse<UserProfileSummary>> {
    const res = await httpClient.put<ApiResponse<UserProfileSummary>>(
      '/users/me/profile',
      payload
    );
    return res.data;
  },

  async changePassword(payload: ChangePasswordPayload): Promise<ApiResponse<null>> {
    const res = await httpClient.put<ApiResponse<null>>('/users/me/password', payload);
    return res.data;
  },

  async checkRestaurantOperationalGate(): Promise<
    ApiResponse<{ userId: number; status: string; operationsUnlocked: boolean }>
  > {
    const res = await httpClient.get<
      ApiResponse<{ userId: number; status: string; operationsUnlocked: boolean }>
    >('/restaurant/operations/status');
    return res.data;
  },

  async checkDeliveryAssignmentGate(): Promise<
    ApiResponse<{ userId: number; status: string; assignmentsUnlocked: boolean }>
  > {
    const res = await httpClient.get<
      ApiResponse<{ userId: number; status: string; assignmentsUnlocked: boolean }>
    >('/delivery/assignments/eligibility');
    return res.data;
  },
};
