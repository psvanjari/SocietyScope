import Link from "next/link";
import {
  formatCarpetArea,
  formatDistanceKm,
  formatEnumLabel,
  formatInr,
  formatRoomConfiguration,
} from "@/lib/formatters";
import type { PropertySearchResult } from "@/types/property";

interface PropertyCardProps {
  property: PropertySearchResult;
}

export default function PropertyCard({ property }: PropertyCardProps) {
  const distanceLabel = formatDistanceKm(property.distanceKm);
  const areaLabel = formatCarpetArea(
    property.carpetAreaStatus,
    property.carpetAreaSqft
  );
  const configLabel = formatRoomConfiguration(
    property.roomConfiguration,
    property.bhk
  );

  return (
    <Link
      href={`/properties/${property.id}`}
      className="group flex flex-col justify-between rounded-xl border border-slate-800 bg-slate-900/90 p-5 shadow-lg transition hover:border-indigo-500/50 hover:bg-slate-900"
    >
      <div>
        <div className="flex items-start justify-between gap-3">
          <span className="rounded-full border border-slate-700 bg-slate-950 px-2.5 py-0.5 text-[11px] font-medium text-slate-300">
            {property.localityName}
          </span>
          {distanceLabel && (
            <span className="rounded-full border border-emerald-500/30 bg-emerald-500/10 px-2.5 py-0.5 text-[11px] font-semibold text-emerald-300">
              {distanceLabel}
            </span>
          )}
        </div>

        <h3 className="mt-3 line-clamp-2 text-base font-semibold text-white transition group-hover:text-indigo-300">
          {property.propertyTitle}
        </h3>

        <p className="mt-1 text-xs text-slate-400">
          {property.societyName
            ? `${property.societyName} · ${formatEnumLabel(property.propertyType)}`
            : formatEnumLabel(property.propertyType)}
        </p>

        <p className="mt-4 text-xl font-bold text-emerald-400">
          {formatInr(property.monthlyRentInr)}
          <span className="text-xs font-normal text-slate-400"> / month</span>
        </p>
      </div>

      <div className="mt-4 space-y-2 border-t border-slate-800 pt-3">
        <div className="flex flex-wrap items-center gap-2 text-xs text-slate-300">
          <span className="rounded-md bg-slate-800 px-2 py-0.5 font-medium">
            {configLabel}
          </span>
          <span
            className={`rounded-md px-2 py-0.5 ${
              property.carpetAreaStatus === "KNOWN"
                ? "bg-slate-800 text-slate-200"
                : "bg-slate-950 text-slate-400"
            }`}
          >
            {areaLabel}
          </span>
        </div>

        <div className="flex flex-wrap items-center gap-2 text-[11px] text-slate-400">
          {property.furnishingStatus && (
            <span>{formatEnumLabel(property.furnishingStatus)}</span>
          )}
          {property.tenantPreference && (
            <span>· {formatEnumLabel(property.tenantPreference)}</span>
          )}
        </div>
      </div>
    </Link>
  );
}
