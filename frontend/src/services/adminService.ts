import type { AdminAuditLogItem, AdminUserListParams, PaginationMeta } from '../types/admin';
import type { ApiResponse } from '../types/api';
import type { UserProfileSummary, UserStatus } from '../types/auth';
import { httpClient } from './httpClient';

export const adminService = {
  async listUsers(
    params: AdminUserListParams
  ): Promise<ApiResponse<UserProfileSummary[]> & { meta?: PaginationMeta }> {
    const res = await httpClient.get<
      ApiResponse<UserProfileSummary[]> & { meta?: PaginationMeta }
    >('/admin/users', {
      params: {
        page: params.page ?? 0,
        size: params.size ?? 15,
        ...(params.role ? { role: params.role } : {}),
        ...(params.status ? { status: params.status } : {}),
        ...(params.search?.trim() ? { search: params.search.trim() } : {}),
      },
    });
    return res.data;
  },

  async getUserDetail(userId: number): Promise<ApiResponse<UserProfileSummary>> {
    const res = await httpClient.get<ApiResponse<UserProfileSummary>>(`/admin/users/${userId}`);
    return res.data;
  },

  async updateUserStatus(
    userId: number,
    status: UserStatus,
    reason?: string
  ): Promise<ApiResponse<UserProfileSummary>> {
    const res = await httpClient.patch<ApiResponse<UserProfileSummary>>(
      `/admin/users/${userId}/status`,
      { status, reason }
    );
    return res.data;
  },

  async decideOnboarding(
    userId: number,
    decision: 'APPROVE' | 'REJECT',
    notes?: string
  ): Promise<ApiResponse<UserProfileSummary>> {
    const res = await httpClient.patch<ApiResponse<UserProfileSummary>>(
      `/admin/users/${userId}/approval`,
      { decision, notes }
    );
    return res.data;
  },

  async listAuditLogs(page = 0, size = 20): Promise<ApiResponse<AdminAuditLogItem[]>> {
    const res = await httpClient.get<ApiResponse<AdminAuditLogItem[]>>('/admin/audit-logs', {
      params: { page, size },
    });
    return res.data;
  },
};
