"use client";

import Link from "next/link";
import { useCallback, useEffect, useState, type FormEvent } from "react";
import RequireAuthGate from "@/components/auth/RequireAuthGate";
import {
  ApiClientError,
  fetchMyProperties,
  updatePropertyLocation,
  upsertPropertyContact,
} from "@/lib/api";
import {
  formatCarpetArea,
  formatEnumLabel,
  formatInr,
  formatRoomConfiguration,
  formatShortDate,
} from "@/lib/formatters";
import type { PageResponse } from "@/types/api";
import type {
  PreferredContactMethod,
  PropertySummary,
} from "@/types/property";

function MyListingsDashboard() {
  const [page, setPage] = useState<number>(0);
  const [data, setData] = useState<PageResponse<PropertySummary> | null>(null);
  const [loading, setLoading] = useState<boolean>(true);
  const [error, setError] = useState<string | null>(null);

  const [editingLocationId, setEditingLocationId] = useState<number | null>(
    null
  );
  const [lat, setLat] = useState<string>("");
  const [lng, setLng] = useState<string>("");

  const [editingContactId, setEditingContactId] = useState<number | null>(null);
  const [contactName, setContactName] = useState<string>("");
  const [phoneNumber, setPhoneNumber] = useState<string>("");
  const [email, setEmail] = useState<string>("");
  const [preferredMethod, setPreferredMethod] =
    useState<PreferredContactMethod>("EITHER");

  const [actionStatus, setActionStatus] = useState<string | null>(null);

  const loadListings = useCallback(
    async (targetPage: number, signal?: AbortSignal) => {
      setLoading(true);
      setError(null);
      try {
        const result = await fetchMyProperties(targetPage, 10, signal);
        if (!signal?.aborted) {
          setData(result);
          setLoading(false);
        }
      } catch (err: unknown) {
        if (signal?.aborted) return;
        setError(
          err instanceof ApiClientError
            ? err.message
            : "Unable to load your listings."
        );
        setLoading(false);
      }
    },
    []
  );

  useEffect(() => {
    const controller = new AbortController();
    void Promise.resolve().then(() => {
      if (!controller.signal.aborted) {
        return loadListings(page, controller.signal);
      }
    });
    return () => {
      controller.abort();
    };
  }, [page, loadListings]);

  const handleSaveLocation = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (editingLocationId == null) return;
    setActionStatus(null);
    try {
      await updatePropertyLocation(editingLocationId, {
        latitude: Number(lat),
        longitude: Number(lng),
      });
      setActionStatus(
        `Coordinates saved for listing #${editingLocationId}.`
      );
      setEditingLocationId(null);
    } catch (err: unknown) {
      setActionStatus(
        err instanceof ApiClientError
          ? err.message
          : "Failed to update coordinates."
      );
    }
  };

  const handleSaveContact = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (editingContactId == null) return;
    setActionStatus(null);
    try {
      await upsertPropertyContact(editingContactId, {
        contactName: contactName.trim(),
        phoneNumber: phoneNumber.trim() || undefined,
        email: email.trim() || undefined,
        preferredContactMethod: preferredMethod,
      });
      setActionStatus(
        `Protected contact updated for listing #${editingContactId}.`
      );
      setEditingContactId(null);
    } catch (err: unknown) {
      setActionStatus(
        err instanceof ApiClientError
          ? err.message
          : "Failed to update contact details."
      );
    }
  };

  return (
    <main className="mx-auto max-w-6xl space-y-6 px-6 py-10">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <p className="text-xs font-semibold uppercase tracking-[0.2em] text-indigo-400">
            Owner Workspace
          </p>
          <h1 className="mt-1 text-3xl font-bold tracking-tight text-white">
            My Submitted Listings
          </h1>
        </div>
        <Link
          href="/submit"
          className="rounded-xl bg-indigo-600 px-4 py-2 text-xs font-semibold text-white transition hover:bg-indigo-500"
        >
          + Submit Property
        </Link>
      </div>

      {actionStatus && (
        <div className="rounded-xl border border-indigo-500/30 bg-indigo-500/10 p-3 text-xs text-indigo-200">
          {actionStatus}
        </div>
      )}

      {error && (
        <div className="rounded-xl border border-rose-500/40 bg-rose-500/10 p-4 text-sm text-rose-300">
          {error}
        </div>
      )}

      {loading ? (
        <p className="text-sm text-slate-400">Loading your listings...</p>
      ) : !data || data.items.length === 0 ? (
        <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-10 text-center">
          <p className="text-base font-medium text-slate-200">
            You haven&apos;t submitted any listings yet
          </p>
          <Link
            href="/submit"
            className="mt-4 inline-block rounded-xl bg-indigo-600 px-5 py-2 text-xs font-semibold text-white hover:bg-indigo-500"
          >
            Submit your first listing
          </Link>
        </div>
      ) : (
        <div className="space-y-4">
          {data.items.map((item) => {
            const canEditCoords =
              item.listingStatus === "PENDING_REVIEW" ||
              item.listingStatus === "REJECTED";

            return (
              <div
                key={item.id}
                className="rounded-2xl border border-slate-800 bg-slate-900/90 p-5 shadow-lg"
              >
                <div className="flex flex-wrap items-start justify-between gap-4">
                  <div className="space-y-1">
                    <div className="flex flex-wrap items-center gap-2">
                      <span
                        className={`rounded-full border px-2.5 py-0.5 text-[11px] font-semibold ${
                          item.listingStatus === "APPROVED"
                            ? "border-emerald-500/30 bg-emerald-500/10 text-emerald-300"
                            : item.listingStatus === "REJECTED"
                              ? "border-rose-500/30 bg-rose-500/10 text-rose-300"
                              : "border-amber-500/30 bg-amber-500/10 text-amber-300"
                        }`}
                      >
                        {formatEnumLabel(item.listingStatus)}
                      </span>
                      <span className="text-xs text-slate-400">
                        {item.localityName} · Submitted{" "}
                        {formatShortDate(item.createdAt)}
                      </span>
                    </div>
                    <h2 className="text-lg font-semibold text-white">
                      <Link
                        href={`/properties/${item.id}`}
                        className="hover:text-indigo-300"
                      >
                        {item.propertyTitle}
                      </Link>
                    </h2>
                    <p className="text-xs text-slate-400">
                      {formatInr(item.monthlyRentInr)} / month ·{" "}
                      {formatRoomConfiguration(
                        item.roomConfiguration,
                        item.bhk
                      )}{" "}
                      ·{" "}
                      {formatCarpetArea(
                        item.carpetAreaStatus,
                        item.carpetAreaSqft
                      )}
                    </p>
                  </div>

                  <div className="flex flex-wrap gap-2">
                    <Link
                      href={`/properties/${item.id}`}
                      className="rounded-lg border border-slate-700 bg-slate-800 px-3 py-1.5 text-xs text-slate-200 hover:bg-slate-700"
                    >
                      View
                    </Link>
                    {canEditCoords && (
                      <button
                        type="button"
                        onClick={() => {
                          setEditingLocationId(
                            editingLocationId === item.id ? null : item.id
                          );
                          setEditingContactId(null);
                        }}
                        className="rounded-lg border border-slate-700 bg-slate-800 px-3 py-1.5 text-xs text-slate-200 hover:bg-slate-700"
                      >
                        Set Coordinates
                      </button>
                    )}
                    <button
                      type="button"
                      onClick={() => {
                        setEditingContactId(
                          editingContactId === item.id ? null : item.id
                        );
                        setEditingLocationId(null);
                      }}
                      className="rounded-lg border border-indigo-500/40 bg-indigo-500/15 px-3 py-1.5 text-xs text-indigo-200 hover:bg-indigo-500/25"
                    >
                      Update Contact
                    </button>
                  </div>
                </div>

                {editingLocationId === item.id && (
                  <form
                    onSubmit={handleSaveLocation}
                    className="mt-4 flex flex-wrap items-center gap-2 rounded-xl border border-slate-800 bg-slate-950 p-3"
                  >
                    <input
                      type="number"
                      step="0.00001"
                      required
                      value={lat}
                      onChange={(e) => setLat(e.target.value)}
                      placeholder="Latitude"
                      className="w-40 rounded-lg border border-slate-700 bg-slate-900 px-3 py-1.5 text-xs text-white"
                    />
                    <input
                      type="number"
                      step="0.00001"
                      required
                      value={lng}
                      onChange={(e) => setLng(e.target.value)}
                      placeholder="Longitude"
                      className="w-40 rounded-lg border border-slate-700 bg-slate-900 px-3 py-1.5 text-xs text-white"
                    />
                    <button
                      type="submit"
                      className="rounded-lg bg-indigo-600 px-3.5 py-1.5 text-xs font-semibold text-white hover:bg-indigo-500"
                    >
                      Save Location
                    </button>
                  </form>
                )}

                {editingContactId === item.id && (
                  <form
                    onSubmit={handleSaveContact}
                    className="mt-4 grid gap-2 rounded-xl border border-slate-800 bg-slate-950 p-3 sm:grid-cols-5"
                  >
                    <input
                      type="text"
                      required
                      value={contactName}
                      onChange={(e) => setContactName(e.target.value)}
                      placeholder="Contact name *"
                      className="rounded-lg border border-slate-700 bg-slate-900 px-3 py-1.5 text-xs text-white"
                    />
                    <input
                      type="text"
                      value={phoneNumber}
                      onChange={(e) => setPhoneNumber(e.target.value)}
                      placeholder="Phone"
                      className="rounded-lg border border-slate-700 bg-slate-900 px-3 py-1.5 text-xs text-white"
                    />
                    <input
                      type="email"
                      value={email}
                      onChange={(e) => setEmail(e.target.value)}
                      placeholder="Email"
                      className="rounded-lg border border-slate-700 bg-slate-900 px-3 py-1.5 text-xs text-white"
                    />
                    <select
                      value={preferredMethod}
                      onChange={(e) =>
                        setPreferredMethod(
                          e.target.value as PreferredContactMethod
                        )
                      }
                      className="rounded-lg border border-slate-700 bg-slate-900 px-3 py-1.5 text-xs text-white"
                    >
                      <option value="EITHER">Either</option>
                      <option value="PHONE">Phone</option>
                      <option value="EMAIL">Email</option>
                    </select>
                    <button
                      type="submit"
                      className="rounded-lg bg-indigo-600 px-3.5 py-1.5 text-xs font-semibold text-white hover:bg-indigo-500"
                    >
                      Save Contact
                    </button>
                  </form>
                )}
              </div>
            );
          })}

          {data.totalPages > 1 && (
            <div className="flex items-center justify-between pt-2 text-xs text-slate-400">
              <span>
                Page {data.page + 1} of {data.totalPages}
              </span>
              <div className="flex gap-2">
                <button
                  type="button"
                  disabled={data.first}
                  onClick={() => setPage((p) => Math.max(0, p - 1))}
                  className="rounded-lg border border-slate-700 bg-slate-900 px-3 py-1.5 text-slate-200 disabled:opacity-40"
                >
                  Previous
                </button>
                <button
                  type="button"
                  disabled={data.last}
                  onClick={() => setPage((p) => p + 1)}
                  className="rounded-lg border border-slate-700 bg-slate-900 px-3 py-1.5 text-slate-200 disabled:opacity-40"
                >
                  Next
                </button>
              </div>
            </div>
          )}
        </div>
      )}
    </main>
  );
}

export default function DashboardPage() {
  return (
    <RequireAuthGate
      nextPath="/dashboard"
      heading="Sign in to view your listings"
      description="View moderation status, assign WGS84 coordinates, and manage owner contact details."
    >
      <MyListingsDashboard />
    </RequireAuthGate>
  );
}
