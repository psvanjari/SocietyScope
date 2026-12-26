export interface MetropolitanRegion {
  id: number;
  regionCode: string;
  regionName: string;
  stateName: string;
  countryCode: string;
  countryName: string;
}

export interface JurisdictionSummary {
  id: number;
  jurisdictionCode: string;
  jurisdictionName: string;
  jurisdictionType: string;
}

export interface Locality {
  id: number;
  localityCode: string;
  localityName: string;
  region: MetropolitanRegion;
  jurisdiction: JurisdictionSummary | null;
}

export type PlaceVerificationStatus =
  | "PENDING"
  | "VERIFIED"
  | "REJECTED"
  | "UNVERIFIED";

export interface NearbyPlace {
  id: number;
  placeName: string;
  placeCategory: string;
  verificationStatus: PlaceVerificationStatus;
  localityCode: string;
  localityName: string;
  sourceCode: string;
  sourceName: string;
  licenceName: string | null;
  attributionText: string | null;
  latitude: number | null;
  longitude: number | null;
  distanceKm: number | null;
  createdAt: string;
}
