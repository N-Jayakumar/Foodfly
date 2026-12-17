import type { ApiResponse } from '../types/api';
import type {
  NotificationInboxResponse,
  NotificationPreferencesView,
  NotificationView,
  OrderTrackingLocationView,
  ScheduledOrderView,
} from '../types/phase9';
import { httpClient } from './httpClient';

export const realtimeService = {
  async getNotifications(params?: {
    unreadOnly?: boolean;
    page?: number;
    size?: number;
  }): Promise<ApiResponse<NotificationInboxResponse>> {
    const res = await httpClient.get<ApiResponse<NotificationInboxResponse>>('/notifications', {
      params,
    });
    return res.data;
  },

  async markNotificationRead(id: number): Promise<ApiResponse<NotificationView>> {
    const res = await httpClient.patch<ApiResponse<NotificationView>>(`/notifications/${id}/read`);
    return res.data;
  },

  async markAllNotificationsRead(): Promise<ApiResponse<{ updatedCount: number }>> {
    const res = await httpClient.patch<ApiResponse<{ updatedCount: number }>>('/notifications/read-all');
    return res.data;
  },

  async deleteNotification(id: number): Promise<ApiResponse<null>> {
    const res = await httpClient.delete<ApiResponse<null>>(`/notifications/${id}`);
    return res.data;
  },

  async clearAllNotifications(): Promise<ApiResponse<{ deletedCount: number }>> {
    const res = await httpClient.delete<ApiResponse<{ deletedCount: number }>>('/notifications');
    return res.data;
  },

  async getNotificationPreferences(): Promise<ApiResponse<NotificationPreferencesView>> {
    const res = await httpClient.get<ApiResponse<NotificationPreferencesView>>(
      '/notifications/preferences'
    );
    return res.data;
  },

  async updateNotificationPreferences(payload: {
    orderUpdates: boolean;
    paymentUpdates: boolean;
    deliveryUpdates: boolean;
    promotionalOffers: boolean;
  }): Promise<ApiResponse<NotificationPreferencesView>> {
    const res = await httpClient.put<ApiResponse<NotificationPreferencesView>>(
      '/notifications/preferences',
      payload
    );
    return res.data;
  },

  async updatePartnerGps(
    assignmentId: number,
    latitude: number,
    longitude: number,
    accuracyMeters?: number
  ): Promise<ApiResponse<OrderTrackingLocationView>> {
    const res = await httpClient.post<ApiResponse<OrderTrackingLocationView>>(
      `/delivery/assignments/${assignmentId}/location`,
      { latitude, longitude, accuracyMeters }
    );
    return res.data;
  },

  async getCustomerOrderTracking(orderId: number): Promise<ApiResponse<OrderTrackingLocationView>> {
    const res = await httpClient.get<ApiResponse<OrderTrackingLocationView>>(
      `/customer/orders/${orderId}/tracking`
    );
    return res.data;
  },

  async smartAssignOrder(orderId: number): Promise<ApiResponse<unknown>> {
    const res = await httpClient.post<ApiResponse<unknown>>(`/admin/orders/${orderId}/smart-assign`);
    return res.data;
  },

  async listScheduledOrders(): Promise<ApiResponse<ScheduledOrderView[]>> {
    const res = await httpClient.get<ApiResponse<ScheduledOrderView[]>>('/customer/scheduled-orders');
    return res.data;
  },

  async createScheduledOrder(payload: {
    restaurantId: number;
    addressId: number;
    scheduledFor: string;
    items: { foodItemId: number; quantity: number }[];
    couponCode?: string;
    customerInstructions?: string;
  }): Promise<ApiResponse<ScheduledOrderView>> {
    const res = await httpClient.post<ApiResponse<ScheduledOrderView>>(
      '/customer/scheduled-orders',
      payload
    );
    return res.data;
  },

  async cancelScheduledOrder(id: number): Promise<ApiResponse<ScheduledOrderView>> {
    const res = await httpClient.delete<ApiResponse<ScheduledOrderView>>(
      `/customer/scheduled-orders/${id}`
    );
    return res.data;
  },
};
