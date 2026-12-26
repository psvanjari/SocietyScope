import type { ApiErrorBody, FieldErrorDetail } from "@/types/api";
import type {
  AuthResponse,
  LoginRequest,
  RegisterRequest,
  UserSummary,
} from "@/types/auth";
import type { HealthResponse } from "@/types/health";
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
