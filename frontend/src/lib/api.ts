import type {
  CreatePriceRecordRequest,
  PriceAnalyticsSummary,
  PriceRecord,
  PriceVerificationStatus,
  TransactionType,
} from "@/types/analytics";
import type { ApiErrorBody, FieldErrorDetail, PageResponse } from "@/types/api";
import type {
  AuthResponse,
  LoginRequest,
  RegisterRequest,
  UserSummary,
} from "@/types/auth";
import type { SavedProperty, SavedSociety } from "@/types/bookmark";
import type {
  Locality,
  NearbyPlace,
  PlaceVerificationStatus,
} from "@/types/geography";
import type { HealthResponse } from "@/types/health";
import type {
  ApprovePropertyRequest,
  ListingReport,
  ModerationAuditLog,
  ReportStatus,
} from "@/types/moderation";
import type {
  Amenity,
  CreateListingReportRequest,
  CreatePropertyRequest,
  ListingReportSummary,
  ListingStatus,
  PropertyContact,
  PropertyDetail,
  PropertySearchParams,
  PropertySearchResult,
  PropertySummary,
  UpdateCoordinatesRequest,
  UpsertPropertyContactRequest,
} from "@/types/property";
import type {
  CreateSocietyRequest,
  Society,
  VerificationStatus,
} from "@/types/society";
import { getStoredToken } from "./auth-storage";

const API_BASE_URL = process.env.NEXT_PUBLIC_API_BASE_URL;

function requireApiBaseUrl(): string {
  if (!API_BASE_URL) {
    throw new Error("NEXT_PUBLIC_API_BASE_URL is not configured");
  }
  return API_BASE_URL.replace(/\/+$/, "");
}

export class ApiClientError extends Error {
  readonly status: number;
  readonly error: string;
  readonly path?: string;
  readonly fieldErrors: FieldErrorDetail[];

  constructor(params: {
    status: number;
    error: string;
    message: string;
    path?: string;
    fieldErrors?: FieldErrorDetail[];
  }) {
    super(params.message);
    this.name = "ApiClientError";
    this.status = params.status;
    this.error = params.error;
    this.path = params.path;
    this.fieldErrors = params.fieldErrors ?? [];
  }

  fieldErrorMap(): Record<string, string> {
    const map: Record<string, string> = {};
    for (const detail of this.fieldErrors) {
      if (!map[detail.field]) {
        map[detail.field] = detail.message;
      }
    }
    return map;
  }
}

export interface ApiRequestOptions {
  method?: "GET" | "POST" | "PUT" | "PATCH" | "DELETE";
  body?: unknown;
  token?: string | null;
  useStoredToken?: boolean;
  signal?: AbortSignal;
}

export async function apiRequest<T>(
  path: string,
  options: ApiRequestOptions = {}
): Promise<T> {
  const baseUrl = requireApiBaseUrl();
  const normalizedPath = path.startsWith("/") ? path : `/${path}`;
  const method = options.method ?? "GET";

  const headers: Record<string, string> = {
    Accept: "application/json",
  };

  if (options.body !== undefined) {
    headers["Content-Type"] = "application/json";
  }

  const effectiveToken =
    options.token !== undefined
      ? options.token
      : options.useStoredToken !== false
        ? getStoredToken()
        : null;

  if (effectiveToken) {
    headers["Authorization"] = `Bearer ${effectiveToken}`;
  }

  const response = await fetch(`${baseUrl}${normalizedPath}`, {
    method,
    headers,
    body: options.body !== undefined ? JSON.stringify(options.body) : undefined,
    cache: "no-store",
    signal: options.signal,
  });

  if (!response.ok) {
    let parsedError: Partial<ApiErrorBody> | null = null;
    try {
      parsedError = (await response.json()) as Partial<ApiErrorBody>;
    } catch {
      parsedError = null;
    }

    throw new ApiClientError({
      status: parsedError?.status ?? response.status,
      error: parsedError?.error ?? (response.statusText || "Request Failed"),
      message:
        parsedError?.message ?? `Request failed with HTTP ${response.status}`,
      path: parsedError?.path,
      fieldErrors: Array.isArray(parsedError?.fieldErrors)
        ? parsedError.fieldErrors
        : [],
    });
  }

  if (response.status === 204) {
    return undefined as T;
  }

  return (await response.json()) as T;
}

export async function fetchBackendHealth(
  signal?: AbortSignal
): Promise<HealthResponse> {
  const baseUrl = requireApiBaseUrl();
  const response = await fetch(`${baseUrl}/api/v1/health`, {
    method: "GET",
    headers: {
      Accept: "application/json",
    },
    cache: "no-store",
    signal,
  });

  // A 503 is an expected health-check response.
  // The backend returns a valid HealthResponse JSON body.
  if (!response.ok && response.status !== 503) {
    throw new Error(`Backend request failed with HTTP ${response.status}`);
  }

  return (await response.json()) as HealthResponse;
}

export function loginUser(
  payload: LoginRequest,
  signal?: AbortSignal
): Promise<AuthResponse> {
  return apiRequest<AuthResponse>("/api/v1/auth/login", {
    method: "POST",
    body: payload,
    token: null,
    signal,
  });
}

export function registerUser(
  payload: RegisterRequest,
  signal?: AbortSignal
): Promise<AuthResponse> {
  return apiRequest<AuthResponse>("/api/v1/auth/register", {
    method: "POST",
    body: payload,
    token: null,
    signal,
  });
}

export function fetchCurrentUser(
  token: string,
  signal?: AbortSignal
): Promise<UserSummary> {
  return apiRequest<UserSummary>("/api/v1/auth/me", {
    method: "GET",
    token,
    signal,
  });
}

function buildQueryString(
  params: Record<string, string | number | boolean | null | undefined>
): string {
  const search = new URLSearchParams();
  for (const [key, value] of Object.entries(params)) {
    if (value !== undefined && value !== null && value !== "") {
      search.set(key, String(value));
    }
  }
  const qs = search.toString();
  return qs ? `?${qs}` : "";
}

export function fetchLocalities(
  signal?: AbortSignal
): Promise<PageResponse<Locality>> {
  return apiRequest<PageResponse<Locality>>("/api/v1/localities?size=50", {
    method: "GET",
    token: null,
    signal,
  });
}

export function searchProperties(
  params: PropertySearchParams,
  signal?: AbortSignal
): Promise<PageResponse<PropertySearchResult>> {
  const qs = buildQueryString({
    localityCode: params.localityCode,
    minRentInr: params.minRentInr,
    maxRentInr: params.maxRentInr,
    propertyType: params.propertyType,
    roomConfiguration: params.roomConfiguration,
    bhk: params.bhk,
    furnishingStatus: params.furnishingStatus,
    tenantPreference: params.tenantPreference,
    latitude: params.latitude,
    longitude: params.longitude,
    radiusKm: params.radiusKm,
    page: params.page ?? 0,
    size: params.size ?? 12,
    sortBy: params.sortBy,
    sortDir: params.sortDir,
  });

  return apiRequest<PageResponse<PropertySearchResult>>(
    `/api/v1/search/properties${qs}`,
    {
      method: "GET",
      token: null,
      signal,
    }
  );
}

export function fetchPropertyDetail(
  id: number | string,
  signal?: AbortSignal
): Promise<PropertyDetail> {
  return apiRequest<PropertyDetail>(`/api/v1/properties/${id}`, {
    method: "GET",
    signal,
  });
}

export function fetchPropertyNearbyPlaces(
  id: number | string,
  params?: {
    radiusKm?: number;
    category?: string;
    page?: number;
    size?: number;
  },
  signal?: AbortSignal
): Promise<PageResponse<NearbyPlace>> {
  const qs = buildQueryString({
    radiusKm: params?.radiusKm ?? 2,
    category: params?.category,
    page: params?.page ?? 0,
    size: params?.size ?? 20,
  });

  return apiRequest<PageResponse<NearbyPlace>>(
    `/api/v1/properties/${id}/nearby-places${qs}`,
    {
      method: "GET",
      signal,
    }
  );
}

export function fetchLocalityPriceSummary(
  localityCode: string,
  params?: { transactionType?: TransactionType; bhk?: number },
  signal?: AbortSignal
): Promise<PriceAnalyticsSummary> {
  const qs = buildQueryString({
    transactionType: params?.transactionType ?? "RENT",
    bhk: params?.bhk,
  });

  return apiRequest<PriceAnalyticsSummary>(
    `/api/v1/analytics/localities/${encodeURIComponent(localityCode)}/summary${qs}`,
    {
      method: "GET",
      token: null,
      signal,
    }
  );
}

export function fetchSocietyPriceSummary(
  societyId: number,
  params?: { transactionType?: TransactionType; bhk?: number },
  signal?: AbortSignal
): Promise<PriceAnalyticsSummary> {
  const qs = buildQueryString({
    transactionType: params?.transactionType ?? "RENT",
    bhk: params?.bhk,
  });

  return apiRequest<PriceAnalyticsSummary>(
    `/api/v1/analytics/societies/${societyId}/summary${qs}`,
    {
      method: "GET",
      token: null,
      signal,
    }
  );
}

export function fetchPropertyContact(
  id: number | string,
  signal?: AbortSignal
): Promise<PropertyContact> {
  return apiRequest<PropertyContact>(`/api/v1/properties/${id}/contact`, {
    method: "GET",
    signal,
  });
}

export function reportProperty(
  id: number | string,
  payload: CreateListingReportRequest
): Promise<ListingReportSummary> {
  return apiRequest<ListingReportSummary>(`/api/v1/properties/${id}/reports`, {
    method: "POST",
    body: payload,
  });
}

export function fetchAmenities(signal?: AbortSignal): Promise<Amenity[]> {
  return apiRequest<Amenity[]>("/api/v1/amenities", {
    method: "GET",
    token: null,
    signal,
  });
}

export function fetchSocieties(
  params?: { localityCode?: string; search?: string; size?: number },
  signal?: AbortSignal
): Promise<PageResponse<Society>> {
  const qs = buildQueryString({
    localityCode: params?.localityCode,
    search: params?.search,
    size: params?.size ?? 50,
  });
  return apiRequest<PageResponse<Society>>(`/api/v1/societies${qs}`, {
    method: "GET",
    token: null,
    signal,
  });
}

export function createSociety(
  payload: CreateSocietyRequest
): Promise<Society> {
  return apiRequest<Society>("/api/v1/societies", {
    method: "POST",
    body: payload,
  });
}

export function createProperty(
  payload: CreatePropertyRequest
): Promise<PropertyDetail> {
  return apiRequest<PropertyDetail>("/api/v1/properties", {
    method: "POST",
    body: payload,
  });
}

export function fetchMyProperties(
  page = 0,
  size = 20,
  signal?: AbortSignal
): Promise<PageResponse<PropertySummary>> {
  return apiRequest<PageResponse<PropertySummary>>(
    `/api/v1/properties/mine?page=${page}&size=${size}`,
    {
      method: "GET",
      signal,
    }
  );
}

export function updatePropertyLocation(
  id: number | string,
  payload: UpdateCoordinatesRequest
): Promise<PropertyDetail> {
  return apiRequest<PropertyDetail>(`/api/v1/properties/${id}/location`, {
    method: "PUT",
    body: payload,
  });
}

export function upsertPropertyContact(
  id: number | string,
  payload: UpsertPropertyContactRequest
): Promise<PropertyContact> {
  return apiRequest<PropertyContact>(`/api/v1/properties/${id}/contact`, {
    method: "PUT",
    body: payload,
  });
}

export function fetchSavedProperties(
  page = 0,
  size = 20,
  signal?: AbortSignal
): Promise<PageResponse<SavedProperty>> {
  return apiRequest<PageResponse<SavedProperty>>(
    `/api/v1/bookmarks/properties?page=${page}&size=${size}`,
    {
      method: "GET",
      signal,
    }
  );
}

export function savePropertyBookmark(
  propertyId: number | string,
  note?: string
): Promise<SavedProperty> {
  return apiRequest<SavedProperty>(
    `/api/v1/bookmarks/properties/${propertyId}`,
    {
      method: "POST",
      body: note ? { note } : undefined,
    }
  );
}

export function removePropertyBookmark(
  propertyId: number | string
): Promise<void> {
  return apiRequest<void>(`/api/v1/bookmarks/properties/${propertyId}`, {
    method: "DELETE",
  });
}

export function fetchSavedSocieties(
  page = 0,
  size = 20,
  signal?: AbortSignal
): Promise<PageResponse<SavedSociety>> {
  return apiRequest<PageResponse<SavedSociety>>(
    `/api/v1/bookmarks/societies?page=${page}&size=${size}`,
    {
      method: "GET",
      signal,
    }
  );
}

export function saveSocietyBookmark(
  societyId: number | string,
  note?: string
): Promise<SavedSociety> {
  return apiRequest<SavedSociety>(`/api/v1/bookmarks/societies/${societyId}`, {
    method: "POST",
    body: note ? { note } : undefined,
  });
}

export function removeSocietyBookmark(
  societyId: number | string
): Promise<void> {
  return apiRequest<void>(`/api/v1/bookmarks/societies/${societyId}`, {
    method: "DELETE",
  });
}

// ---------------------------------------------------------
// Moderation & Price Analytics Ingestion
// ---------------------------------------------------------

export function fetchModerationProperties(
  status: ListingStatus = "PENDING_REVIEW",
  page = 0,
  size = 20,
  signal?: AbortSignal
): Promise<PageResponse<PropertySummary>> {
  return apiRequest<PageResponse<PropertySummary>>(
    `/api/v1/moderation/properties?status=${status}&page=${page}&size=${size}`,
    { method: "GET", signal }
  );
}

export function approvePropertyModeration(
  id: number,
  payload: ApprovePropertyRequest
): Promise<PropertyDetail> {
  return apiRequest<PropertyDetail>(
    `/api/v1/moderation/properties/${id}/approve`,
    { method: "POST", body: payload }
  );
}

export function rejectPropertyModeration(
  id: number,
  reason: string
): Promise<PropertyDetail> {
  return apiRequest<PropertyDetail>(
    `/api/v1/moderation/properties/${id}/reject`,
    { method: "POST", body: { reason } }
  );
}

export function archivePropertyModeration(
  id: number,
  reason: string
): Promise<PropertyDetail> {
  return apiRequest<PropertyDetail>(
    `/api/v1/moderation/properties/${id}/archive`,
    { method: "POST", body: { reason } }
  );
}

export function fetchModerationSocieties(
  status: VerificationStatus = "PENDING",
  page = 0,
  size = 20,
  signal?: AbortSignal
): Promise<PageResponse<Society>> {
  return apiRequest<PageResponse<Society>>(
    `/api/v1/moderation/societies?status=${status}&page=${page}&size=${size}`,
    { method: "GET", signal }
  );
}

export function verifySocietyModeration(
  id: number,
  reason?: string
): Promise<Society> {
  return apiRequest<Society>(`/api/v1/moderation/societies/${id}/verify`, {
    method: "POST",
    body: reason ? { reason } : undefined,
  });
}

export function rejectSocietyModeration(
  id: number,
  reason: string
): Promise<Society> {
  return apiRequest<Society>(`/api/v1/moderation/societies/${id}/reject`, {
    method: "POST",
    body: { reason },
  });
}

export function fetchModerationNearbyPlaces(
  status: PlaceVerificationStatus = "PENDING",
  page = 0,
  size = 20,
  signal?: AbortSignal
): Promise<PageResponse<NearbyPlace>> {
  return apiRequest<PageResponse<NearbyPlace>>(
    `/api/v1/moderation/nearby-places?status=${status}&page=${page}&size=${size}`,
    { method: "GET", signal }
  );
}

export function verifyNearbyPlaceModeration(
  id: number,
  reason?: string
): Promise<NearbyPlace> {
  return apiRequest<NearbyPlace>(
    `/api/v1/moderation/nearby-places/${id}/verify`,
    { method: "POST", body: reason ? { reason } : undefined }
  );
}

export function rejectNearbyPlaceModeration(
  id: number,
  reason: string
): Promise<NearbyPlace> {
  return apiRequest<NearbyPlace>(
    `/api/v1/moderation/nearby-places/${id}/reject`,
    { method: "POST", body: { reason } }
  );
}

export function fetchModerationPriceRecords(
  status: PriceVerificationStatus = "PENDING",
  page = 0,
  size = 20,
  signal?: AbortSignal
): Promise<PageResponse<PriceRecord>> {
  return apiRequest<PageResponse<PriceRecord>>(
    `/api/v1/moderation/price-records?status=${status}&page=${page}&size=${size}`,
    { method: "GET", signal }
  );
}

export function createPriceRecord(
  payload: CreatePriceRecordRequest
): Promise<PriceRecord> {
  return apiRequest<PriceRecord>("/api/v1/analytics/price-records", {
    method: "POST",
    body: payload,
  });
}

export function verifyPriceRecordModeration(id: number): Promise<PriceRecord> {
  return apiRequest<PriceRecord>(
    `/api/v1/moderation/price-records/${id}/verify`,
    { method: "POST" }
  );
}

export function rejectPriceRecordModeration(id: number): Promise<PriceRecord> {
  return apiRequest<PriceRecord>(
    `/api/v1/moderation/price-records/${id}/reject`,
    { method: "POST" }
  );
}

export function fetchModerationReports(
  status?: ReportStatus,
  page = 0,
  size = 20,
  signal?: AbortSignal
): Promise<PageResponse<ListingReport>> {
  const qs = buildQueryString({ status, page, size });
  return apiRequest<PageResponse<ListingReport>>(
    `/api/v1/moderation/reports${qs}`,
    { method: "GET", signal }
  );
}

export function startReportReviewModeration(
  id: number,
  reason?: string
): Promise<ListingReport> {
  return apiRequest<ListingReport>(`/api/v1/moderation/reports/${id}/review`, {
    method: "POST",
    body: reason ? { reason } : undefined,
  });
}

export function resolveReportModeration(
  id: number,
  reason: string
): Promise<ListingReport> {
  return apiRequest<ListingReport>(
    `/api/v1/moderation/reports/${id}/resolve`,
    { method: "POST", body: { reason } }
  );
}

export function rejectReportModeration(
  id: number,
  reason: string
): Promise<ListingReport> {
  return apiRequest<ListingReport>(`/api/v1/moderation/reports/${id}/reject`, {
    method: "POST",
    body: { reason },
  });
}

export function closeReportModeration(
  id: number,
  reason: string
): Promise<ListingReport> {
  return apiRequest<ListingReport>(`/api/v1/moderation/reports/${id}/close`, {
    method: "POST",
    body: { reason },
  });
}

export type AuditTargetType =
  | "properties"
  | "societies"
  | "reports"
  | "nearby-places";

export function fetchModerationAuditHistory(
  targetType: AuditTargetType,
  id: number,
  signal?: AbortSignal
): Promise<PageResponse<ModerationAuditLog>> {
  return apiRequest<PageResponse<ModerationAuditLog>>(
    `/api/v1/moderation/${targetType}/${id}/audit?size=20`,
    { method: "GET", signal }
  );
}
