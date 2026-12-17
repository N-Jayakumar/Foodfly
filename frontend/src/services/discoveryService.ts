import type { PaginationMeta } from '../types/admin';
import type { ApiResponse } from '../types/api';
import type {
  CustomerHomePayload,
  DietaryType,
  FoodItem,
  FoodSortOption,
  PriceQuoteResponse,
  RestaurantDetailPayload,
  RestaurantItem,
  RestaurantSortOption,
  SearchSuggestionsPayload,
} from '../types/restaurant';
import { httpClient } from './httpClient';

export const discoveryService = {
  async getHomeFeed(): Promise<ApiResponse<CustomerHomePayload>> {
    const res = await httpClient.get<ApiResponse<CustomerHomePayload>>('/discovery/home');
    return res.data;
  },

  async getSuggestions(q: string, limit = 5): Promise<ApiResponse<SearchSuggestionsPayload>> {
    const res = await httpClient.get<ApiResponse<SearchSuggestionsPayload>>(
      '/discovery/suggestions',
      { params: { q: q.trim(), limit } }
    );
    return res.data;
  },

  async listRestaurants(params: {
    page?: number;
    size?: number;
    search?: string;
    cuisine?: string;
    locality?: string;
    openOnly?: boolean;
    minRating?: number;
    maxDeliveryMinutes?: number;
    sortBy?: RestaurantSortOption;
  }): Promise<ApiResponse<RestaurantItem[]> & { meta?: PaginationMeta }> {
    const res = await httpClient.get<ApiResponse<RestaurantItem[]> & { meta?: PaginationMeta }>(
      '/discovery/restaurants',
      {
        params: {
          page: params.page ?? 0,
          size: params.size ?? 12,
          ...(params.search?.trim() ? { search: params.search.trim() } : {}),
          ...(params.cuisine?.trim() ? { cuisine: params.cuisine.trim() } : {}),
          ...(params.locality?.trim() ? { locality: params.locality.trim() } : {}),
          ...(params.openOnly ? { openOnly: true } : {}),
          ...(params.minRating ? { minRating: params.minRating } : {}),
          ...(params.maxDeliveryMinutes ? { maxDeliveryMinutes: params.maxDeliveryMinutes } : {}),
          ...(params.sortBy && params.sortBy !== 'recommended' ? { sortBy: params.sortBy } : {}),
        },
      }
    );
    return res.data;
  },

  async searchFoods(params: {
    page?: number;
    size?: number;
    search?: string;
    cuisine?: string;
    dietaryType?: DietaryType | '';
    availableOnly?: boolean;
    discountedOnly?: boolean;
    bestsellerOnly?: boolean;
    minPrice?: number;
    maxPrice?: number;
    minRating?: number;
    maxDeliveryMinutes?: number;
    openOnly?: boolean;
    sortBy?: FoodSortOption;
  }): Promise<ApiResponse<FoodItem[]> & { meta?: PaginationMeta }> {
    const res = await httpClient.get<ApiResponse<FoodItem[]> & { meta?: PaginationMeta }>(
      '/discovery/foods',
      {
        params: {
          page: params.page ?? 0,
          size: params.size ?? 12,
          ...(params.search?.trim() ? { search: params.search.trim() } : {}),
          ...(params.cuisine?.trim() ? { cuisine: params.cuisine.trim() } : {}),
          ...(params.dietaryType ? { dietaryType: params.dietaryType } : {}),
          ...(params.availableOnly ? { availableOnly: true } : {}),
          ...(params.discountedOnly ? { discountedOnly: true } : {}),
          ...(params.bestsellerOnly ? { bestsellerOnly: true } : {}),
          ...(params.minPrice !== undefined && params.minPrice > 0 ? { minPrice: params.minPrice } : {}),
          ...(params.maxPrice !== undefined && params.maxPrice > 0 ? { maxPrice: params.maxPrice } : {}),
          ...(params.minRating ? { minRating: params.minRating } : {}),
          ...(params.maxDeliveryMinutes ? { maxDeliveryMinutes: params.maxDeliveryMinutes } : {}),
          ...(params.openOnly ? { openOnly: true } : {}),
          ...(params.sortBy && params.sortBy !== 'recommended' ? { sortBy: params.sortBy } : {}),
        },
      }
    );
    return res.data;
  },

  async getRestaurantDetail(restaurantId: number): Promise<ApiResponse<RestaurantDetailPayload>> {
    const res = await httpClient.get<ApiResponse<RestaurantDetailPayload>>(
      `/discovery/restaurants/${restaurantId}`
    );
    return res.data;
  },

  async listMenu(
    restaurantId: number,
    params: {
      categoryId?: number;
      dietaryType?: DietaryType | '';
      availableOnly?: boolean;
      search?: string;
    } = {}
  ): Promise<ApiResponse<FoodItem[]> & { meta?: PaginationMeta }> {
    const res = await httpClient.get<ApiResponse<FoodItem[]> & { meta?: PaginationMeta }>(
      `/discovery/restaurants/${restaurantId}/menu`,
      {
        params: {
          ...(params.categoryId ? { categoryId: params.categoryId } : {}),
          ...(params.dietaryType ? { dietaryType: params.dietaryType } : {}),
          ...(params.availableOnly ? { availableOnly: true } : {}),
          ...(params.search?.trim() ? { search: params.search.trim() } : {}),
        },
      }
    );
    return res.data;
  },

  async getFoodDetail(foodId: number): Promise<ApiResponse<FoodItem>> {
    const res = await httpClient.get<ApiResponse<FoodItem>>(`/discovery/foods/${foodId}`);
    return res.data;
  },

  async calculateQuote(
    foodId: number,
    selectedOptionIds: number[],
    quantity: number
  ): Promise<ApiResponse<PriceQuoteResponse>> {
    const res = await httpClient.post<ApiResponse<PriceQuoteResponse>>(
      `/discovery/foods/${foodId}/quote`,
      { selectedOptionIds, quantity }
    );
    return res.data;
  },
};
