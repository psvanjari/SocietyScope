"use client";

import { useCallback, useEffect, useMemo, useState, type FormEvent } from "react";
import PriceAnalyticsCard from "@/components/analytics/PriceAnalyticsCard";
import DynamicMap from "@/components/map/DynamicMap";
import type { MapMarker } from "@/components/map/LeafletMapInner";
import PropertyCard from "@/components/property/PropertyCard";
import { ApiClientError, fetchLocalities, searchProperties } from "@/lib/api";
import {
  formatCarpetArea,
  formatInr,
  formatRoomConfiguration,
  type RoomConfiguration,
} from "@/lib/formatters";
import type { PageResponse } from "@/types/api";
import type { Locality } from "@/types/geography";
import type {
  FurnishingStatus,
  PropertySearchParams,
  PropertySearchResult,
  PropertyType,
  TenantPreference,
} from "@/types/property";

interface HubPreset {
  label: string;
  localityCode: string;
  latitude: number;
  longitude: number;
}

const PMR_HUB_PRESETS: HubPreset[] = [
  {
    label: "Baner Phata",
    localityCode: "BANER",
    latitude: 18.559,
    longitude: 73.7868,
  },
  {
    label: "Wakad Chowk",
    localityCode: "WAKAD",
    latitude: 18.5987,
    longitude: 73.7615,
  },
  {
    label: "Hinjawadi Ph-1",
    localityCode: "HINJAWADI",
    latitude: 18.5913,
    longitude: 73.7389,
  },
  {
    label: "Kharadi EON",
    localityCode: "KHARADI",
    latitude: 18.5515,
    longitude: 73.9348,
  },
];

export default function PropertyDiscoveryFeed() {
  const [localities, setLocalities] = useState<Locality[]>([]);
  const [localityCode, setLocalityCode] = useState<string>("");
  const [minRent, setMinRent] = useState<string>("");
  const [maxRent, setMaxRent] = useState<string>("");
  const [propertyType, setPropertyType] = useState<string>("");
  const [roomConfiguration, setRoomConfiguration] = useState<string>("");
  const [bhk, setBhk] = useState<string>("");
  const [furnishingStatus, setFurnishingStatus] = useState<string>("");
  const [tenantPreference, setTenantPreference] = useState<string>("");

  const [spatialEnabled, setSpatialEnabled] = useState<boolean>(false);
  const [showMap, setShowMap] = useState<boolean>(true);
  const [latitude, setLatitude] = useState<string>("18.5590");
  const [longitude, setLongitude] = useState<string>("73.7868");
  const [radiusKm, setRadiusKm] = useState<string>("3");

  const [appliedParams, setAppliedParams] = useState<PropertySearchParams>({
    page: 0,
    size: 12,
    sortBy: "createdAt",
    sortDir: "DESC",
  });

  const [results, setResults] =
    useState<PageResponse<PropertySearchResult> | null>(null);
  const [loading, setLoading] = useState<boolean>(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    const controller = new AbortController();

    void Promise.resolve().then(async () => {
      try {
        const page = await fetchLocalities(controller.signal);
        if (!controller.signal.aborted) {
          setLocalities(page.items);
        }
      } catch {
        // Locality presets fall back gracefully if unavailable
      }
    });

    return () => {
      controller.abort();
    };
  }, []);

  useEffect(() => {
    const controller = new AbortController();

    void Promise.resolve().then(async () => {
      if (controller.signal.aborted) return;
      setLoading(true);
      setError(null);

      try {
        const page = await searchProperties(appliedParams, controller.signal);
        if (!controller.signal.aborted) {
          setResults(page);
          setLoading(false);
        }
      } catch (err: unknown) {
        if (controller.signal.aborted) return;
        setResults(null);
        setError(
          err instanceof ApiClientError
            ? err.message
            : "Failed to search properties"
        );
        setLoading(false);
      }
    });

    return () => {
      controller.abort();
    };
  }, [appliedParams]);

  const buildSearchParams = useCallback(
    (targetPage: number): PropertySearchParams => {
      const parsedMin = minRent.trim() ? Number(minRent) : undefined;
      const parsedMax = maxRent.trim() ? Number(maxRent) : undefined;
      const parsedBhk = bhk.trim() ? Number(bhk) : undefined;

      const params: PropertySearchParams = {
        localityCode: localityCode || undefined,
        minRentInr:
          parsedMin !== undefined && Number.isFinite(parsedMin)
            ? parsedMin
            : undefined,
        maxRentInr:
          parsedMax !== undefined && Number.isFinite(parsedMax)
            ? parsedMax
            : undefined,
        propertyType: (propertyType || undefined) as PropertyType | undefined,
        roomConfiguration: (roomConfiguration || undefined) as
          | RoomConfiguration
          | undefined,
        bhk:
          parsedBhk !== undefined && Number.isFinite(parsedBhk)
            ? parsedBhk
            : undefined,
        furnishingStatus: (furnishingStatus || undefined) as
          | FurnishingStatus
          | undefined,
        tenantPreference: (tenantPreference || undefined) as
          | TenantPreference
          | undefined,
        page: targetPage,
        size: 12,
      };

      if (spatialEnabled) {
        const lat = Number(latitude);
        const lng = Number(longitude);
        const rad = Number(radiusKm);
        if (
          Number.isFinite(lat) &&
          Number.isFinite(lng) &&
          Number.isFinite(rad) &&
          rad > 0
        ) {
          params.latitude = lat;
          params.longitude = lng;
          params.radiusKm = rad;
          params.sortBy = "distanceKm";
          params.sortDir = "ASC";
        }
      } else {
        params.sortBy = "createdAt";
        params.sortDir = "DESC";
      }

      return params;
    },
    [
      localityCode,
      minRent,
      maxRent,
      propertyType,
      roomConfiguration,
      bhk,
      furnishingStatus,
      tenantPreference,
      spatialEnabled,
      latitude,
      longitude,
      radiusKm,
    ]
  );

  const handleSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setAppliedParams(buildSearchParams(0));
  };

  const handleReset = () => {
    setLocalityCode("");
    setMinRent("");
    setMaxRent("");
    setPropertyType("");
    setRoomConfiguration("");
    setBhk("");
    setFurnishingStatus("");
    setTenantPreference("");
    setSpatialEnabled(false);
    setAppliedParams({
      page: 0,
      size: 12,
      sortBy: "createdAt",
      sortDir: "DESC",
    });
  };

  const applyHubPreset = (preset: HubPreset) => {
    setSpatialEnabled(true);
    setLatitude(preset.latitude.toFixed(4));
    setLongitude(preset.longitude.toFixed(4));
    if (!radiusKm || Number(radiusKm) <= 0) {
      setRadiusKm("3");
    }
    setLocalityCode("");
  };

  const activeLocality = localities.find(
    (loc) => loc.localityCode === appliedParams.localityCode
  );

  const discoveryMapMarkers = useMemo<MapMarker[]>(() => {
    const list: MapMarker[] = [];

    if (
      appliedParams.latitude != null &&
      appliedParams.longitude != null
    ) {
      list.push({
        id: "search-center",
        latitude: appliedParams.latitude,
        longitude: appliedParams.longitude,
        title: "Search Center",
        subtitle: `Radius: ${appliedParams.radiusKm ?? 3} km`,
        badgeText: "PostGIS Origin",
        variant: "target",
      });
    }

    for (const p of results?.items ?? []) {
      if (p.latitude == null || p.longitude == null) continue;
      list.push({
        id: `prop-${p.id}`,
        latitude: p.latitude,
        longitude: p.longitude,
        title: p.propertyTitle,
        badgeText: `${formatInr(p.monthlyRentInr)} / month`,
        subtitle: `${formatRoomConfiguration(p.roomConfiguration, p.bhk)} · ${formatCarpetArea(p.carpetAreaStatus, p.carpetAreaSqft)} · ${p.localityName}`,
        href: `/properties/${p.id}`,
        variant: "property",
      });
    }

    return list;
  }, [appliedParams, results]);

  const handleMapPickCenter = useCallback(
    (pickedLat: number, pickedLng: number) => {
      setSpatialEnabled(true);
      setLatitude(String(pickedLat));
      setLongitude(String(pickedLng));
      const rad = Number(radiusKm) > 0 ? Number(radiusKm) : 3;
      if (!radiusKm || Number(radiusKm) <= 0) {
        setRadiusKm("3");
      }
      setAppliedParams((prev) => ({
        ...prev,
        localityCode: undefined,
        latitude: pickedLat,
        longitude: pickedLng,
        radiusKm: rad,
        page: 0,
        sortBy: "distanceKm",
        sortDir: "ASC",
      }));
    },
    [radiusKm]
  );

  return (
    <div className="space-y-6">
      {/* Filter Form */}
      <form
        onSubmit={handleSubmit}
        className="rounded-2xl border border-slate-800 bg-slate-900/90 p-5 shadow-xl"
      >
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
          <div>
            <label
              htmlFor="filter-locality"
              className="mb-1.5 block text-xs font-medium text-slate-300"
            >
              Locality
            </label>
            <select
              id="filter-locality"
              value={localityCode}
              onChange={(e) => setLocalityCode(e.target.value)}
              className="w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-white outline-none focus:border-indigo-500"
            >
              <option value="">All PMR Localities</option>
              {localities.map((loc) => (
                <option key={loc.localityCode} value={loc.localityCode}>
                  {loc.localityName}
                  {loc.jurisdiction ? ` (${loc.jurisdiction.jurisdictionCode})` : ""}
                </option>
              ))}
            </select>
          </div>

          <div className="grid grid-cols-2 gap-2">
            <div>
              <label
                htmlFor="filter-min-rent"
                className="mb-1.5 block text-xs font-medium text-slate-300"
              >
                Min Rent (₹)
              </label>
              <input
                id="filter-min-rent"
                type="number"
                min={0}
                step={1000}
                value={minRent}
                onChange={(e) => setMinRent(e.target.value)}
                placeholder="15000"
                className="w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-white placeholder-slate-500 outline-none focus:border-indigo-500"
              />
            </div>
            <div>
              <label
                htmlFor="filter-max-rent"
                className="mb-1.5 block text-xs font-medium text-slate-300"
              >
                Max Rent (₹)
              </label>
              <input
                id="filter-max-rent"
                type="number"
                min={0}
                step={1000}
                value={maxRent}
                onChange={(e) => setMaxRent(e.target.value)}
                placeholder="45000"
                className="w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-white placeholder-slate-500 outline-none focus:border-indigo-500"
              />
            </div>
          </div>

          <div className="grid grid-cols-2 gap-2">
            <div>
              <label
                htmlFor="filter-room-config"
                className="mb-1.5 block text-xs font-medium text-slate-300"
              >
                Config
              </label>
              <select
                id="filter-room-config"
                value={roomConfiguration}
                onChange={(e) => {
                  setRoomConfiguration(e.target.value);
                  if (e.target.value && e.target.value !== "BHK") {
                    setBhk("");
                  }
                }}
                className="w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-white outline-none focus:border-indigo-500"
              >
                <option value="">Any</option>
                <option value="BHK">BHK</option>
                <option value="RK">1 RK</option>
                <option value="STUDIO">Studio</option>
                <option value="SHARED_ROOM">Shared Room</option>
                <option value="PG">PG</option>
              </select>
            </div>
            <div>
              <label
                htmlFor="filter-bhk"
                className="mb-1.5 block text-xs font-medium text-slate-300"
              >
                BHK
              </label>
              <select
                id="filter-bhk"
                value={bhk}
                disabled={
                  roomConfiguration !== "" && roomConfiguration !== "BHK"
                }
                onChange={(e) => setBhk(e.target.value)}
                className="w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-white outline-none focus:border-indigo-500 disabled:opacity-50"
              >
                <option value="">Any</option>
                <option value="1">1 BHK</option>
                <option value="2">2 BHK</option>
                <option value="3">3 BHK</option>
                <option value="4">4 BHK</option>
              </select>
            </div>
          </div>

          <div className="grid grid-cols-2 gap-2">
            <div>
              <label
                htmlFor="filter-furnishing"
                className="mb-1.5 block text-xs font-medium text-slate-300"
              >
                Furnishing
              </label>
              <select
                id="filter-furnishing"
                value={furnishingStatus}
                onChange={(e) => setFurnishingStatus(e.target.value)}
                className="w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-white outline-none focus:border-indigo-500"
              >
                <option value="">Any</option>
                <option value="FURNISHED">Furnished</option>
                <option value="SEMI_FURNISHED">Semi-Furnished</option>
                <option value="UNFURNISHED">Unfurnished</option>
              </select>
            </div>
            <div>
              <label
                htmlFor="filter-tenant"
                className="mb-1.5 block text-xs font-medium text-slate-300"
              >
                Tenants
              </label>
              <select
                id="filter-tenant"
                value={tenantPreference}
                onChange={(e) => setTenantPreference(e.target.value)}
                className="w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-white outline-none focus:border-indigo-500"
              >
                <option value="">Any</option>
                <option value="FAMILY">Family</option>
                <option value="BACHELOR">Bachelor</option>
                <option value="ANY">All Welcome</option>
              </select>
            </div>
          </div>
        </div>

        {/* PostGIS Radius Search Controls */}
        <div className="mt-4 rounded-xl border border-slate-800 bg-slate-950/70 p-4">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <label className="inline-flex cursor-pointer items-center gap-2 text-xs font-medium text-slate-200">
              <input
                type="checkbox"
                checked={spatialEnabled}
                onChange={(e) => setSpatialEnabled(e.target.checked)}
                className="h-4 w-4 rounded border-slate-600 bg-slate-900 text-indigo-500"
              />
              Enable PostGIS Radius Search (WGS84 · sorted by distance km)
            </label>

            <div className="flex flex-wrap items-center gap-1.5">
              <span className="text-[11px] text-slate-500">Quick hubs:</span>
              {PMR_HUB_PRESETS.map((preset) => (
                <button
                  key={preset.label}
                  type="button"
                  onClick={() => applyHubPreset(preset)}
                  className="rounded-md border border-slate-700 bg-slate-900 px-2 py-1 text-[11px] text-slate-300 transition hover:border-indigo-500/40 hover:text-white"
                >
                  {preset.label}
                </button>
              ))}
            </div>
          </div>

          {spatialEnabled && (
            <div className="mt-3 grid gap-3 sm:grid-cols-4">
              <div>
                <label
                  htmlFor="spatial-lat"
                  className="mb-1 block text-[11px] text-slate-400"
                >
                  Latitude (WGS84)
                </label>
                <input
                  id="spatial-lat"
                  type="number"
                  step="0.0001"
                  value={latitude}
                  onChange={(e) => setLatitude(e.target.value)}
                  className="w-full rounded-lg border border-slate-700 bg-slate-900 px-3 py-1.5 text-xs text-white"
                />
              </div>
              <div>
                <label
                  htmlFor="spatial-lng"
                  className="mb-1 block text-[11px] text-slate-400"
                >
                  Longitude (WGS84)
                </label>
                <input
                  id="spatial-lng"
                  type="number"
                  step="0.0001"
                  value={longitude}
                  onChange={(e) => setLongitude(e.target.value)}
                  className="w-full rounded-lg border border-slate-700 bg-slate-900 px-3 py-1.5 text-xs text-white"
                />
              </div>
              <div>
                <label
                  htmlFor="spatial-radius"
                  className="mb-1 block text-[11px] text-slate-400"
                >
                  Radius (km)
                </label>
                <input
                  id="spatial-radius"
                  type="number"
                  min={0.5}
                  max={50}
                  step="0.5"
                  value={radiusKm}
                  onChange={(e) => setRadiusKm(e.target.value)}
                  className="w-full rounded-lg border border-slate-700 bg-slate-900 px-3 py-1.5 text-xs text-white"
                />
              </div>
              <div>
                <label
                  htmlFor="filter-property-type"
                  className="mb-1 block text-[11px] text-slate-400"
                >
                  Property Type
                </label>
                <select
                  id="filter-property-type"
                  value={propertyType}
                  onChange={(e) => setPropertyType(e.target.value)}
                  className="w-full rounded-lg border border-slate-700 bg-slate-900 px-3 py-1.5 text-xs text-white"
                >
                  <option value="">All Types</option>
                  <option value="APARTMENT">Apartment</option>
                  <option value="INDEPENDENT_HOUSE">Independent House</option>
                  <option value="VILLA">Villa</option>
                  <option value="PENTHOUSE">Penthouse</option>
                  <option value="OTHER">Other</option>
                </select>
              </div>
            </div>
          )}
        </div>

        <div className="mt-4 flex flex-wrap items-center justify-between gap-3">
          <p className="text-xs text-slate-400">
            Showing verified non-sample rental listings in the Pune Metropolitan Region
          </p>
          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={handleReset}
              className="rounded-xl border border-slate-700 bg-slate-800 px-4 py-2 text-xs font-medium text-slate-200 transition hover:bg-slate-700"
            >
              Reset
            </button>
            <button
              type="submit"
              className="rounded-xl bg-indigo-600 px-5 py-2 text-xs font-semibold text-white shadow-sm transition hover:bg-indigo-500"
            >
              Search Properties
            </button>
          </div>
        </div>
      </form>

      {/* Locality Market Benchmark when a locality filter is active */}
      {appliedParams.localityCode && (
        <PriceAnalyticsCard
          localityCode={appliedParams.localityCode}
          localityName={activeLocality?.localityName}
          defaultBhk={appliedParams.bhk ?? null}
        />
      )}

      {/* Results Header */}
      <div className="flex flex-wrap items-center justify-between gap-3 text-xs text-slate-400">
        <span>
          {loading
            ? "Searching PostGIS index..."
            : results
              ? `${results.totalElements} approved ${
                  results.totalElements === 1 ? "property" : "properties"
                } found`
              : "No results"}
        </span>
        <div className="flex flex-wrap items-center gap-3">
          {appliedParams.radiusKm != null && (
            <span className="text-emerald-400">
              Within {appliedParams.radiusKm} km of ({appliedParams.latitude},{" "}
              {appliedParams.longitude})
            </span>
          )}
          <button
            type="button"
            onClick={() => setShowMap((prev) => !prev)}
            className="rounded-lg border border-slate-700 bg-slate-900 px-3 py-1 text-xs font-medium text-slate-200 transition hover:bg-slate-800"
          >
            {showMap ? "Hide Map" : "Show Map"}
          </button>
        </div>
      </div>

      {/* Interactive OpenStreetMap Discovery View */}
      {showMap && (
        <section className="space-y-2 rounded-2xl border border-slate-800 bg-slate-900/80 p-4 shadow-lg">
          <div className="flex flex-wrap items-center justify-between gap-2 text-[11px] text-slate-400">
            <span>
              Interactive PMR Map · Click any marker for details
              {spatialEnabled
                ? " · Click anywhere on the map to move the PostGIS radius center"
                : " · Enable radius search above (or click map) to filter by distance"}
            </span>
            <span className="flex items-center gap-3">
              <span className="inline-flex items-center gap-1">
                <span className="h-2.5 w-2.5 rounded-full bg-emerald-500" />
                Properties
              </span>
              <span className="inline-flex items-center gap-1">
                <span className="h-2.5 w-2.5 rounded-full bg-sky-500" />
                Search Center
              </span>
            </span>
          </div>
          <DynamicMap
            center={[
              appliedParams.latitude ?? (Number(latitude) || 18.5679),
              appliedParams.longitude ?? (Number(longitude) || 73.8),
            ]}
            zoom={12}
            heightClass="h-80 sm:h-96"
            markers={discoveryMapMarkers}
            radiusCircle={
              appliedParams.latitude != null &&
              appliedParams.longitude != null &&
              appliedParams.radiusKm != null
                ? {
                    latitude: appliedParams.latitude,
                    longitude: appliedParams.longitude,
                    radiusKm: appliedParams.radiusKm,
                  }
                : null
            }
            interactivePick={spatialEnabled}
            onPickCoordinates={handleMapPickCenter}
            fitBoundsToContent={discoveryMapMarkers.length > 0}
          />
          <p className="text-[11px] text-slate-500">
            Base map tiles: <strong className="text-slate-300">© OpenStreetMap contributors</strong>
          </p>
        </section>
      )}

      {/* Results Content */}
      {error && (
        <div
          role="alert"
          className="rounded-xl border border-rose-500/40 bg-rose-500/10 p-4 text-sm text-rose-300"
        >
          {error}
        </div>
      )}

      {!loading && !error && results && results.items.length === 0 && (
        <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-10 text-center">
          <p className="text-base font-medium text-slate-200">
            No approved properties match these filters yet
          </p>
          <p className="mt-1.5 text-xs text-slate-400">
            Try widening your rent range, increasing the PostGIS search radius, or resetting filters.
          </p>
        </div>
      )}

      {!error && results && results.items.length > 0 && (
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          {results.items.map((property) => (
            <PropertyCard key={property.id} property={property} />
          ))}
        </div>
      )}

      {/* Pagination */}
      {results && results.totalPages > 1 && (
        <div className="flex items-center justify-between border-t border-slate-800 pt-4 text-xs text-slate-400">
          <span>
            Page {results.page + 1} of {results.totalPages}
          </span>
          <div className="flex gap-2">
            <button
              type="button"
              disabled={results.first}
              onClick={() =>
                setAppliedParams((prev) => ({
                  ...prev,
                  page: Math.max(0, (prev.page ?? 0) - 1),
                }))
              }
              className="rounded-lg border border-slate-700 bg-slate-900 px-3 py-1.5 text-slate-200 transition hover:bg-slate-800 disabled:opacity-40"
            >
              Previous
            </button>
            <button
              type="button"
              disabled={results.last}
              onClick={() =>
                setAppliedParams((prev) => ({
                  ...prev,
                  page: (prev.page ?? 0) + 1,
                }))
              }
              className="rounded-lg border border-slate-700 bg-slate-900 px-3 py-1.5 text-slate-200 transition hover:bg-slate-800 disabled:opacity-40"
            >
              Next
            </button>
          </div>
        </div>
      )}
    </div>
  );
}
