export type AddressType = 'HOME' | 'WORK' | 'OTHER';

export interface AddressItem {
  id: number;
  recipientName: string;
  phoneNumber: string;
  buildingDetails: string;
  street: string;
  area: string;
  city: string;
  state: string;
  postalCode: string;
  landmark?: string | null;
  addressType: AddressType;
  defaultAddress: boolean;
  serviceZoneCode?: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface AddressFormPayload {
  recipientName: string;
  phoneNumber: string;
  buildingDetails: string;
  street: string;
  area: string;
  city: string;
  state: string;
  postalCode: string;
  landmark?: string;
  addressType: AddressType;
  defaultAddress: boolean;
}
