import type { PaginationMeta } from '../types/admin';
import type { ApiResponse } from '../types/api';
import type {
  CustomizationGroupItem,
  CustomizationOptionItem,
  DietaryType,
  FoodCategoryItem,
  FoodItem,
  InventoryHistoryItem,
  InventoryItem,
  OperatingHourEntry,
  RestaurantDashboardSummary,
  RestaurantDetailPayload,
  RestaurantItem,
} from '../types/restaurant';
import { httpClient } from './httpClient';

export interface RestaurantFormPayload {
  name: string;
  description: string;
  logoUrl?: string;
  coverImageUrl?: string;
  contactPhone: string;
  contactEmail: string;
  addressLine: string;
  locality: string;
  city: string;
  state: string;
  postalCode: string;
  latitude: number;
  longitude: number;
  cuisineCategories: string[];
  openingTime: string;
  closingTime: string;
  estimatedPrepMinutes: number;
  minimumOrderAmount: number;
  submitForApproval: boolean;
}

export interface FoodCategoryPayload {
  name: string;
  description?: string;
  imageUrl?: string;
  displayOrder: number;
  active: boolean;
}

export interface FoodItemPayload {
  categoryId: number;
  name: string;
  description: string;
  imageUrl?: string;
  price: number;
  discountPrice?: number | null;
  dietaryType: DietaryType;
  prepTimeMinutes: number;
  available: boolean;
  bestseller: boolean;
  featured: boolean;
  customizationEnabled: boolean;
  stockQuantity: number;
  lowStockThreshold: number;
  trackInventory: boolean;
}

export interface CustomizationGroupPayload {
  name: string;
  required: boolean;
  minSelections: number;
  maxSelections: number;
  displayOrder: number;
  options: CustomizationOptionItem[];
}

export const restaurantOwnerService = {
  async listMyRestaurants(): Promise<ApiResponse<RestaurantItem[]>> {
    const res = await httpClient.get<ApiResponse<RestaurantItem[]>>('/owner/restaurants');
    return res.data;
  },

  async createRestaurant(payload: RestaurantFormPayload): Promise<ApiResponse<RestaurantItem>> {
    const res = await httpClient.post<ApiResponse<RestaurantItem>>('/owner/restaurants', payload);
    return res.data;
  },

  async updateRestaurant(
    restaurantId: number,
    payload: RestaurantFormPayload
  ): Promise<ApiResponse<RestaurantItem>> {
    const res = await httpClient.put<ApiResponse<RestaurantItem>>(
      `/owner/restaurants/${restaurantId}`,
      payload
    );
    return res.data;
  },

  async submitForApproval(restaurantId: number): Promise<ApiResponse<RestaurantItem>> {
    const res = await httpClient.post<ApiResponse<RestaurantItem>>(
      `/owner/restaurants/${restaurantId}/submit`
    );
    return res.data;
  },

  async getRestaurantDetail(restaurantId: number): Promise<ApiResponse<RestaurantDetailPayload>> {
    const res = await httpClient.get<ApiResponse<RestaurantDetailPayload>>(
      `/owner/restaurants/${restaurantId}`
    );
    return res.data;
  },

  async getDashboard(restaurantId: number): Promise<ApiResponse<RestaurantDashboardSummary>> {
    const res = await httpClient.get<ApiResponse<RestaurantDashboardSummary>>(
      `/owner/restaurants/${restaurantId}/dashboard`
    );
    return res.data;
  },

  async updateHours(
    restaurantId: number,
    hours: OperatingHourEntry[],
    defaultOpeningTime?: string,
    defaultClosingTime?: string
  ): Promise<ApiResponse<OperatingHourEntry[]>> {
    const res = await httpClient.put<ApiResponse<OperatingHourEntry[]>>(
      `/owner/restaurants/${restaurantId}/hours`,
      { hours, defaultOpeningTime, defaultClosingTime }
    );
    return res.data;
  },

  async toggleOpen(restaurantId: number, enabled: boolean): Promise<ApiResponse<RestaurantItem>> {
    const res = await httpClient.patch<ApiResponse<RestaurantItem>>(
      `/owner/restaurants/${restaurantId}/open`,
      { enabled }
    );
    return res.data;
  },

  async toggleActive(restaurantId: number, enabled: boolean): Promise<ApiResponse<RestaurantItem>> {
    const res = await httpClient.patch<ApiResponse<RestaurantItem>>(
      `/owner/restaurants/${restaurantId}/active`,
      { enabled }
    );
    return res.data;
  },

  async listCategories(restaurantId: number): Promise<ApiResponse<FoodCategoryItem[]>> {
    const res = await httpClient.get<ApiResponse<FoodCategoryItem[]>>(
      `/owner/restaurants/${restaurantId}/categories`
    );
    return res.data;
  },

  async createCategory(
    restaurantId: number,
    payload: FoodCategoryPayload
  ): Promise<ApiResponse<FoodCategoryItem>> {
    const res = await httpClient.post<ApiResponse<FoodCategoryItem>>(
      `/owner/restaurants/${restaurantId}/categories`,
      payload
    );
    return res.data;
  },

  async updateCategory(
    restaurantId: number,
    categoryId: number,
    payload: FoodCategoryPayload
  ): Promise<ApiResponse<FoodCategoryItem>> {
    const res = await httpClient.put<ApiResponse<FoodCategoryItem>>(
      `/owner/restaurants/${restaurantId}/categories/${categoryId}`,
      payload
    );
    return res.data;
  },

  async toggleCategoryActive(
    restaurantId: number,
    categoryId: number,
    enabled: boolean
  ): Promise<ApiResponse<FoodCategoryItem>> {
    const res = await httpClient.patch<ApiResponse<FoodCategoryItem>>(
      `/owner/restaurants/${restaurantId}/categories/${categoryId}/active`,
      { enabled }
    );
    return res.data;
  },

  async deleteCategory(
    restaurantId: number,
    categoryId: number,
    reassignToCategoryId?: number
  ): Promise<ApiResponse<null>> {
    const res = await httpClient.delete<ApiResponse<null>>(
      `/owner/restaurants/${restaurantId}/categories/${categoryId}`,
      { params: reassignToCategoryId ? { reassignToCategoryId } : undefined }
    );
    return res.data;
  },

  async listFoods(
    restaurantId: number,
    params: {
      page?: number;
      size?: number;
      categoryId?: number;
      dietaryType?: DietaryType | '';
      availableOnly?: boolean;
      search?: string;
    } = {}
  ): Promise<ApiResponse<FoodItem[]> & { meta?: PaginationMeta }> {
    const res = await httpClient.get<ApiResponse<FoodItem[]> & { meta?: PaginationMeta }>(
      `/owner/restaurants/${restaurantId}/foods`,
      {
        params: {
          page: params.page ?? 0,
          size: params.size ?? 30,
          ...(params.categoryId ? { categoryId: params.categoryId } : {}),
          ...(params.dietaryType ? { dietaryType: params.dietaryType } : {}),
          ...(params.availableOnly !== undefined ? { availableOnly: params.availableOnly } : {}),
          ...(params.search?.trim() ? { search: params.search.trim() } : {}),
        },
      }
    );
    return res.data;
  },

  async getFood(restaurantId: number, foodId: number): Promise<ApiResponse<FoodItem>> {
    const res = await httpClient.get<ApiResponse<FoodItem>>(
      `/owner/restaurants/${restaurantId}/foods/${foodId}`
    );
    return res.data;
  },

  async createFood(restaurantId: number, payload: FoodItemPayload): Promise<ApiResponse<FoodItem>> {
    const res = await httpClient.post<ApiResponse<FoodItem>>(
      `/owner/restaurants/${restaurantId}/foods`,
      payload
    );
    return res.data;
  },

  async updateFood(
    restaurantId: number,
    foodId: number,
    payload: FoodItemPayload
  ): Promise<ApiResponse<FoodItem>> {
    const res = await httpClient.put<ApiResponse<FoodItem>>(
      `/owner/restaurants/${restaurantId}/foods/${foodId}`,
      payload
    );
    return res.data;
  },

  async toggleFoodAvailability(
    restaurantId: number,
    foodId: number,
    enabled: boolean
  ): Promise<ApiResponse<FoodItem>> {
    const res = await httpClient.patch<ApiResponse<FoodItem>>(
      `/owner/restaurants/${restaurantId}/foods/${foodId}/availability`,
      { enabled }
    );
    return res.data;
  },

  async deleteFood(restaurantId: number, foodId: number): Promise<ApiResponse<null>> {
    const res = await httpClient.delete<ApiResponse<null>>(
      `/owner/restaurants/${restaurantId}/foods/${foodId}`
    );
    return res.data;
  },

  async listCustomizations(
    restaurantId: number,
    foodId: number
  ): Promise<ApiResponse<CustomizationGroupItem[]>> {
    const res = await httpClient.get<ApiResponse<CustomizationGroupItem[]>>(
      `/owner/restaurants/${restaurantId}/foods/${foodId}/customizations`
    );
    return res.data;
  },

  async createCustomizationGroup(
    restaurantId: number,
    foodId: number,
    payload: CustomizationGroupPayload
  ): Promise<ApiResponse<CustomizationGroupItem>> {
    const res = await httpClient.post<ApiResponse<CustomizationGroupItem>>(
      `/owner/restaurants/${restaurantId}/foods/${foodId}/customizations`,
      payload
    );
    return res.data;
  },

  async updateCustomizationGroup(
    restaurantId: number,
    foodId: number,
    groupId: number,
    payload: CustomizationGroupPayload
  ): Promise<ApiResponse<CustomizationGroupItem>> {
    const res = await httpClient.put<ApiResponse<CustomizationGroupItem>>(
      `/owner/restaurants/${restaurantId}/foods/${foodId}/customizations/${groupId}`,
      payload
    );
    return res.data;
  },

  async deleteCustomizationGroup(
    restaurantId: number,
    foodId: number,
    groupId: number
  ): Promise<ApiResponse<null>> {
    const res = await httpClient.delete<ApiResponse<null>>(
      `/owner/restaurants/${restaurantId}/foods/${foodId}/customizations/${groupId}`
    );
    return res.data;
  },

  async listInventory(restaurantId: number): Promise<ApiResponse<InventoryItem[]>> {
    const res = await httpClient.get<ApiResponse<InventoryItem[]>>(
      `/owner/restaurants/${restaurantId}/inventory`
    );
    return res.data;
  },

  async listInventoryHistory(restaurantId: number): Promise<ApiResponse<InventoryHistoryItem[]>> {
    const res = await httpClient.get<ApiResponse<InventoryHistoryItem[]>>(
      `/owner/restaurants/${restaurantId}/inventory/history`
    );
    return res.data;
  },

  async adjustStock(
    restaurantId: number,
    foodId: number,
    payload: {
      quantityDelta: number;
      notes?: string;
      lowStockThreshold?: number;
      trackInventory?: boolean;
    }
  ): Promise<ApiResponse<InventoryItem>> {
    const res = await httpClient.post<ApiResponse<InventoryItem>>(
      `/owner/restaurants/${restaurantId}/foods/${foodId}/inventory/adjust`,
      payload
    );
    return res.data;
  },
};
