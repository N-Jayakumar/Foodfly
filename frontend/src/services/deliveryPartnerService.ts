import type { ApiResponse } from '../types/api';
import type {
  DeliveryAssignmentView,
  DeliveryAvailabilityStatus,
  DeliveryDashboardResponse,
  DeliveryEarningsSummaryResponse,
} from '../types/phase7';
import { httpClient } from './httpClient';

export const deliveryPartnerService = {
  async getDashboard(): Promise<ApiResponse<DeliveryDashboardResponse>> {
    const res = await httpClient.get<ApiResponse<DeliveryDashboardResponse>>('/delivery/dashboard');
    return res.data;
  },

  async updateAvailability(
    status: DeliveryAvailabilityStatus
  ): Promise<ApiResponse<{ availabilityStatus: DeliveryAvailabilityStatus }>> {
    const res = await httpClient.patch<ApiResponse<{ availabilityStatus: DeliveryAvailabilityStatus }>>(
      '/delivery/availability',
      { status }
    );
    return res.data;
  },

  async listAssignments(): Promise<ApiResponse<DeliveryAssignmentView[]>> {
    const res = await httpClient.get<ApiResponse<DeliveryAssignmentView[]>>('/delivery/assignments');
    return res.data;
  },

  async acceptAssignment(assignmentId: number): Promise<ApiResponse<DeliveryAssignmentView>> {
    const res = await httpClient.post<ApiResponse<DeliveryAssignmentView>>(
      `/delivery/assignments/${assignmentId}/accept`
    );
    return res.data;
  },

  async rejectAssignment(
    assignmentId: number,
    reason?: string
  ): Promise<ApiResponse<DeliveryAssignmentView>> {
    const res = await httpClient.post<ApiResponse<DeliveryAssignmentView>>(
      `/delivery/assignments/${assignmentId}/reject`,
      { reason: reason || undefined }
    );
    return res.data;
  },

  async markPickedUp(assignmentId: number): Promise<ApiResponse<DeliveryAssignmentView>> {
    const res = await httpClient.post<ApiResponse<DeliveryAssignmentView>>(
      `/delivery/assignments/${assignmentId}/pickup`
    );
    return res.data;
  },

  async markDelivered(
    assignmentId: number,
    reason?: string,
    codCashCollected?: boolean
  ): Promise<ApiResponse<DeliveryAssignmentView>> {
    const res = await httpClient.post<ApiResponse<DeliveryAssignmentView>>(
      `/delivery/assignments/${assignmentId}/deliver`,
      {
        reason: reason || undefined,
        ...(codCashCollected !== undefined ? { codCashCollected } : {}),
      }
    );
    return res.data;
  },

  async markFailed(
    assignmentId: number,
    reason?: string
  ): Promise<ApiResponse<DeliveryAssignmentView>> {
    const res = await httpClient.post<ApiResponse<DeliveryAssignmentView>>(
      `/delivery/assignments/${assignmentId}/fail`,
      { reason: reason || undefined }
    );
    return res.data;
  },

  async markCancelled(
    assignmentId: number,
    reason?: string
  ): Promise<ApiResponse<DeliveryAssignmentView>> {
    const res = await httpClient.post<ApiResponse<DeliveryAssignmentView>>(
      `/delivery/assignments/${assignmentId}/cancel`,
      { reason: reason || undefined }
    );
    return res.data;
  },

  async getHistory(): Promise<ApiResponse<DeliveryAssignmentView[]>> {
    const res = await httpClient.get<ApiResponse<DeliveryAssignmentView[]>>('/delivery/history');
    return res.data;
  },

  async getEarnings(): Promise<ApiResponse<DeliveryEarningsSummaryResponse>> {
    const res = await httpClient.get<ApiResponse<DeliveryEarningsSummaryResponse>>('/delivery/earnings');
    return res.data;
  },
};
