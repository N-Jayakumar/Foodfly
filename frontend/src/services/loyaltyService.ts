import type { ApiResponse } from '../types/api';
import { httpClient } from './httpClient';

export interface LoyaltyConfigView {
  pointsPer100Inr: number;
  redeemValuePaisePerPoint: number;
  minRedeemPoints: number;
  active: boolean;
  maxRedeemPercent?: number;
  pointsExpiryDays?: number;
  silverThreshold?: number;
  goldThreshold?: number;
  platinumThreshold?: number;
  silverMultiplierPct?: number;
  goldMultiplierPct?: number;
  platinumMultiplierPct?: number;
}

export interface LoyaltyTransactionView {
  id: number;
  orderNumber?: string | null;
  transactionType: string;
  points: number;
  description: string;
  expiresAt?: string | null;
  expired?: boolean;
  createdAt: string;
}

export interface CustomerRewardsSummary {
  pointsBalance: number;
  lifetimePoints: number;
  totalEarned?: number;
  totalRedeemed?: number;
  expiringSoonPoints?: number;
  tier: string;
  nextTier?: string | null;
  pointsToNextTier?: number;
  multiplierPct?: number;
  pointsValueInr: number;
  config: LoyaltyConfigView;
  transactions: LoyaltyTransactionView[];
}

export interface AdminLoyaltyAccountView {
  userId: number;
  fullName: string;
  email: string;
  pointsBalance: number;
  lifetimePoints: number;
  tier: string;
  updatedAt: string;
}

export interface AdminLoyaltyTransactionView {
  id: number;
  userId: number;
  userEmail: string;
  orderNumber?: string | null;
  transactionType: string;
  points: number;
  description: string;
  createdAt: string;
}

export const loyaltyService = {
  async getCustomerRewards(): Promise<ApiResponse<CustomerRewardsSummary>> {
    const res = await httpClient.get<ApiResponse<CustomerRewardsSummary>>('/customer/rewards');
    return res.data;
  },

  async getAdminConfig(): Promise<ApiResponse<LoyaltyConfigView>> {
    const res = await httpClient.get<ApiResponse<LoyaltyConfigView>>('/admin/rewards/config');
    return res.data;
  },

  async updateAdminConfig(payload: LoyaltyConfigView): Promise<ApiResponse<LoyaltyConfigView>> {
    const res = await httpClient.put<ApiResponse<LoyaltyConfigView>>(
      '/admin/rewards/config',
      payload
    );
    return res.data;
  },

  async listAdminAccounts(): Promise<ApiResponse<AdminLoyaltyAccountView[]>> {
    const res = await httpClient.get<ApiResponse<AdminLoyaltyAccountView[]>>('/admin/rewards/accounts');
    return res.data;
  },

  async listAdminTransactions(): Promise<ApiResponse<AdminLoyaltyTransactionView[]>> {
    const res = await httpClient.get<ApiResponse<AdminLoyaltyTransactionView[]>>('/admin/rewards/transactions');
    return res.data;
  },

  async adjustCustomerPoints(payload: {
    userId: number;
    pointsDelta: number;
    reason: string;
  }): Promise<ApiResponse<AdminLoyaltyAccountView>> {
    const res = await httpClient.post<ApiResponse<AdminLoyaltyAccountView>>(
      '/admin/rewards/adjust',
      payload
    );
    return res.data;
  },

  async expireStalePoints(): Promise<ApiResponse<{ expiredEntries: number }>> {
    const res = await httpClient.post<ApiResponse<{ expiredEntries: number }>>('/admin/rewards/expire-stale');
    return res.data;
  },
};
