
import type { HealthResponse } from "@/types/health";

const API_BASE_URL = process.env.NEXT_PUBLIC_API_BASE_URL;

if (!API_BASE_URL) {
  throw new Error(
    "NEXT_PUBLIC_API_BASE_URL is not configured"
  );
}

export async function fetchBackendHealth(
  signal?: AbortSignal
): Promise<HealthResponse> {

  const response = await fetch(
    `${API_BASE_URL}/api/v1/health`,
    {
      method: "GET",
      headers: {
        Accept: "application/json",
      },
      cache: "no-store",
      signal,
    }
  );

  // A 503 is an expected health-check response.
  // The backend returns a valid HealthResponse JSON body.
  if (!response.ok && response.status !== 503) {
    throw new Error(
      `Backend request failed with HTTP ${response.status}`
    );
  }

  return (await response.json()) as HealthResponse;
}
