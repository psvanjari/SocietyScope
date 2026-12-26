"use client";

import Link from "next/link";
import { useEffect, useMemo, useState, type FormEvent } from "react";
import RequireAuthGate from "@/components/auth/RequireAuthGate";
import DynamicMap from "@/components/map/DynamicMap";
import type { MapMarker } from "@/components/map/LeafletMapInner";
import {
  ApiClientError,
  createProperty,
  createSociety,
  fetchAmenities,
  fetchLocalities,
  fetchSocieties,
  updatePropertyLocation,
  upsertPropertyContact,
} from "@/lib/api";
import type { CarpetAreaStatus, RoomConfiguration } from "@/lib/formatters";
import type { Locality } from "@/types/geography";
import type {
  Amenity,
  FurnishingStatus,
  PreferredContactMethod,
  PropertyDetail,
  PropertyType,
  TenantPreference,
} from "@/types/property";
import type { Society } from "@/types/society";

function SubmitPropertyForm() {
  const [localities, setLocalities] = useState<Locality[]>([]);
  const [societies, setSocieties] = useState<Society[]>([]);
  const [amenities, setAmenities] = useState<Amenity[]>([]);

  const [localityCode, setLocalityCode] = useState<string>("");
  const [societyId, setSocietyId] = useState<string>("");
  const [propertyTitle, setPropertyTitle] = useState<string>("");
  const [propertyType, setPropertyType] = useState<PropertyType>("APARTMENT");
  const [roomConfiguration, setRoomConfiguration] =
    useState<RoomConfiguration>("BHK");
  const [bhk, setBhk] = useState<string>("2");
  const [carpetAreaStatus, setCarpetAreaStatus] =
    useState<CarpetAreaStatus>("KNOWN");
  const [carpetAreaSqft, setCarpetAreaSqft] = useState<string>("");
  const [monthlyRentInr, setMonthlyRentInr] = useState<string>("");
  const [furnishingStatus, setFurnishingStatus] =
    useState<string>("SEMI_FURNISHED");
  const [tenantPreference, setTenantPreference] = useState<string>("ANY");
  const [description, setDescription] = useState<string>("");
  const [selectedAmenities, setSelectedAmenities] = useState<string[]>([]);

  // Optional inline society creation
  const [showNewSociety, setShowNewSociety] = useState<boolean>(false);
  const [newSocietyName, setNewSocietyName] = useState<string>("");
  const [creatingSociety, setCreatingSociety] = useState<boolean>(false);

  // Optional coordinates
  const [includeCoordinates, setIncludeCoordinates] = useState<boolean>(false);
  const [latitude, setLatitude] = useState<string>("18.5590");
  const [longitude, setLongitude] = useState<string>("73.7868");

  const pinMarkers = useMemo<MapMarker[]>(() => {
    const lat = Number(latitude);
    const lng = Number(longitude);
    if (!Number.isFinite(lat) || !Number.isFinite(lng) || (!latitude && !longitude)) {
      return [];
    }
    return [
      {
        id: "submit-pin",
        latitude: lat,
        longitude: lng,
        title: propertyTitle.trim() || "New Property Pin",
        subtitle: `WGS84: ${lat.toFixed(5)}, ${lng.toFixed(5)}`,
        badgeText: "Selected Location",
        variant: "target",
      },
    ];
  }, [latitude, longitude, propertyTitle]);

  // Optional contact PII
  const [includeContact, setIncludeContact] = useState<boolean>(true);
  const [contactName, setContactName] = useState<string>("");
  const [phoneNumber, setPhoneNumber] = useState<string>("");
  const [contactEmail, setContactEmail] = useState<string>("");
  const [preferredContactMethod, setPreferredContactMethod] =
    useState<PreferredContactMethod>("EITHER");

  const [submitting, setSubmitting] = useState<boolean>(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [createdProperty, setCreatedProperty] =
    useState<PropertyDetail | null>(null);
  const [followUpWarning, setFollowUpWarning] = useState<string | null>(null);

  useEffect(() => {
    const controller = new AbortController();

    void Promise.resolve().then(async () => {
      try {
        const [locPage, amenityList] = await Promise.all([
          fetchLocalities(controller.signal),
          fetchAmenities(controller.signal),
        ]);
        if (controller.signal.aborted) return;
        setLocalities(locPage.items);
        setAmenities(amenityList);
        if (locPage.items.length > 0) {
          setLocalityCode((prev) => prev || locPage.items[0].localityCode);
        }
      } catch {
        // Keep defaults gracefully
      }
    });

    return () => {
      controller.abort();
    };
  }, []);

  useEffect(() => {
    if (!localityCode) {
      return;
    }

    const controller = new AbortController();

    void Promise.resolve().then(async () => {
      try {
        const page = await fetchSocieties(
          { localityCode, size: 50 },
          controller.signal
        );
        if (!controller.signal.aborted) {
          setSocieties(page.items);
          setSocietyId("");
        }
      } catch {
        if (!controller.signal.aborted) {
          setSocieties([]);
        }
      }
    });

    return () => {
      controller.abort();
    };
  }, [localityCode]);

  const toggleAmenity = (code: string) => {
    setSelectedAmenities((prev) =>
      prev.includes(code)
        ? prev.filter((item) => item !== code)
        : [...prev, code]
    );
  };

  const handleCreateSociety = async () => {
    if (!localityCode || !newSocietyName.trim()) {
      setErrorMessage("Select a locality and enter a society name.");
      return;
    }
    setCreatingSociety(true);
    setErrorMessage(null);

    try {
      const created = await createSociety({
        localityCode,
        societyName: newSocietyName.trim(),
      });
      setSocieties((prev) => [created, ...prev]);
      setSocietyId(String(created.id));
      setNewSocietyName("");
      setShowNewSociety(false);
    } catch (err: unknown) {
      setErrorMessage(
        err instanceof ApiClientError
          ? err.message
          : "Unable to create society."
      );
    } finally {
      setCreatingSociety(false);
    }
  };

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setSubmitting(true);
    setErrorMessage(null);
    setFieldErrors({});
    setFollowUpWarning(null);

    try {
      const created = await createProperty({
        localityCode,
        societyId: societyId ? Number(societyId) : null,
        propertyTitle: propertyTitle.trim(),
        propertyType,
        roomConfiguration,
        bhk: roomConfiguration === "BHK" ? Number(bhk) : null,
        carpetAreaStatus,
        carpetAreaSqft:
          carpetAreaStatus === "KNOWN" && carpetAreaSqft.trim()
            ? Number(carpetAreaSqft)
            : null,
        monthlyRentInr: Number(monthlyRentInr),
        furnishingStatus: (furnishingStatus || undefined) as
          | FurnishingStatus
          | undefined,
        tenantPreference: (tenantPreference || undefined) as
          | TenantPreference
          | undefined,
        description: description.trim() || undefined,
        amenityCodes: selectedAmenities,
      });

      const warnings: string[] = [];

      if (includeCoordinates && latitude.trim() && longitude.trim()) {
        try {
          await updatePropertyLocation(created.id, {
            latitude: Number(latitude),
            longitude: Number(longitude),
          });
        } catch (err: unknown) {
          warnings.push(
            `Coordinates could not be saved: ${
              err instanceof ApiClientError ? err.message : "check values"
            }`
          );
        }
      }

      if (includeContact && contactName.trim()) {
        try {
          await upsertPropertyContact(created.id, {
            contactName: contactName.trim(),
            phoneNumber: phoneNumber.trim() || undefined,
            email: contactEmail.trim() || undefined,
            preferredContactMethod,
          });
        } catch (err: unknown) {
          warnings.push(
            `Contact details could not be saved: ${
              err instanceof ApiClientError ? err.message : "check values"
            }`
          );
        }
      }

      if (warnings.length > 0) {
        setFollowUpWarning(warnings.join(" "));
      }
      setCreatedProperty(created);
    } catch (err: unknown) {
      if (err instanceof ApiClientError) {
        setErrorMessage(err.message);
        setFieldErrors(err.fieldErrorMap());
      } else {
        setErrorMessage("Failed to submit property listing.");
      }
    } finally {
      setSubmitting(false);
    }
  };

  if (createdProperty) {
    return (
      <main className="mx-auto max-w-3xl px-6 py-12">
        <div className="rounded-2xl border border-emerald-500/30 bg-slate-900 p-8 shadow-xl">
          <p className="text-xs font-semibold uppercase tracking-[0.2em] text-emerald-400">
            Submitted · {createdProperty.listingStatus}
          </p>
          <h1 className="mt-2 text-2xl font-bold text-white">
            {createdProperty.propertyTitle}
          </h1>
          <p className="mt-2 text-sm text-slate-300">
            Your listing has been saved under{" "}
            <strong className="text-white">PENDING_REVIEW</strong> in{" "}
            {createdProperty.localityName}. It remains hidden from public
            discovery until verified by a moderator.
          </p>

          {followUpWarning && (
            <p className="mt-4 rounded-xl border border-amber-500/30 bg-amber-500/10 p-3 text-xs text-amber-200">
              {followUpWarning} You can complete this from My Listings.
            </p>
          )}

          <div className="mt-6 flex flex-wrap gap-3">
            <Link
              href={`/properties/${createdProperty.id}`}
              className="rounded-xl bg-indigo-600 px-4 py-2 text-xs font-semibold text-white transition hover:bg-indigo-500"
            >
              Preview Listing
            </Link>
            <Link
              href="/dashboard"
              className="rounded-xl border border-slate-700 bg-slate-800 px-4 py-2 text-xs font-medium text-slate-200 transition hover:bg-slate-700"
            >
              Go to My Listings
            </Link>
          </div>
        </div>
      </main>
    );
  }

  return (
    <main className="mx-auto max-w-4xl space-y-6 px-6 py-10">
      <header>
        <p className="text-xs font-semibold uppercase tracking-[0.2em] text-indigo-400">
          New Rental Submission
        </p>
        <h1 className="mt-1 text-3xl font-bold tracking-tight text-white">
          Submit a Property Listing
        </h1>
        <p className="mt-1.5 text-sm text-slate-400">
          All submitted properties start as <code>PENDING_REVIEW</code> and
          undergo four-eyes moderation before appearing in public search.
        </p>
      </header>

      {errorMessage && (
        <div
          role="alert"
          className="rounded-xl border border-rose-500/40 bg-rose-500/10 p-4 text-sm text-rose-300"
        >
          {errorMessage}
        </div>
      )}

      <form
        onSubmit={handleSubmit}
        className="space-y-6 rounded-2xl border border-slate-800 bg-slate-900/90 p-6 shadow-xl sm:p-8"
      >
        {/* Geography & Society */}
        <div className="grid gap-4 sm:grid-cols-2">
          <div>
            <label
              htmlFor="submit-locality"
              className="mb-1.5 block text-xs font-medium text-slate-300"
            >
              Locality *
            </label>
            <select
              id="submit-locality"
              required
              value={localityCode}
              onChange={(e) => setLocalityCode(e.target.value)}
              className="w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-2.5 text-sm text-white"
            >
              {localities.map((loc) => (
                <option key={loc.localityCode} value={loc.localityCode}>
                  {loc.localityName} ({loc.localityCode})
                </option>
              ))}
            </select>
            {fieldErrors.localityCode && (
              <p className="mt-1 text-xs text-rose-400">
                {fieldErrors.localityCode}
              </p>
            )}
          </div>

          <div>
            <div className="mb-1.5 flex items-center justify-between">
              <label
                htmlFor="submit-society"
                className="block text-xs font-medium text-slate-300"
              >
                Housing Society (optional)
              </label>
              <button
                type="button"
                onClick={() => setShowNewSociety((prev) => !prev)}
                className="text-[11px] font-medium text-indigo-400 hover:text-indigo-300"
              >
                {showNewSociety ? "Cancel" : "+ Add new society"}
              </button>
            </div>
            <select
              id="submit-society"
              value={societyId}
              onChange={(e) => setSocietyId(e.target.value)}
              className="w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-2.5 text-sm text-white"
            >
              <option value="">Independent / Not listed</option>
              {societies.map((soc) => (
                <option key={soc.id} value={String(soc.id)}>
                  {soc.societyName} ({soc.verificationStatus})
                </option>
              ))}
            </select>
          </div>
        </div>

        {showNewSociety && (
          <div className="flex flex-wrap items-center gap-2 rounded-xl border border-slate-700 bg-slate-950 p-3">
            <input
              type="text"
              maxLength={200}
              value={newSocietyName}
              onChange={(e) => setNewSocietyName(e.target.value)}
              placeholder={`New society name in ${localityCode}...`}
              className="min-w-[220px] flex-1 rounded-lg border border-slate-700 bg-slate-900 px-3 py-2 text-xs text-white"
            />
            <button
              type="button"
              disabled={creatingSociety}
              onClick={handleCreateSociety}
              className="rounded-lg bg-indigo-600 px-4 py-2 text-xs font-semibold text-white hover:bg-indigo-500 disabled:opacity-60"
            >
              {creatingSociety ? "Creating..." : "Create Society"}
            </button>
          </div>
        )}

        {/* Core Listing Info */}
        <div className="grid gap-4 sm:grid-cols-3">
          <div className="sm:col-span-2">
            <label
              htmlFor="submit-title"
              className="mb-1.5 block text-xs font-medium text-slate-300"
            >
              Property Title *
            </label>
            <input
              id="submit-title"
              type="text"
              required
              maxLength={200}
              value={propertyTitle}
              onChange={(e) => setPropertyTitle(e.target.value)}
              placeholder="2 BHK Apartment near Balewadi High Street"
              className="w-full rounded-xl border border-slate-700 bg-slate-950 px-3.5 py-2.5 text-sm text-white"
            />
            {fieldErrors.propertyTitle && (
              <p className="mt-1 text-xs text-rose-400">
                {fieldErrors.propertyTitle}
              </p>
            )}
          </div>

          <div>
            <label
              htmlFor="submit-rent"
              className="mb-1.5 block text-xs font-medium text-slate-300"
            >
              Monthly Rent (₹) *
            </label>
            <input
              id="submit-rent"
              type="number"
              required
              min={1}
              step="100"
              value={monthlyRentInr}
              onChange={(e) => setMonthlyRentInr(e.target.value)}
              placeholder="32000"
              className="w-full rounded-xl border border-slate-700 bg-slate-950 px-3.5 py-2.5 text-sm text-white"
            />
            {fieldErrors.monthlyRentInr && (
              <p className="mt-1 text-xs text-rose-400">
                {fieldErrors.monthlyRentInr}
              </p>
            )}
          </div>
        </div>

        {/* Type, Room Configuration & Carpet Area */}
        <div className="grid gap-4 sm:grid-cols-3">
          <div>
            <label
              htmlFor="submit-type"
              className="mb-1.5 block text-xs font-medium text-slate-300"
            >
              Property Type *
            </label>
            <select
              id="submit-type"
              value={propertyType}
              onChange={(e) => setPropertyType(e.target.value as PropertyType)}
              className="w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-2.5 text-sm text-white"
            >
              <option value="APARTMENT">Apartment</option>
              <option value="INDEPENDENT_HOUSE">Independent House</option>
              <option value="VILLA">Villa</option>
              <option value="PENTHOUSE">Penthouse</option>
              <option value="OTHER">Other</option>
            </select>
          </div>

          <div>
            <label
              htmlFor="submit-room-config"
              className="mb-1.5 block text-xs font-medium text-slate-300"
            >
              Room Configuration *
            </label>
            <select
              id="submit-room-config"
              value={roomConfiguration}
              onChange={(e) =>
                setRoomConfiguration(e.target.value as RoomConfiguration)
              }
              className="w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-2.5 text-sm text-white"
            >
              <option value="BHK">BHK</option>
              <option value="RK">1 RK</option>
              <option value="STUDIO">Studio</option>
              <option value="SHARED_ROOM">Shared Room</option>
              <option value="PG">PG</option>
              <option value="OTHER">Other</option>
            </select>
          </div>

          <div>
            <label
              htmlFor="submit-bhk"
              className="mb-1.5 block text-xs font-medium text-slate-300"
            >
              BHK Count {roomConfiguration === "BHK" ? "*" : "(N/A)"}
            </label>
            <input
              id="submit-bhk"
              type="number"
              min={1}
              max={20}
              required={roomConfiguration === "BHK"}
              disabled={roomConfiguration !== "BHK"}
              value={roomConfiguration === "BHK" ? bhk : ""}
              onChange={(e) => setBhk(e.target.value)}
              className="w-full rounded-xl border border-slate-700 bg-slate-950 px-3.5 py-2.5 text-sm text-white disabled:opacity-40"
            />
          </div>
        </div>

        {/* Carpet Area Invariant + Furnishing & Tenant */}
        <div className="grid gap-4 sm:grid-cols-4">
          <div>
            <label
              htmlFor="submit-area-status"
              className="mb-1.5 block text-xs font-medium text-slate-300"
            >
              Carpet Area Status *
            </label>
            <select
              id="submit-area-status"
              value={carpetAreaStatus}
              onChange={(e) => {
                const next = e.target.value as CarpetAreaStatus;
                setCarpetAreaStatus(next);
                if (next === "UNKNOWN") {
                  setCarpetAreaSqft("");
                }
              }}
              className="w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-2.5 text-sm text-white"
            >
              <option value="KNOWN">KNOWN (Verified sq. ft.)</option>
              <option value="UNKNOWN">UNKNOWN (Not verified)</option>
            </select>
          </div>

          <div>
            <label
              htmlFor="submit-area-sqft"
              className="mb-1.5 block text-xs font-medium text-slate-300"
            >
              Carpet Area (sq. ft.)
            </label>
            <input
              id="submit-area-sqft"
              type="number"
              min={1}
              step="0.01"
              required={carpetAreaStatus === "KNOWN"}
              disabled={carpetAreaStatus === "UNKNOWN"}
              value={carpetAreaSqft}
              onChange={(e) => setCarpetAreaSqft(e.target.value)}
              placeholder={carpetAreaStatus === "KNOWN" ? "920" : "N/A"}
              className="w-full rounded-xl border border-slate-700 bg-slate-950 px-3.5 py-2.5 text-sm text-white disabled:opacity-40"
            />
          </div>

          <div>
            <label
              htmlFor="submit-furnishing"
              className="mb-1.5 block text-xs font-medium text-slate-300"
            >
              Furnishing
            </label>
            <select
              id="submit-furnishing"
              value={furnishingStatus}
              onChange={(e) => setFurnishingStatus(e.target.value)}
              className="w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-2.5 text-sm text-white"
            >
              <option value="SEMI_FURNISHED">Semi-Furnished</option>
              <option value="FURNISHED">Furnished</option>
              <option value="UNFURNISHED">Unfurnished</option>
              <option value="UNKNOWN">Unknown</option>
            </select>
          </div>

          <div>
            <label
              htmlFor="submit-tenant"
              className="mb-1.5 block text-xs font-medium text-slate-300"
            >
              Tenant Preference
            </label>
            <select
              id="submit-tenant"
              value={tenantPreference}
              onChange={(e) => setTenantPreference(e.target.value)}
              className="w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-2.5 text-sm text-white"
            >
              <option value="ANY">Any</option>
              <option value="FAMILY">Family</option>
              <option value="BACHELOR">Bachelor</option>
              <option value="OTHER">Other</option>
            </select>
          </div>
        </div>

        <div>
          <label
            htmlFor="submit-description"
            className="mb-1.5 block text-xs font-medium text-slate-300"
          >
            Description
          </label>
          <textarea
            id="submit-description"
            rows={3}
            maxLength={2000}
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            placeholder="Describe floor, parking, natural light, or society rules..."
            className="w-full rounded-xl border border-slate-700 bg-slate-950 px-3.5 py-2.5 text-sm text-white"
          />
        </div>

        {/* Amenities */}
        {amenities.length > 0 && (
          <div>
            <p className="mb-2 text-xs font-medium text-slate-300">
              Amenities ({selectedAmenities.length} selected)
            </p>
            <div className="flex flex-wrap gap-2">
              {amenities.map((amenity) => {
                const selected = selectedAmenities.includes(
                  amenity.amenityCode
                );
                return (
                  <button
                    key={amenity.amenityCode}
                    type="button"
                    onClick={() => toggleAmenity(amenity.amenityCode)}
                    className={`rounded-lg border px-3 py-1.5 text-xs transition ${
                      selected
                        ? "border-indigo-500 bg-indigo-600/20 text-indigo-200"
                        : "border-slate-700 bg-slate-950 text-slate-400 hover:text-slate-200"
                    }`}
                  >
                    {selected ? "✓ " : ""}
                    {amenity.amenityName}
                  </button>
                );
              })}
            </div>
          </div>
        )}

        {/* Optional WGS84 Coordinates */}
        <div className="rounded-xl border border-slate-800 bg-slate-950/60 p-4">
          <label className="inline-flex cursor-pointer items-center gap-2 text-xs font-medium text-slate-200">
            <input
              type="checkbox"
              checked={includeCoordinates}
              onChange={(e) => setIncludeCoordinates(e.target.checked)}
              className="h-4 w-4 rounded border-slate-600 bg-slate-900"
            />
            Attach WGS84 coordinates now (required before moderator approval)
          </label>
          {includeCoordinates && (
            <div className="mt-3 space-y-3">
              <div className="flex flex-wrap items-center justify-between gap-2 text-[11px] text-slate-400">
                <span>Click on the map to place the property pin, or jump to a locality center:</span>
                <div className="flex flex-wrap gap-1.5">
                  {[
                    { name: "Baner", lat: "18.5590", lng: "73.7868" },
                    { name: "Wakad", lat: "18.5987", lng: "73.7615" },
                    { name: "Hinjawadi", lat: "18.5913", lng: "73.7389" },
                    { name: "Kharadi", lat: "18.5515", lng: "73.9348" },
                  ].map((hub) => (
                    <button
                      key={hub.name}
                      type="button"
                      onClick={() => {
                        setLatitude(hub.lat);
                        setLongitude(hub.lng);
                      }}
                      className="rounded-md border border-slate-700 bg-slate-900 px-2 py-0.5 text-[11px] text-slate-300 hover:border-indigo-500/40 hover:text-white"
                    >
                      {hub.name}
                    </button>
                  ))}
                </div>
              </div>

              <DynamicMap
                center={[
                  Number(latitude) || 18.559,
                  Number(longitude) || 73.7868,
                ]}
                zoom={14}
                heightClass="h-64"
                markers={pinMarkers}
                interactivePick={true}
                onPickCoordinates={(pickedLat, pickedLng) => {
                  setLatitude(String(pickedLat));
                  setLongitude(String(pickedLng));
                }}
                fitBoundsToContent={false}
              />

              <div className="grid gap-3 sm:grid-cols-2">
                <input
                  type="number"
                  step="0.00001"
                  required={includeCoordinates}
                  value={latitude}
                  onChange={(e) => setLatitude(e.target.value)}
                  placeholder="Latitude (e.g. 18.5590)"
                  className="rounded-lg border border-slate-700 bg-slate-900 px-3 py-2 text-xs text-white"
                />
                <input
                  type="number"
                  step="0.00001"
                  required={includeCoordinates}
                  value={longitude}
                  onChange={(e) => setLongitude(e.target.value)}
                  placeholder="Longitude (e.g. 73.7868)"
                  className="rounded-lg border border-slate-700 bg-slate-900 px-3 py-2 text-xs text-white"
                />
              </div>

              <p className="text-[11px] text-slate-500">
                Base map tiles: <strong className="text-slate-300">© OpenStreetMap contributors</strong>
              </p>
            </div>
          )}
        </div>

        {/* Optional Private Owner Contact */}
        <div className="rounded-xl border border-slate-800 bg-slate-950/60 p-4">
          <label className="inline-flex cursor-pointer items-center gap-2 text-xs font-medium text-slate-200">
            <input
              type="checkbox"
              checked={includeContact}
              onChange={(e) => setIncludeContact(e.target.checked)}
              className="h-4 w-4 rounded border-slate-600 bg-slate-900"
            />
            Save protected owner contact details (visible only to authenticated viewers after approval)
          </label>
          {includeContact && (
            <div className="mt-3 grid gap-3 sm:grid-cols-2">
              <input
                type="text"
                maxLength={150}
                required={includeContact}
                value={contactName}
                onChange={(e) => setContactName(e.target.value)}
                placeholder="Contact name *"
                className="rounded-lg border border-slate-700 bg-slate-900 px-3 py-2 text-xs text-white"
              />
              <select
                value={preferredContactMethod}
                onChange={(e) =>
                  setPreferredContactMethod(
                    e.target.value as PreferredContactMethod
                  )
                }
                className="rounded-lg border border-slate-700 bg-slate-900 px-3 py-2 text-xs text-white"
              >
                <option value="EITHER">Preferred: Phone or Email</option>
                <option value="PHONE">Preferred: Phone</option>
                <option value="EMAIL">Preferred: Email</option>
              </select>
              <input
                type="text"
                maxLength={20}
                required={
                  includeContact &&
                  (preferredContactMethod === "PHONE" ||
                    preferredContactMethod === "EITHER")
                }
                value={phoneNumber}
                onChange={(e) => setPhoneNumber(e.target.value)}
                placeholder="Phone number (e.g. +91-9876543210)"
                className="rounded-lg border border-slate-700 bg-slate-900 px-3 py-2 text-xs text-white"
              />
              <input
                type="email"
                maxLength={254}
                required={
                  includeContact &&
                  (preferredContactMethod === "EMAIL" ||
                    preferredContactMethod === "EITHER")
                }
                value={contactEmail}
                onChange={(e) => setContactEmail(e.target.value)}
                placeholder="Contact email"
                className="rounded-lg border border-slate-700 bg-slate-900 px-3 py-2 text-xs text-white"
              />
            </div>
          )}
        </div>

        <button
          type="submit"
          disabled={submitting}
          className="w-full rounded-xl bg-indigo-600 px-5 py-3 text-sm font-semibold text-white shadow-sm transition hover:bg-indigo-500 disabled:opacity-60"
        >
          {submitting ? "Submitting Property..." : "Submit Property Listing"}
        </button>
      </form>
    </main>
  );
}

export default function SubmitPropertyPage() {
  return (
    <RequireAuthGate
      nextPath="/submit"
      heading="Sign in to submit a property"
      description="Submissions are linked to your verified SocietyScope user account for ownership tracking and moderation review."
    >
      <SubmitPropertyForm />
    </RequireAuthGate>
  );
}
