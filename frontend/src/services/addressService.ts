import type { AddressFormPayload, AddressItem } from '../types/address';
import type { ApiResponse } from '../types/api';
import { httpClient } from './httpClient';

export const addressService = {
  async listAddresses(): Promise<ApiResponse<AddressItem[]>> {
    const res = await httpClient.get<ApiResponse<AddressItem[]>>('/customer/addresses');
    return res.data;
  },

  async createAddress(payload: AddressFormPayload): Promise<ApiResponse<AddressItem>> {
    const res = await httpClient.post<ApiResponse<AddressItem>>('/customer/addresses', payload);
    return res.data;
  },

  async updateAddress(
    id: number,
    payload: AddressFormPayload
  ): Promise<ApiResponse<AddressItem>> {
    const res = await httpClient.put<ApiResponse<AddressItem>>(
      `/customer/addresses/${id}`,
      payload
    );
    return res.data;
  },

  async setDefaultAddress(id: number): Promise<ApiResponse<AddressItem>> {
    const res = await httpClient.patch<ApiResponse<AddressItem>>(
      `/customer/addresses/${id}/default`
    );
    return res.data;
  },

  async deleteAddress(id: number): Promise<ApiResponse<null>> {
    const res = await httpClient.delete<ApiResponse<null>>(`/customer/addresses/${id}`);
    return res.data;
  },
};
