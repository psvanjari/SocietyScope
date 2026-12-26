import type { CarpetAreaStatus, RoomConfiguration } from "@/lib/formatters";

export type TransactionType = "RENT" | "SALE";

export type PriceVerificationStatus =
  | "PENDING"
  | "VERIFIED"
  | "REJECTED"
  | "UNVERIFIED";

export interface PriceRecord {
  id: number;
  localityCode: string;
  localityName: string;
  societyId: number | null;
  societyName: string | null;
  sourceCode: string;
  sourceName: string;
  transactionType: TransactionType;
  priceInr: number;
  areaStatus: CarpetAreaStatus;
  areaSqft: number | null;
  roomConfiguration: RoomConfiguration | null;
  bhk: number | null;
  observedAt: string;
  verificationStatus: PriceVerificationStatus;
  createdAt: string;
}

export interface CreatePriceRecordRequest {
  localityCode: string;
  societyId?: number | null;
  sourceCode: string;
  transactionType: TransactionType;
  priceInr: number;
  areaStatus: CarpetAreaStatus;
  areaSqft?: number | null;
  roomConfiguration?: RoomConfiguration | null;
  bhk?: number | null;
  observedAt: string;
}

export interface PriceAnalyticsSummary {
  scopeType: "LOCALITY" | "SOCIETY";
  localityCode: string;
  localityName: string;
  societyId: number | null;
  societyName: string | null;
  transactionType: TransactionType;
  bhk: number | null;
  recordCount: number;
  minPriceInr: number | null;
  maxPriceInr: number | null;
  avgPriceInr: number | null;
  medianPriceInr: number | null;
  avgPricePerSqftInr: number | null;
  latestObservedAt: string | null;
}
