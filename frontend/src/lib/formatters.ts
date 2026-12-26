export type CarpetAreaStatus = "KNOWN" | "UNKNOWN";

export type RoomConfiguration =
  | "BHK"
  | "RK"
  | "STUDIO"
  | "SHARED_ROOM"
  | "PG"
  | "OTHER";

export function formatInr(amount: number | null | undefined): string {
  if (amount == null || !Number.isFinite(amount)) {
    return "Price unavailable";
  }

  return new Intl.NumberFormat("en-IN", {
    style: "currency",
    currency: "INR",
    maximumFractionDigits: 0,
  }).format(amount);
}

export function formatCarpetArea(
  status: CarpetAreaStatus,
  sqft: number | null | undefined
): string {
  if (status === "KNOWN" && sqft != null && sqft > 0) {
    return `${new Intl.NumberFormat("en-IN", {
      maximumFractionDigits: 2,
    }).format(sqft)} sq. ft.`;
  }

  return "Area not available";
}

export function formatRoomConfiguration(
  config: RoomConfiguration | null | undefined,
  bhk: number | null | undefined
): string {
  if (!config) {
    return "Unspecified configuration";
  }

  switch (config) {
    case "BHK":
      return bhk != null && bhk > 0 ? `${bhk} BHK` : "BHK";
    case "RK":
      return "1 RK";
    case "STUDIO":
      return "Studio";
    case "SHARED_ROOM":
      return "Shared Room";
    case "PG":
      return "PG";
    case "OTHER":
      return "Other";
  }
}

export function formatDistanceKm(
  distanceKm: number | null | undefined
): string | null {
  if (distanceKm == null || !Number.isFinite(distanceKm)) {
    return null;
  }

  return `${distanceKm.toFixed(2)} km`;
}

export function formatEnumLabel(value: string | null | undefined): string {
  if (!value) {
    return "Not specified";
  }
  return value
    .toLowerCase()
    .split("_")
    .map((part) => (part.length > 0 ? part[0].toUpperCase() + part.slice(1) : ""))
    .join(" ");
}

export function formatShortDate(iso: string | null | undefined): string {
  if (!iso) {
    return "—";
  }
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) {
    return "—";
  }
  return new Intl.DateTimeFormat("en-IN", {
    day: "numeric",
    month: "short",
    year: "numeric",
  }).format(date);
}
