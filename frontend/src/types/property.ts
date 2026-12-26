import type {
  CarpetAreaStatus,
  RoomConfiguration,
} from "@/lib/formatters";

export type PropertyType =
  | "APARTMENT"
  | "INDEPENDENT_HOUSE"
  | "VILLA"
  | "PENTHOUSE"
  | "OTHER";

export type FurnishingStatus =
  | "FURNISHED"
  | "SEMI_FURNISHED"
  | "UNFURNISHED"
  | "UNKNOWN";

export type TenantPreference = "FAMILY" | "BACHELOR" | "ANY" | "OTHER";

export type ListingStatus =
  | "PENDING_REVIEW"
  | "APPROVED"
  | "REJECTED"
  | "ARCHIVED";

export type AmenityVerificationStatus =
  | "PENDING"
  | "VERIFIED"
  | "REJECTED"
  | "UNVERIFIED";

export type PreferredContactMethod = "PHONE" | "EMAIL" | "EITHER";

export type ReportReason =
  | "INCORRECT_INFORMATION"
  | "DUPLICATE_LISTING"
  | "FAKE_LISTING"
  | "UNAVAILABLE_PROPERTY"
  | "INAPPROPRIATE_CONTENT"
  | "OTHER";

export interface PropertyAmenity {
  amenityCode: string;
  amenityName: string;
  verificationStatus: AmenityVerificationStatus;
}

export interface PropertySearchResult {
  id: number;
  propertyTitle: string;
  propertyType: PropertyType;
  roomConfiguration: RoomConfiguration;
  bhk: number | null;
  monthlyRentInr: number;
  carpetAreaStatus: CarpetAreaStatus;
  carpetAreaSqft: number | null;
  furnishingStatus: FurnishingStatus | null;
  tenantPreference: TenantPreference | null;
  listingStatus: ListingStatus;
  localityCode: string;
  localityName: string;
  societyId: number | null;
  societyName: string | null;
  latitude: number | null;
  longitude: number | null;
  distanceKm: number | null;
  createdAt: string;
}

export interface PropertyDetail {
  id: number;
  propertyTitle: string;
  propertyType: PropertyType;
  roomConfiguration: RoomConfiguration;
  bhk: number | null;
  monthlyRentInr: number;
  carpetAreaStatus: CarpetAreaStatus;
  carpetAreaSqft: number | null;
  furnishingStatus: FurnishingStatus | null;
  listingStatus: ListingStatus;
  localityCode: string;
  localityName: string;
  societyId: number | null;
  societyName: string | null;
  createdAt: string;
  tenantPreference: TenantPreference | null;
  description: string | null;
  sourceCode: string;
  isSampleData: boolean;
  amenities: PropertyAmenity[];
  updatedAt: string;
  latitude: number | null;
  longitude: number | null;
}

export interface PropertyContact {
  propertyId: number;
  contactName: string;
  phoneNumber: string | null;
  email: string | null;
  preferredContactMethod: PreferredContactMethod;
  createdAt: string;
  updatedAt: string;
}

export interface PropertySearchParams {
  localityCode?: string;
  minRentInr?: number;
  maxRentInr?: number;
  propertyType?: PropertyType;
  roomConfiguration?: RoomConfiguration;
  bhk?: number;
  furnishingStatus?: FurnishingStatus;
  tenantPreference?: TenantPreference;
  latitude?: number;
  longitude?: number;
  radiusKm?: number;
  page?: number;
  size?: number;
  sortBy?: string;
  sortDir?: "ASC" | "DESC";
}

export interface Amenity {
  id: number;
  amenityCode: string;
  amenityName: string;
  category: string;
}

export interface PropertySummary {
  id: number;
  propertyTitle: string;
  propertyType: PropertyType;
  roomConfiguration: RoomConfiguration;
  bhk: number | null;
  monthlyRentInr: number;
  carpetAreaStatus: CarpetAreaStatus;
  carpetAreaSqft: number | null;
  furnishingStatus: FurnishingStatus | null;
  listingStatus: ListingStatus;
  localityCode: string;
  localityName: string;
  societyId: number | null;
  societyName: string | null;
  createdAt: string;
}

export interface CreatePropertyRequest {
  localityCode: string;
  societyId?: number | null;
  propertyTitle: string;
  propertyType: PropertyType;
  roomConfiguration: RoomConfiguration;
  bhk?: number | null;
  carpetAreaStatus: CarpetAreaStatus;
  carpetAreaSqft?: number | null;
  monthlyRentInr: number;
  furnishingStatus?: FurnishingStatus;
  tenantPreference?: TenantPreference;
  description?: string;
  amenityCodes?: string[];
}

export interface UpdateCoordinatesRequest {
  latitude: number;
  longitude: number;
}

export interface UpsertPropertyContactRequest {
  contactName: string;
  phoneNumber?: string;
  email?: string;
  preferredContactMethod: PreferredContactMethod;
}

export interface CreateListingReportRequest {
  reportReason: ReportReason;
  description?: string;
}

export interface ListingReportSummary {
  id: number;
  propertyId: number;
  reportReason: ReportReason;
  reportStatus: string;
  createdAt: string;
}
