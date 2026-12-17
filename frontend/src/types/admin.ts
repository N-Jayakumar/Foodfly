import type { RoleCode, UserStatus } from './auth';

export interface PaginationMeta {
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface AdminUserListParams {
  page?: number;
  size?: number;
  role?: RoleCode | '';
  status?: UserStatus | '';
  search?: string;
}

export interface AdminAuditLogItem {
  id: number;
  actorUserId?: number | null;
  actorRole?: string | null;
  action: string;
  entityType: string;
  entityId: string;
  ipAddress?: string | null;
  detailsJson?: string | null;
  createdAt: string;
}
