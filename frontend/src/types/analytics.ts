export type TransactionType = "RENT" | "SALE";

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
