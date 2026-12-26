import type { ListingStatus } from "@/types/property";
import type { VerificationStatus } from "@/types/society";

export interface SavedProperty {
  id: number;
  propertyId: number;
  propertyTitle: string;
  listingStatus: ListingStatus;
  monthlyRentInr: number;
  localityCode: string;
  localityName: string;
  societyId: number | null;
  societyName: string | null;
  note: string | null;
  createdAt: string;
}

export interface SavedSociety {
  id: number;
  societyId: number;
  societyName: string;
  localityCode: string;
  localityName: string;
  verificationStatus: VerificationStatus;
  note: string | null;
  createdAt: string;
}

export interface SaveBookmarkRequest {
  note?: string;
}
