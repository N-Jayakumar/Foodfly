import type { ApiResponse } from '../types/api';
import { httpClient } from './httpClient';

export interface MediaUploadResult {
  url: string;
  filename: string;
  folder: string;
  contentType: string;
  sizeBytes: number;
}

export const mediaService = {
  async uploadImage(
    folder: 'restaurants' | 'categories' | 'foods',
    file: File
  ): Promise<ApiResponse<MediaUploadResult>> {
    const formData = new FormData();
    formData.append('folder', folder);
    formData.append('file', file);

    const res = await httpClient.post<ApiResponse<MediaUploadResult>>('/media/upload', formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
    });
    return res.data;
  },
};
