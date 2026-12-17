export type RestaurantApprovalStatus =
  | 'DRAFT'
  | 'PENDING_APPROVAL'
  | 'APPROVED'
  | 'REJECTED';

export type DietaryType = 'VEG' | 'NON_VEG' | 'VEGAN' | 'EGG';

export type InventoryChangeType =
  | 'INITIAL_STOCK'
  | 'MANUAL_ADJUSTMENT'
  | 'RESTOCK'
  | 'ORDER_DEDUCTION'
  | 'ORDER_RELEASE';

export interface RestaurantItem {
  id: number;
  ownerUserId: number;
  ownerName?: string | null;
  slug: string;
  name: string;
  description: string;
  logoUrl?: string | null;
  coverImageUrl?: string | null;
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
  open: boolean;
  active: boolean;
  approvalStatus: RestaurantApprovalStatus;
  verificationNotes?: string | null;
  ratingAvg: number;
  ratingCount?: number | null;
  serviceZoneCode?: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface OperatingHourEntry {
  dayOfWeek: number;
  openTime: string;
  closeTime: string;
  closed: boolean;
}

export interface FoodCategoryItem {
  id: number;
  restaurantId: number;
  name: string;
  description?: string | null;
  imageUrl?: string | null;
  displayOrder: number;
  active: boolean;
  itemCount: number;
  createdAt: string;
  updatedAt: string;
}

export interface CustomizationOptionItem {
  id?: number;
  name: string;
  additionalPrice: number;
  defaultOption: boolean;
  available: boolean;
  displayOrder: number;
}

export interface CustomizationGroupItem {
  id: number;
  foodItemId: number;
  name: string;
  required: boolean;
  minSelections: number;
  maxSelections: number;
  displayOrder: number;
  options: CustomizationOptionItem[];
}

export interface FoodItem {
  id: number;
  restaurantId: number;
  restaurantName: string;
  categoryId: number;
  categoryName: string;
  name: string;
  description: string;
  imageUrl?: string | null;
  price: number;
  discountPrice?: number | null;
  effectivePrice: number;
  dietaryType: DietaryType;
  prepTimeMinutes: number;
  available: boolean;
  orderable: boolean;
  bestseller: boolean;
  featured: boolean;
  customizationEnabled: boolean;
  stockQuantity: number;
  availableStock: number;
  lowStockThreshold: number;
  trackInventory: boolean;
  lowStock: boolean;
  outOfStock: boolean;
  ratingAvg?: number | null;
  ratingCount?: number | null;
  customizationGroups?: CustomizationGroupItem[];
  createdAt: string;
  updatedAt: string;
}

export interface RestaurantDetailPayload {
  restaurant: RestaurantItem;
  operatingHours: OperatingHourEntry[];
  categories: FoodCategoryItem[];
  menuItems: FoodItem[];
}

export interface InventoryItem {
  id: number;
  foodItemId: number;
  foodName: string;
  stockQuantity: number;
  reservedQuantity: number;
  availableQuantity: number;
  lowStockThreshold: number;
  trackInventory: boolean;
  lowStock: boolean;
  outOfStock: boolean;
  foodAvailable: boolean;
  updatedAt: string;
}

export interface InventoryHistoryItem {
  id: number;
  foodItemId: number;
  foodName: string;
  changeType: InventoryChangeType;
  quantityDelta: number;
  previousQuantity: number;
  newQuantity: number;
  idempotencyKey?: string | null;
  referenceId?: string | null;
  notes?: string | null;
  createdAt: string;
}

export interface RestaurantDashboardSummary {
  restaurant: RestaurantItem;
  totalCategories: number;
  activeCategories: number;
  totalFoodItems: number;
  availableFoodItems: number;
  outOfStockFoodItems: number;
  lowStockAlertsCount: number;
  lowStockAlerts: InventoryItem[];
  recentInventoryActivity: InventoryHistoryItem[];
}

export interface PriceQuoteResponse {
  foodItemId: number;
  foodName: string;
  orderable: boolean;
  baseUnitPrice: number;
  customizationTotalPerUnit: number;
  calculatedUnitPrice: number;
  quantity: number;
  calculatedLineTotal: number;
  selectedOptions: Array<{
    optionId: number;
    groupName: string;
    optionName: string;
    additionalPrice: number;
  }>;
}

export type RestaurantSortOption =
  | 'recommended'
  | 'relevance'
  | 'rating'
  | 'prep_time'
  | 'min_order'
  | 'newest'
  | 'name';

export type FoodSortOption =
  | 'recommended'
  | 'relevance'
  | 'price_asc'
  | 'price_desc'
  | 'rating_desc'
  | 'prep_time'
  | 'newest';

export interface FoodSuggestion {
  id: number;
  name: string;
  imageUrl?: string | null;
  effectivePrice: number;
  restaurantId: number;
  restaurantName: string;
  dietaryType: DietaryType;
}

export interface RestaurantSuggestion {
  id: number;
  name: string;
  locality: string;
  logoUrl?: string | null;
  cuisines: string[];
  ratingAvg: number;
  estimatedPrepMinutes: number;
  open: boolean;
}

export interface SearchSuggestionsPayload {
  query: string;
  foods: FoodSuggestion[];
  restaurants: RestaurantSuggestion[];
}

export interface CuisineSummary {
  name: string;
  restaurantCount: number;
}

export interface CustomerHomePayload {
  cuisines: CuisineSummary[];
  featuredRestaurants: RestaurantItem[];
  newlyAddedRestaurants: RestaurantItem[];
  popularFoods: FoodItem[];
  discountedFoods: FoodItem[];
}

export interface WishlistItem {
  id: number;
  foodItemId: number;
  restaurantId: number;
  restaurantName: string;
  restaurantLocality: string;
  restaurantOpen: boolean;
  restaurantActive: boolean;
  restaurantApproved: boolean;
  categoryId: number;
  categoryName: string;
  name: string;
  description: string;
  imageUrl?: string | null;
  price: number;
  discountPrice?: number | null;
  effectivePrice: number;
  dietaryType: DietaryType;
  prepTimeMinutes: number;
  foodAvailable: boolean;
  orderable: boolean;
  unavailableReason?: string | null;
  customizationEnabled: boolean;
  availableStock: number;
  trackInventory: boolean;
  createdAt: string;
}
