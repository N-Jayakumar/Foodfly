import type { ApiResponse } from '../types/api';
import type { HealthDetailMode, HealthStatusData } from '../types/health';
import { httpClient } from './httpClient';

export const healthService = {
  async fetchHealth(detail: HealthDetailMode = 'full'): Promise<ApiResponse<HealthStatusData>> {
    const response = await httpClient.get<ApiResponse<HealthStatusData>>('/health', {
      params: { detail },
    });
    return response.data;
  },
};
