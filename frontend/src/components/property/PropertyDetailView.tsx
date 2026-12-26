"use client";

import Link from "next/link";
import { useEffect, useMemo, useState, type FormEvent } from "react";
import PriceAnalyticsCard from "@/components/analytics/PriceAnalyticsCard";
import DynamicMap from "@/components/map/DynamicMap";
import type { MapMarker } from "@/components/map/LeafletMapInner";
import PropertyBookmarkActions from "@/components/property/PropertyBookmarkActions";
import { useAuth } from "@/components/auth/AuthContext";
import {
  ApiClientError,
  fetchPropertyContact,
  fetchPropertyDetail,
  fetchPropertyNearbyPlaces,
  reportProperty,
} from "@/lib/api";
import {
  formatCarpetArea,
  formatDistanceKm,
  formatEnumLabel,
  formatInr,
  formatRoomConfiguration,
  formatShortDate,
} from "@/lib/formatters";
import type { PageResponse } from "@/types/api";
import type { NearbyPlace } from "@/types/geography";
import type {
  PropertyContact,
  PropertyDetail,
  ReportReason,
} from "@/types/property";

const REPORT_REASONS: { value: ReportReason; label: string }[] = [
  { value: "INCORRECT_INFORMATION", label: "Incorrect information" },
  { value: "UNAVAILABLE_PROPERTY", label: "Property no longer available" },
  { value: "DUPLICATE_LISTING", label: "Duplicate listing" },
  { value: "FAKE_LISTING", label: "Suspected fake listing" },
  { value: "INAPPROPRIATE_CONTENT", label: "Inappropriate content" },
  { value: "OTHER", label: "Other issue" },
];

export default function PropertyDetailView({
  propertyId,
}: {
  propertyId: string;
}) {
  const { isAuthenticated } = useAuth();

  const [property, setProperty] = useState<PropertyDetail | null>(null);
  const [loading, setLoading] = useState<boolean>(true);
  const [error, setError] = useState<string | null>(null);
  const [notFound, setNotFound] = useState<boolean>(false);

  const [nearbyRadius, setNearbyRadius] = useState<number>(2);
  const [nearbyCategory, setNearbyCategory] = useState<string>("");
  const [nearbyPlaces, setNearbyPlaces] =
    useState<PageResponse<NearbyPlace> | null>(null);
  const [nearbyLoading, setNearbyLoading] = useState<boolean>(false);
  const [nearbyError, setNearbyError] = useState<string | null>(null);

  const [contact, setContact] = useState<PropertyContact | null>(null);
  const [contactLoading, setContactLoading] = useState<boolean>(false);
  const [contactStatusMessage, setContactStatusMessage] = useState<
    string | null
  >(null);
  const [contactRequiresLogin, setContactRequiresLogin] =
    useState<boolean>(false);

  const [reportOpen, setReportOpen] = useState<boolean>(false);
  const [reportReason, setReportReason] = useState<ReportReason>(
    "INCORRECT_INFORMATION"
  );
  const [reportDescription, setReportDescription] = useState<string>("");
  const [reportSubmitting, setReportSubmitting] = useState<boolean>(false);
  const [reportSuccess, setReportSuccess] = useState<string | null>(null);
  const [reportError, setReportError] = useState<string | null>(null);

  const detailMapMarkers = useMemo<MapMarker[]>(() => {
    if (!property || property.latitude == null || property.longitude == null) {
      return [];
    }

    const list: MapMarker[] = [
      {
        id: `property-${property.id}`,
        latitude: property.latitude,
        longitude: property.longitude,
        title: property.propertyTitle,
        badgeText: `${formatInr(property.monthlyRentInr)} / month`,
        subtitle: property.societyName ?? property.localityName,
        variant: "property",
      },
    ];

    for (const place of nearbyPlaces?.items ?? []) {
      if (place.latitude == null || place.longitude == null) continue;
      const dist = formatDistanceKm(place.distanceKm);
      list.push({
        id: `place-${place.id}`,
        latitude: place.latitude,
        longitude: place.longitude,
        title: place.placeName,
        badgeText: formatEnumLabel(place.placeCategory),
        subtitle: dist
          ? `${dist} · ${place.attributionText ?? "© OpenStreetMap contributors"}`
          : place.attributionText ?? "© OpenStreetMap contributors",
        variant: "place",
      });
    }

    return list;
  }, [property, nearbyPlaces]);

  useEffect(() => {
    const controller = new AbortController();

    void Promise.resolve().then(async () => {
      if (controller.signal.aborted) return;
      setLoading(true);
      setError(null);
      setNotFound(false);

      try {
        const detail = await fetchPropertyDetail(propertyId, controller.signal);
        if (!controller.signal.aborted) {
          setProperty(detail);
          setLoading(false);
        }
      } catch (err: unknown) {
        if (controller.signal.aborted) return;
        setProperty(null);
        if (err instanceof ApiClientError && err.status === 404) {
          setNotFound(true);
          setError("This property listing could not be found or is unavailable.");
        } else if (err instanceof ApiClientError) {
          setError(err.message);
        } else {
          setError("Unable to load property details.");
        }
        setLoading(false);
      }
    });

    return () => {
      controller.abort();
    };
  }, [propertyId]);

  useEffect(() => {
    if (!property || property.latitude == null || property.longitude == null) {
      return;
    }

    const controller = new AbortController();

    void Promise.resolve().then(async () => {
      if (controller.signal.aborted) return;
      setNearbyLoading(true);
      setNearbyError(null);

      try {
        const places = await fetchPropertyNearbyPlaces(
          property.id,
          {
            radiusKm: nearbyRadius,
            category: nearbyCategory || undefined,
            size: 12,
          },
          controller.signal
        );
        if (!controller.signal.aborted) {
          setNearbyPlaces(places);
          setNearbyLoading(false);
        }
      } catch (err: unknown) {
        if (controller.signal.aborted) return;
        setNearbyPlaces(null);
        setNearbyError(
          err instanceof ApiClientError
            ? err.message
            : "Unable to load nearby places"
        );
        setNearbyLoading(false);
      }
    });

    return () => {
      controller.abort();
    };
  }, [property, nearbyRadius, nearbyCategory]);

  const handleRevealContact = async () => {
    setContactLoading(true);
    setContactStatusMessage(null);
    setContactRequiresLogin(false);

    try {
      const result = await fetchPropertyContact(propertyId);
      setContact(result);
    } catch (err: unknown) {
      setContact(null);
      if (err instanceof ApiClientError) {
        if (err.status === 401) {
          setContactRequiresLogin(true);
          setContactStatusMessage(
            "Please sign in to view owner contact details."
          );
        } else if (err.status === 404) {
          setContactStatusMessage(
            "Contact details are not available for this listing."
          );
        } else if (err.status === 403) {
          setContactStatusMessage(
            "You do not have permission to view these contact details."
          );
        } else {
          setContactStatusMessage(err.message);
        }
      } else {
        setContactStatusMessage("Unable to fetch contact details.");
      }
    } finally {
      setContactLoading(false);
    }
  };

  const handleReportSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setReportSubmitting(true);
    setReportError(null);
    setReportSuccess(null);

    try {
      const created = await reportProperty(propertyId, {
        reportReason,
        description: reportDescription.trim() || undefined,
      });
      setReportSuccess(
        `Report #${created.id} submitted for moderation review. Thank you.`
      );
      setReportDescription("");
      setReportOpen(false);
    } catch (err: unknown) {
      if (err instanceof ApiClientError) {
        setReportError(err.message);
      } else {
        setReportError("Unable to submit report.");
      }
    } finally {
      setReportSubmitting(false);
    }
  };

  if (loading) {
    return (
      <main className="mx-auto max-w-6xl px-6 py-12">
        <p className="text-sm text-slate-400">Loading property details...</p>
      </main>
    );
  }

  if (error || !property) {
    return (
      <main className="mx-auto max-w-3xl px-6 py-16">
        <div className="rounded-2xl border border-slate-800 bg-slate-900 p-8 text-center">
          <p className="text-xs font-semibold uppercase tracking-[0.2em] text-rose-400">
            {notFound ? "404 · Unavailable" : "Error"}
          </p>
          <h1 className="mt-2 text-2xl font-bold text-white">
            {error ?? "Listing unavailable"}
          </h1>
          <Link
            href="/"
            className="mt-6 inline-block rounded-xl bg-indigo-600 px-5 py-2.5 text-xs font-semibold text-white transition hover:bg-indigo-500"
          >
            Back to Discovery
          </Link>
        </div>
      </main>
    );
  }

  return (
    <main className="mx-auto max-w-6xl space-y-8 px-6 py-10">
      <div>
        <Link
          href="/"
          className="text-xs font-medium text-indigo-400 hover:text-indigo-300"
        >
          ← Back to all PMR properties
        </Link>
      </div>

      {/* Hero Summary Card */}
      <section className="rounded-2xl border border-slate-800 bg-slate-900/90 p-6 shadow-xl sm:p-8">
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div className="space-y-2">
            <div className="flex flex-wrap items-center gap-2">
              <span className="rounded-full border border-slate-700 bg-slate-950 px-3 py-0.5 text-xs font-medium text-slate-200">
                {property.localityName} ({property.localityCode})
              </span>
              <span
                className={`rounded-full border px-2.5 py-0.5 text-[11px] font-semibold ${
                  property.listingStatus === "APPROVED"
                    ? "border-emerald-500/30 bg-emerald-500/10 text-emerald-300"
                    : "border-amber-500/30 bg-amber-500/10 text-amber-300"
                }`}
              >
                {formatEnumLabel(property.listingStatus)}
              </span>
              {property.societyName && (
                <span className="rounded-full border border-indigo-500/30 bg-indigo-500/10 px-3 py-0.5 text-xs text-indigo-300">
                  {property.societyName}
                </span>
              )}
            </div>

            <h1 className="text-2xl font-bold tracking-tight text-white sm:text-3xl">
              {property.propertyTitle}
            </h1>
            <p className="text-xs text-slate-400">
              Listed {formatShortDate(property.createdAt)} · Source:{" "}
              {formatEnumLabel(property.sourceCode)}
            </p>
          </div>

          <div className="rounded-xl border border-emerald-500/20 bg-emerald-500/5 px-5 py-3 text-right">
            <p className="text-[11px] uppercase tracking-wider text-slate-400">
              Monthly Rent
            </p>
            <p className="mt-0.5 text-2xl font-bold text-emerald-400">
              {formatInr(property.monthlyRentInr)}
            </p>
          </div>
        </div>

        <PropertyBookmarkActions
          propertyId={property.id}
          societyId={property.societyId}
          societyName={property.societyName}
        />

        {/* Key Facts Grid */}
        <div className="mt-6 grid grid-cols-2 gap-3 sm:grid-cols-4">
          <div className="rounded-xl border border-slate-800 bg-slate-950/70 p-3.5">
            <p className="text-[11px] text-slate-400">Configuration</p>
            <p className="mt-1 text-sm font-semibold text-white">
              {formatRoomConfiguration(property.roomConfiguration, property.bhk)}
            </p>
          </div>
          <div className="rounded-xl border border-slate-800 bg-slate-950/70 p-3.5">
            <p className="text-[11px] text-slate-400">Carpet Area</p>
            <p className="mt-1 text-sm font-semibold text-white">
              {formatCarpetArea(
                property.carpetAreaStatus,
                property.carpetAreaSqft
              )}
            </p>
          </div>
          <div className="rounded-xl border border-slate-800 bg-slate-950/70 p-3.5">
            <p className="text-[11px] text-slate-400">Furnishing</p>
            <p className="mt-1 text-sm font-semibold text-white">
              {formatEnumLabel(property.furnishingStatus)}
            </p>
          </div>
          <div className="rounded-xl border border-slate-800 bg-slate-950/70 p-3.5">
            <p className="text-[11px] text-slate-400">Tenant Preference</p>
            <p className="mt-1 text-sm font-semibold text-white">
              {formatEnumLabel(property.tenantPreference)}
            </p>
          </div>
        </div>

        {property.description && (
          <div className="mt-6 border-t border-slate-800 pt-5">
            <h2 className="text-xs font-semibold uppercase tracking-wider text-slate-400">
              Description
            </h2>
            <p className="mt-2 whitespace-pre-line text-sm leading-relaxed text-slate-300">
              {property.description}
            </p>
          </div>
        )}

        {/* Amenities */}
        <div className="mt-6 border-t border-slate-800 pt-5">
          <h2 className="text-xs font-semibold uppercase tracking-wider text-slate-400">
            Amenities
          </h2>
          {property.amenities.length === 0 ? (
            <p className="mt-2 text-xs text-slate-500">
              No amenity records verified for this listing.
            </p>
          ) : (
            <div className="mt-3 flex flex-wrap gap-2">
              {property.amenities.map((item) => (
                <span
                  key={item.amenityCode}
                  className="inline-flex items-center gap-1.5 rounded-lg border border-slate-700 bg-slate-950 px-3 py-1.5 text-xs text-slate-200"
                >
                  <span>{item.amenityName}</span>
                  <span className="text-[10px] text-slate-400">
                    ({formatEnumLabel(item.verificationStatus)})
                  </span>
                </span>
              ))}
            </div>
          )}
        </div>
      </section>

      {/* Two-column Analytics & Private Contact */}
      <div className="grid gap-6 lg:grid-cols-3">
        <div className="space-y-6 lg:col-span-2">
          <PriceAnalyticsCard
            localityCode={property.localityCode}
            localityName={property.localityName}
            defaultBhk={property.bhk}
          />

          {property.societyId != null && (
            <PriceAnalyticsCard
              localityCode={property.localityCode}
              localityName={property.localityName}
              societyId={property.societyId}
              societyName={property.societyName}
              defaultBhk={property.bhk}
            />
          )}
        </div>

        {/* Private Contact & Reporting Column */}
        <div className="space-y-6">
          <section className="rounded-xl border border-slate-800 bg-slate-900/90 p-5 shadow-lg">
            <p className="text-[11px] font-semibold uppercase tracking-[0.18em] text-indigo-400">
              Protected Owner PII
            </p>
            <h2 className="mt-1 text-base font-semibold text-white">
              Owner Contact Details
            </h2>
            <p className="mt-1 text-xs text-slate-400">
              Protected behind authentication and property visibility checks.
            </p>

            {contact ? (
              <div className="mt-4 space-y-2 rounded-lg border border-emerald-500/30 bg-emerald-500/5 p-4 text-sm">
                <p className="font-semibold text-white">
                  {contact.contactName}
                </p>
                <p className="text-xs text-emerald-300">
                  Preferred: {formatEnumLabel(contact.preferredContactMethod)}
                </p>
                {contact.phoneNumber && (
                  <p className="text-xs text-slate-200">
                    Phone: <span className="font-mono">{contact.phoneNumber}</span>
                  </p>
                )}
                {contact.email && (
                  <p className="text-xs text-slate-200">
                    Email: <span className="font-mono">{contact.email}</span>
                  </p>
                )}
              </div>
            ) : (
              <div className="mt-4 space-y-3">
                {contactStatusMessage && (
                  <p className="rounded-lg border border-slate-800 bg-slate-950/80 px-3 py-2.5 text-xs text-slate-300">
                    {contactStatusMessage}
                  </p>
                )}

                {!isAuthenticated || contactRequiresLogin ? (
                  <Link
                    href={`/login?next=/properties/${property.id}`}
                    className="inline-block w-full rounded-xl bg-indigo-600 px-4 py-2.5 text-center text-xs font-semibold text-white transition hover:bg-indigo-500"
                  >
                    Sign in to reveal contact
                  </Link>
                ) : (
                  <button
                    type="button"
                    disabled={contactLoading}
                    onClick={handleRevealContact}
                    className="w-full rounded-xl bg-indigo-600 px-4 py-2.5 text-xs font-semibold text-white transition hover:bg-indigo-500 disabled:opacity-60"
                  >
                    {contactLoading
                      ? "Checking access..."
                      : "Reveal Contact Details"}
                  </button>
                )}
              </div>
            )}
          </section>

          {property.listingStatus === "APPROVED" && (
            <section className="rounded-xl border border-slate-800 bg-slate-900/90 p-5 shadow-lg">
              <div className="flex items-center justify-between">
                <h2 className="text-sm font-semibold text-white">
                  Spot an issue?
                </h2>
                {isAuthenticated && (
                  <button
                    type="button"
                    onClick={() => setReportOpen((prev) => !prev)}
                    className="text-xs font-medium text-indigo-400 hover:text-indigo-300"
                  >
                    {reportOpen ? "Cancel" : "Report listing"}
                  </button>
                )}
              </div>

              {reportSuccess && (
                <p className="mt-3 rounded-lg border border-emerald-500/30 bg-emerald-500/10 p-3 text-xs text-emerald-300">
                  {reportSuccess}
                </p>
              )}

              {!isAuthenticated && (
                <p className="mt-2 text-xs text-slate-400">
                  <Link
                    href={`/login?next=/properties/${property.id}`}
                    className="text-indigo-400 hover:text-indigo-300"
                  >
                    Sign in
                  </Link>{" "}
                  to flag stale, duplicate, or inaccurate listings.
                </p>
              )}

              {isAuthenticated && reportOpen && (
                <form onSubmit={handleReportSubmit} className="mt-3 space-y-3">
                  {reportError && (
                    <p className="text-xs text-rose-400">{reportError}</p>
                  )}
                  <select
                    value={reportReason}
                    onChange={(e) =>
                      setReportReason(e.target.value as ReportReason)
                    }
                    className="w-full rounded-lg border border-slate-700 bg-slate-950 px-3 py-2 text-xs text-white"
                  >
                    {REPORT_REASONS.map((r) => (
                      <option key={r.value} value={r.value}>
                        {r.label}
                      </option>
                    ))}
                  </select>
                  <textarea
                    rows={3}
                    maxLength={2000}
                    value={reportDescription}
                    onChange={(e) => setReportDescription(e.target.value)}
                    placeholder="Optional details for the moderation team..."
                    className="w-full rounded-lg border border-slate-700 bg-slate-950 px-3 py-2 text-xs text-white placeholder-slate-500"
                  />
                  <button
                    type="submit"
                    disabled={reportSubmitting}
                    className="w-full rounded-lg border border-rose-500/40 bg-rose-500/15 px-3 py-2 text-xs font-semibold text-rose-200 transition hover:bg-rose-500/25 disabled:opacity-60"
                  >
                    {reportSubmitting ? "Submitting..." : "Submit Report"}
                  </button>
                </form>
              )}
            </section>
          )}
        </div>
      </div>

      {/* Geospatial Coordinates & Nearby Places with Mandatory OSM Attribution */}
      <section className="rounded-2xl border border-slate-800 bg-slate-900/90 p-6 shadow-xl">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div>
            <p className="text-[11px] font-semibold uppercase tracking-[0.18em] text-indigo-400">
              PostGIS Geospatial Context (WGS84 · SRID 4326)
            </p>
            <h2 className="mt-1 text-lg font-semibold text-white">
              Nearby Verified Places
            </h2>
            {property.latitude != null && property.longitude != null && (
              <p className="mt-0.5 font-mono text-xs text-slate-400">
                Coordinates: {property.latitude.toFixed(5)},{" "}
                {property.longitude.toFixed(5)}
              </p>
            )}
          </div>

          {property.latitude != null && property.longitude != null && (
            <div className="flex flex-wrap items-center gap-2">
              <select
                aria-label="Nearby places radius"
                value={nearbyRadius}
                onChange={(e) => setNearbyRadius(Number(e.target.value))}
                className="rounded-lg border border-slate-700 bg-slate-950 px-3 py-1.5 text-xs text-white"
              >
                <option value={1}>Within 1 km</option>
                <option value={2}>Within 2 km</option>
                <option value={5}>Within 5 km</option>
              </select>
              <input
                type="text"
                value={nearbyCategory}
                onChange={(e) => setNearbyCategory(e.target.value.toUpperCase())}
                placeholder="Category (e.g. HOSPITAL)"
                className="w-44 rounded-lg border border-slate-700 bg-slate-950 px-3 py-1.5 text-xs text-white placeholder-slate-500"
              />
            </div>
          )}
        </div>

        {property.latitude == null || property.longitude == null ? (
          <p className="mt-4 rounded-xl border border-slate-800 bg-slate-950/60 p-4 text-xs text-slate-400">
            Spatial coordinates have not been assigned to this listing yet, so
            nearby-place distance queries are unavailable.
          </p>
        ) : (
          <div className="mt-4 space-y-4">
            <DynamicMap
              center={[property.latitude, property.longitude]}
              zoom={14}
              heightClass="h-80"
              markers={detailMapMarkers}
              radiusCircle={{
                latitude: property.latitude,
                longitude: property.longitude,
                radiusKm: nearbyRadius,
              }}
              fitBoundsToContent={detailMapMarkers.length > 1}
            />
            <div className="flex flex-wrap items-center gap-4 text-[11px] text-slate-400">
              <span className="inline-flex items-center gap-1.5">
                <span className="h-2.5 w-2.5 rounded-full bg-emerald-500" />
                This Listing
              </span>
              <span className="inline-flex items-center gap-1.5">
                <span className="h-2.5 w-2.5 rounded-full bg-amber-400" />
                Verified Nearby Places
              </span>
            </div>

            {nearbyLoading ? (
              <p className="text-xs text-slate-400">
                Querying PostGIS geography index...
              </p>
            ) : nearbyError ? (
              <p className="text-xs text-rose-400">{nearbyError}</p>
            ) : !nearbyPlaces || nearbyPlaces.items.length === 0 ? (
              <p className="rounded-xl border border-slate-800 bg-slate-950/60 p-4 text-xs text-slate-400">
                No verified nearby places found within {nearbyRadius} km.
              </p>
            ) : (
              <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
                {nearbyPlaces.items.map((place) => (
                  <div
                    key={place.id}
                    className="rounded-xl border border-slate-800 bg-slate-950/70 p-4"
                  >
                    <div className="flex items-start justify-between gap-2">
                      <span className="rounded-md bg-slate-800 px-2 py-0.5 text-[10px] font-semibold uppercase tracking-wide text-slate-300">
                        {formatEnumLabel(place.placeCategory)}
                      </span>
                      {place.distanceKm != null && (
                        <span className="text-xs font-semibold text-emerald-400">
                          {formatDistanceKm(place.distanceKm)}
                        </span>
                      )}
                    </div>
                    <p className="mt-2 text-sm font-semibold text-white">
                      {place.placeName}
                    </p>
                    <p className="mt-1 text-[11px] text-slate-400">
                      Source: {place.sourceName}
                      {place.licenceName ? ` (${place.licenceName})` : ""}
                    </p>
                  </div>
                ))}
              </div>
            )}
          </div>
        )}

        {/* Required OpenStreetMap ODbL-1.0 Attribution */}
        <div className="mt-5 flex flex-wrap items-center justify-between gap-2 border-t border-slate-800 pt-3 text-[11px] text-slate-400">
          <span>
            Map &amp; nearby place geographic data:{" "}
            <strong className="text-slate-200">
              © OpenStreetMap contributors
            </strong>{" "}
            (ODbL-1.0)
          </span>
          <a
            href="https://www.openstreetmap.org/copyright"
            target="_blank"
            rel="noreferrer"
            className="text-indigo-400 hover:text-indigo-300"
          >
            openstreetmap.org/copyright
          </a>
        </div>
      </section>
    </main>
  );
}
