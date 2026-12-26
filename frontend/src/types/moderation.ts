import type { ReportReason } from "@/types/property";

export type ReportStatus =
  | "OPEN"
  | "UNDER_REVIEW"
  | "RESOLVED"
  | "REJECTED"
  | "CLOSED";

export interface ListingReport {
  id: number;
  propertyId: number;
  propertyTitle: string;
  reporterUserId: number;
  reportReason: ReportReason;
  description: string | null;
  reportStatus: ReportStatus;
  reviewedByUserId: number | null;
  reviewedAt: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface ModerationAuditLog {
  id: number;
  actorUserId: number | null;
  actorEmail: string | null;
  action: string;
  reason: string | null;
  oldStatus: string | null;
  newStatus: string | null;
  propertyId: number | null;
  listingReportId: number | null;
  societyId: number | null;
  nearbyPlaceId: number | null;
  createdAt: string;
}

export interface ApprovePropertyRequest {
  latitude?: number;
  longitude?: number;
  reason?: string;
}

export interface ModerationDecisionRequest {
  reason: string;
}
