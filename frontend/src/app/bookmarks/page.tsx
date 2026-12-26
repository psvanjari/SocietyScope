"use client";

import Link from "next/link";
import { useCallback, useEffect, useState } from "react";
import RequireAuthGate from "@/components/auth/RequireAuthGate";
import {
  ApiClientError,
  fetchSavedProperties,
  fetchSavedSocieties,
  removePropertyBookmark,
  removeSocietyBookmark,
} from "@/lib/api";
import { formatEnumLabel, formatInr, formatShortDate } from "@/lib/formatters";
import type { SavedProperty, SavedSociety } from "@/types/bookmark";

function BookmarksWorkspace() {
  const [savedProperties, setSavedProperties] = useState<SavedProperty[]>([]);
  const [savedSocieties, setSavedSocieties] = useState<SavedSociety[]>([]);
  const [loading, setLoading] = useState<boolean>(true);
  const [error, setError] = useState<string | null>(null);

  const loadBookmarks = useCallback(async (signal?: AbortSignal) => {
    setLoading(true);
    setError(null);
    try {
      const [propsPage, socPage] = await Promise.all([
        fetchSavedProperties(0, 50, signal),
        fetchSavedSocieties(0, 50, signal),
      ]);
      if (!signal?.aborted) {
        setSavedProperties(propsPage.items);
        setSavedSocieties(socPage.items);
        setLoading(false);
      }
    } catch (err: unknown) {
      if (signal?.aborted) return;
      setError(
        err instanceof ApiClientError
          ? err.message
          : "Unable to load your saved bookmarks."
      );
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    const controller = new AbortController();
    void Promise.resolve().then(() => {
      if (!controller.signal.aborted) {
        return loadBookmarks(controller.signal);
      }
    });
    return () => {
      controller.abort();
    };
  }, [loadBookmarks]);

  const handleRemoveProperty = async (propertyId: number) => {
    try {
      await removePropertyBookmark(propertyId);
      setSavedProperties((prev) =>
        prev.filter((item) => item.propertyId !== propertyId)
      );
    } catch (err: unknown) {
      setError(
        err instanceof ApiClientError
          ? err.message
          : "Failed to remove property bookmark."
      );
    }
  };

  const handleRemoveSociety = async (societyId: number) => {
    try {
      await removeSocietyBookmark(societyId);
      setSavedSocieties((prev) =>
        prev.filter((item) => item.societyId !== societyId)
      );
    } catch (err: unknown) {
      setError(
        err instanceof ApiClientError
          ? err.message
          : "Failed to remove society bookmark."
      );
    }
  };

  return (
    <main className="mx-auto max-w-6xl space-y-8 px-6 py-10">
      <header>
        <p className="text-xs font-semibold uppercase tracking-[0.2em] text-indigo-400">
          Personal Shortlist
        </p>
        <h1 className="mt-1 text-3xl font-bold tracking-tight text-white">
          Saved Properties &amp; Societies
        </h1>
      </header>

      {error && (
        <div className="rounded-xl border border-rose-500/40 bg-rose-500/10 p-4 text-sm text-rose-300">
          {error}
        </div>
      )}

      {loading ? (
        <p className="text-sm text-slate-400">Loading your bookmarks...</p>
      ) : (
        <div className="grid gap-8 lg:grid-cols-2">
          {/* Saved Properties */}
          <section className="space-y-4">
            <h2 className="text-lg font-semibold text-white">
              Saved Properties ({savedProperties.length})
            </h2>
            {savedProperties.length === 0 ? (
              <p className="rounded-xl border border-slate-800 bg-slate-900/70 p-6 text-xs text-slate-400">
                No saved properties yet. Browse{" "}
                <Link href="/" className="text-indigo-400 hover:underline">
                  Discover
                </Link>{" "}
                to shortlist listings.
              </p>
            ) : (
              savedProperties.map((item) => (
                <div
                  key={item.id}
                  className="rounded-xl border border-slate-800 bg-slate-900/90 p-5 shadow-md"
                >
                  <div className="flex items-start justify-between gap-3">
                    <div>
                      <p className="text-xs text-slate-400">
                        {item.localityName}
                        {item.societyName ? ` · ${item.societyName}` : ""} ·{" "}
                        {formatEnumLabel(item.listingStatus)}
                      </p>
                      <h3 className="mt-1 text-base font-semibold text-white">
                        <Link
                          href={`/properties/${item.propertyId}`}
                          className="hover:text-indigo-300"
                        >
                          {item.propertyTitle}
                        </Link>
                      </h3>
                      <p className="mt-1 text-sm font-bold text-emerald-400">
                        {formatInr(item.monthlyRentInr)} / month
                      </p>
                      {item.note && (
                        <p className="mt-2 rounded-lg bg-slate-950/70 px-3 py-1.5 text-xs text-slate-300">
                          Note: {item.note}
                        </p>
                      )}
                      <p className="mt-2 text-[11px] text-slate-500">
                        Saved {formatShortDate(item.createdAt)}
                      </p>
                    </div>
                    <button
                      type="button"
                      onClick={() => handleRemoveProperty(item.propertyId)}
                      className="rounded-lg border border-slate-700 bg-slate-800 px-3 py-1 text-xs text-slate-300 hover:border-rose-500/40 hover:text-rose-300"
                    >
                      Remove
                    </button>
                  </div>
                </div>
              ))
            )}
          </section>

          {/* Saved Societies */}
          <section className="space-y-4">
            <h2 className="text-lg font-semibold text-white">
              Saved Societies ({savedSocieties.length})
            </h2>
            {savedSocieties.length === 0 ? (
              <p className="rounded-xl border border-slate-800 bg-slate-900/70 p-6 text-xs text-slate-400">
                No saved societies yet.
              </p>
            ) : (
              savedSocieties.map((item) => (
                <div
                  key={item.id}
                  className="rounded-xl border border-slate-800 bg-slate-900/90 p-5 shadow-md"
                >
                  <div className="flex items-start justify-between gap-3">
                    <div>
                      <p className="text-xs text-slate-400">
                        {item.localityName} ·{" "}
                        {formatEnumLabel(item.verificationStatus)}
                      </p>
                      <h3 className="mt-1 text-base font-semibold text-white">
                        {item.societyName}
                      </h3>
                      {item.note && (
                        <p className="mt-2 rounded-lg bg-slate-950/70 px-3 py-1.5 text-xs text-slate-300">
                          Note: {item.note}
                        </p>
                      )}
                      <p className="mt-2 text-[11px] text-slate-500">
                        Saved {formatShortDate(item.createdAt)}
                      </p>
                    </div>
                    <button
                      type="button"
                      onClick={() => handleRemoveSociety(item.societyId)}
                      className="rounded-lg border border-slate-700 bg-slate-800 px-3 py-1 text-xs text-slate-300 hover:border-rose-500/40 hover:text-rose-300"
                    >
                      Remove
                    </button>
                  </div>
                </div>
              ))
            )}
          </section>
        </div>
      )}
    </main>
  );
}

export default function BookmarksPage() {
  return (
    <RequireAuthGate
      nextPath="/bookmarks"
      heading="Sign in to view your bookmarks"
      description="Your saved Pune properties and housing societies are tied privately to your account."
    >
      <BookmarksWorkspace />
    </RequireAuthGate>
  );
}
