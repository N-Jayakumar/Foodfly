export type RoleCode = 'CUSTOMER' | 'RESTAURANT_OWNER' | 'DELIVERY_PARTNER' | 'ADMIN';

export type UserStatus =
  | 'PENDING_VERIFICATION'
  | 'PENDING_APPROVAL'
  | 'ACTIVE'
  | 'REJECTED'
  | 'SUSPENDED'
  | 'DEACTIVATED';

export interface UserProfileSummary {
  id: number;
  uuid: string;
  email: string;
  phone: string;
  status: UserStatus;
  roles: RoleCode[];
  fullName: string;
  avatarUrl?: string | null;
  preferredLanguage: string;
  dietaryPreference?: string | null;
  businessName?: string | null;
  fssaiLicenseNumber?: string | null;
  vehicleType?: string | null;
  vehicleNumber?: string | null;
  drivingLicenseNumber?: string | null;
  onboardingNotes?: string | null;
  emailVerified: boolean;
  phoneVerified: boolean;
  lastLoginAt?: string | null;
  createdAt: string;
}

export interface AuthTokenResponse {
  accessToken: string;
  refreshToken: string;
  tokenType: string;
  expiresInSeconds: number;
  user: UserProfileSummary;
}

export interface CustomerRegisterPayload {
  fullName: string;
  email: string;
  phone: string;
  password: string;
  dietaryPreference?: string;
}

export interface RestaurantOwnerRegisterPayload {
  fullName: string;
  email: string;
  phone: string;
  password: string;
  businessName: string;
  fssaiLicenseNumber: string;
}

export interface DeliveryPartnerRegisterPayload {
  fullName: string;
  email: string;
  phone: string;
  password: string;
  vehicleType: 'BIKE' | 'SCOOTER' | 'BICYCLE' | 'EV';
  vehicleNumber: string;
  drivingLicenseNumber: string;
}

export interface LoginPayload {
  email: string;
  password: string;
}

export interface ForgotPasswordResponse {
  emailDispatched: boolean;
  deliveryMode: string;
  notice: string;
  devResetToken?: string | null;
}

export interface UpdateProfilePayload {
  fullName: string;
  phone: string;
  avatarUrl?: string;
  preferredLanguage?: 'en' | 'ta' | 'hi';
  dietaryPreference?: string;
  businessName?: string;
  fssaiLicenseNumber?: string;
  vehicleType?: '' | 'BIKE' | 'SCOOTER' | 'BICYCLE' | 'EV';
  vehicleNumber?: string;
  drivingLicenseNumber?: string;
}

export interface ChangePasswordPayload {
  currentPassword: string;
  newPassword: string;
}
