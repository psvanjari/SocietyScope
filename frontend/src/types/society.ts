export type VerificationStatus =
  | "PENDING"
  | "VERIFIED"
  | "REJECTED"
  | "UNVERIFIED";

export interface Society {
  id: number;
  societyName: string;
  verificationStatus: VerificationStatus;
  coordinateAccuracyM: number | null;
  localityCode: string;
  localityName: string;
  jurisdictionCode: string | null;
  regionCode: string;
  createdAt: string;
  updatedAt: string;
  latitude: number | null;
  longitude: number | null;
}

export interface CreateSocietyRequest {
  localityCode: string;
  societyName: string;
  coordinateAccuracyM?: number;
}
