import type { ApiResponse } from '../types/api';
import type {
  AuthTokenResponse,
  CustomerRegisterPayload,
  DeliveryPartnerRegisterPayload,
  ForgotPasswordResponse,
  LoginPayload,
  RestaurantOwnerRegisterPayload,
  UserProfileSummary,
} from '../types/auth';
import { httpClient } from './httpClient';

export const authService = {
  async registerCustomer(
    payload: CustomerRegisterPayload
  ): Promise<ApiResponse<UserProfileSummary>> {
    const res = await httpClient.post<ApiResponse<UserProfileSummary>>(
      '/auth/register/customer',
      payload
    );
    return res.data;
  },

  async registerRestaurantOwner(
    payload: RestaurantOwnerRegisterPayload
  ): Promise<ApiResponse<UserProfileSummary>> {
    const res = await httpClient.post<ApiResponse<UserProfileSummary>>(
      '/auth/register/restaurant-owner',
      payload
    );
    return res.data;
  },

  async registerDeliveryPartner(
    payload: DeliveryPartnerRegisterPayload
  ): Promise<ApiResponse<UserProfileSummary>> {
    const res = await httpClient.post<ApiResponse<UserProfileSummary>>(
      '/auth/register/delivery-partner',
      payload
    );
    return res.data;
  },

  async login(payload: LoginPayload): Promise<ApiResponse<AuthTokenResponse>> {
    const res = await httpClient.post<ApiResponse<AuthTokenResponse>>('/auth/login', payload);
    return res.data;
  },

  async logout(refreshToken?: string): Promise<void> {
    await httpClient.post('/auth/logout', { refreshToken: refreshToken ?? null });
  },

  async forgotPassword(email: string): Promise<ApiResponse<ForgotPasswordResponse>> {
    const res = await httpClient.post<ApiResponse<ForgotPasswordResponse>>(
      '/auth/forgot-password',
      { email }
    );
    return res.data;
  },

  async resetPassword(token: string, newPassword: string): Promise<ApiResponse<null>> {
    const res = await httpClient.post<ApiResponse<null>>('/auth/reset-password', {
      token,
      newPassword,
    });
    return res.data;
  },
};
