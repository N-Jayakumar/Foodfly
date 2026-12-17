import type { ApiResponse } from '../types/api';
import type {
  PaymentStatusView,
  PaymentVerificationResponse,
  RazorpayClientConfigResponse,
  RazorpayOrderCreatedResponse,
} from '../types/phase5';
import { httpClient } from './httpClient';

export const paymentService = {
  async getRazorpayConfig(): Promise<ApiResponse<RazorpayClientConfigResponse>> {
    const res = await httpClient.get<ApiResponse<RazorpayClientConfigResponse>>(
      '/customer/payments/razorpay/config'
    );
    return res.data;
  },

  async createRazorpayOrder(payload: {
    addressId: number;
    couponCode?: string | null;
    redeemPoints?: number | null;
    idempotencyKey: string;
  }): Promise<ApiResponse<RazorpayOrderCreatedResponse>> {
    const res = await httpClient.post<ApiResponse<RazorpayOrderCreatedResponse>>(
      '/customer/payments/razorpay/order',
      payload
    );
    return res.data;
  },

  async verifyRazorpayPayment(payload: {
    razorpayOrderId: string;
    razorpayPaymentId: string;
    razorpaySignature: string;
  }): Promise<ApiResponse<PaymentVerificationResponse>> {
    const res = await httpClient.post<ApiResponse<PaymentVerificationResponse>>(
      '/customer/payments/razorpay/verify',
      payload
    );
    return res.data;
  },

  async markFailed(paymentId: number, reason?: string): Promise<ApiResponse<PaymentStatusView>> {
    const res = await httpClient.post<ApiResponse<PaymentStatusView>>(
      `/customer/payments/${paymentId}/fail`,
      { reason }
    );
    return res.data;
  },

  async markCancelled(paymentId: number, reason?: string): Promise<ApiResponse<PaymentStatusView>> {
    const res = await httpClient.post<ApiResponse<PaymentStatusView>>(
      `/customer/payments/${paymentId}/cancel`,
      { reason }
    );
    return res.data;
  },

  async getStatus(paymentId: number): Promise<ApiResponse<PaymentStatusView>> {
    const res = await httpClient.get<ApiResponse<PaymentStatusView>>(
      `/customer/payments/${paymentId}`
    );
    return res.data;
  },
};
