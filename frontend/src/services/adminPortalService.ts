import type { ApiResponse } from '../types/api';
import type { UserStatus } from '../types/auth';
import type { OrderStatus, PaymentStatus } from '../types/phase5';
import type {
  AdminAnalyticsResponse,
  AdminCouponPayload,
  AdminCouponView,
  AdminDeliveryPartnerView,
  AdminOrderDetailView,
  AdminOverviewResponse,
  AdminPaymentView,
  AdminRefundView,
  AdminSupportTicketView,
  PagedAdminOrdersResponse,
  SupportTicketStatus,
} from '../types/phase8';
import { httpClient } from './httpClient';

export const adminPortalService = {
  async getOverview(params?: { from?: string; to?: string }): Promise<ApiResponse<AdminOverviewResponse>> {
    const res = await httpClient.get<ApiResponse<AdminOverviewResponse>>('/admin/overview', {
      params: {
        from: params?.from || undefined,
        to: params?.to || undefined,
      },
    });
    return res.data;
  },

  async listDeliveryPartners(status?: UserStatus | ''): Promise<ApiResponse<AdminDeliveryPartnerView[]>> {
    const res = await httpClient.get<ApiResponse<AdminDeliveryPartnerView[]>>('/admin/delivery-partners', {
      params: { status: status || undefined },
    });
    return res.data;
  },

  async listOrders(params: {
    status?: OrderStatus | '';
    search?: string;
    from?: string;
    to?: string;
    page?: number;
    size?: number;
  }): Promise<ApiResponse<PagedAdminOrdersResponse>> {
    const res = await httpClient.get<ApiResponse<PagedAdminOrdersResponse>>('/admin/orders', {
      params: {
        status: params.status || undefined,
        search: params.search || undefined,
        from: params.from || undefined,
        to: params.to || undefined,
        page: params.page ?? 0,
        size: params.size ?? 15,
      },
    });
    return res.data;
  },

  async getOrderDetail(orderId: number): Promise<ApiResponse<AdminOrderDetailView>> {
    const res = await httpClient.get<ApiResponse<AdminOrderDetailView>>(`/admin/orders/${orderId}`);
    return res.data;
  },

  async listPayments(status?: PaymentStatus | ''): Promise<ApiResponse<AdminPaymentView[]>> {
    const res = await httpClient.get<ApiResponse<AdminPaymentView[]>>('/admin/payments', {
      params: { status: status || undefined },
    });
    return res.data;
  },

  async listRefunds(): Promise<ApiResponse<AdminRefundView[]>> {
    const res = await httpClient.get<ApiResponse<AdminRefundView[]>>('/admin/refunds');
    return res.data;
  },

  async createRefund(payload: {
    orderId: number;
    reason: string;
    amountPaise?: number;
  }): Promise<ApiResponse<AdminRefundView>> {
    const res = await httpClient.post<ApiResponse<AdminRefundView>>('/admin/refunds', payload);
    return res.data;
  },

  async decideRefund(
    refundId: number,
    payload: { approve: boolean; adminNotes?: string; gatewayRefundId?: string }
  ): Promise<ApiResponse<AdminRefundView>> {
    const res = await httpClient.patch<ApiResponse<AdminRefundView>>(
      `/admin/refunds/${refundId}/decision`,
      payload
    );
    return res.data;
  },

  async listCoupons(): Promise<ApiResponse<AdminCouponView[]>> {
    const res = await httpClient.get<ApiResponse<AdminCouponView[]>>('/admin/coupons');
    return res.data;
  },

  async createCoupon(payload: AdminCouponPayload): Promise<ApiResponse<AdminCouponView>> {
    const res = await httpClient.post<ApiResponse<AdminCouponView>>('/admin/coupons', payload);
    return res.data;
  },

  async updateCoupon(couponId: number, payload: AdminCouponPayload): Promise<ApiResponse<AdminCouponView>> {
    const res = await httpClient.put<ApiResponse<AdminCouponView>>(`/admin/coupons/${couponId}`, payload);
    return res.data;
  },

  async updateCouponStatus(couponId: number, active: boolean): Promise<ApiResponse<AdminCouponView>> {
    const res = await httpClient.patch<ApiResponse<AdminCouponView>>(`/admin/coupons/${couponId}/status`, {
      active,
    });
    return res.data;
  },

  async listSupportTickets(status?: SupportTicketStatus | ''): Promise<ApiResponse<AdminSupportTicketView[]>> {
    const res = await httpClient.get<ApiResponse<AdminSupportTicketView[]>>('/admin/support-tickets', {
      params: { status: status || undefined },
    });
    return res.data;
  },

  async updateSupportTicket(
    ticketId: number,
    payload: {
      status: SupportTicketStatus;
      assignedAdminId?: number;
      adminNotes?: string;
      resolutionNotes?: string;
    }
  ): Promise<ApiResponse<AdminSupportTicketView>> {
    const res = await httpClient.patch<ApiResponse<AdminSupportTicketView>>(
      `/admin/support-tickets/${ticketId}`,
      payload
    );
    return res.data;
  },

  async getAnalytics(params?: { from?: string; to?: string }): Promise<ApiResponse<AdminAnalyticsResponse>> {
    const res = await httpClient.get<ApiResponse<AdminAnalyticsResponse>>('/admin/analytics', {
      params: {
        from: params?.from || undefined,
        to: params?.to || undefined,
      },
    });
    return res.data;
  },
};
