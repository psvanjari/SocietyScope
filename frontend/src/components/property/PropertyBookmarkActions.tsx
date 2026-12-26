"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { useAuth } from "@/components/auth/AuthContext";
import {
  ApiClientError,
  fetchSavedProperties,
  fetchSavedSocieties,
  removePropertyBookmark,
  removeSocietyBookmark,
  savePropertyBookmark,
  saveSocietyBookmark,
} from "@/lib/api";

interface PropertyBookmarkActionsProps {
  propertyId: number;
  societyId: number | null;
  societyName: string | null;
}

export default function PropertyBookmarkActions({
  propertyId,
  societyId,
  societyName,
}: PropertyBookmarkActionsProps) {
  const { isAuthenticated } = useAuth();

  const [propertySaved, setPropertySaved] = useState<boolean>(false);
  const [societySaved, setSocietySaved] = useState<boolean>(false);
  const [note, setNote] = useState<string>("");
  const [busy, setBusy] = useState<boolean>(false);
  const [feedback, setFeedback] = useState<string | null>(null);

  useEffect(() => {
    if (!isAuthenticated) {
      return;
    }

    const controller = new AbortController();

    void Promise.resolve().then(async () => {
      try {
        const [propsPage, socPage] = await Promise.all([
          fetchSavedProperties(0, 50, controller.signal),
          societyId != null
            ? fetchSavedSocieties(0, 50, controller.signal)
            : Promise.resolve(null),
        ]);

        if (controller.signal.aborted) return;

        setPropertySaved(
          propsPage.items.some((item) => item.propertyId === propertyId)
        );
        if (socPage && societyId != null) {
          setSocietySaved(
            socPage.items.some((item) => item.societyId === societyId)
          );
        }
      } catch {
        // Ignore silent status hydration failures
      }
    });

    return () => {
      controller.abort();
    };
  }, [isAuthenticated, propertyId, societyId]);

  const handleToggleProperty = async () => {
    setBusy(true);
    setFeedback(null);

    try {
      if (propertySaved) {
        await removePropertyBookmark(propertyId);
        setPropertySaved(false);
        setFeedback("Removed property from bookmarks.");
      } else {
        await savePropertyBookmark(propertyId, note.trim() || undefined);
        setPropertySaved(true);
        setFeedback("Property saved to bookmarks.");
      }
    } catch (err: unknown) {
      if (err instanceof ApiClientError && err.status === 409) {
        setPropertySaved(true);
        setFeedback("Property is already in your bookmarks.");
      } else if (err instanceof ApiClientError) {
        setFeedback(err.message);
      } else {
        setFeedback("Unable to update property bookmark.");
      }
    } finally {
      setBusy(false);
    }
  };

  const handleToggleSociety = async () => {
    if (societyId == null) return;
    setBusy(true);
    setFeedback(null);

    try {
      if (societySaved) {
        await removeSocietyBookmark(societyId);
        setSocietySaved(false);
        setFeedback("Removed society from bookmarks.");
      } else {
        await saveSocietyBookmark(societyId, note.trim() || undefined);
        setSocietySaved(true);
        setFeedback("Society saved to bookmarks.");
      }
    } catch (err: unknown) {
      if (err instanceof ApiClientError && err.status === 409) {
        setSocietySaved(true);
        setFeedback("Society is already in your bookmarks.");
      } else if (err instanceof ApiClientError) {
        setFeedback(err.message);
      } else {
        setFeedback("Unable to update society bookmark.");
      }
    } finally {
      setBusy(false);
    }
  };

  if (!isAuthenticated) {
    return (
      <div className="mt-4 flex flex-wrap items-center justify-between gap-2 rounded-xl border border-slate-800 bg-slate-950/60 px-4 py-3 text-xs text-slate-400">
        <span>Want to shortlist this property or society?</span>
        <Link
          href={`/login?next=/properties/${propertyId}`}
          className="font-medium text-indigo-400 hover:text-indigo-300"
        >
          Sign in to bookmark →
        </Link>
      </div>
    );
  }

  return (
    <div className="mt-5 rounded-xl border border-slate-800 bg-slate-950/60 p-4">
      <div className="flex flex-wrap items-center gap-2">
        <input
          type="text"
          maxLength={500}
          value={note}
          onChange={(e) => setNote(e.target.value)}
          placeholder="Optional shortlist note (max 500 chars)..."
          className="min-w-[200px] flex-1 rounded-lg border border-slate-700 bg-slate-900 px-3 py-1.5 text-xs text-white placeholder-slate-500 outline-none focus:border-indigo-500"
        />
        <button
          type="button"
          disabled={busy}
          onClick={handleToggleProperty}
          className={`rounded-lg border px-3.5 py-1.5 text-xs font-semibold transition disabled:opacity-60 ${
            propertySaved
              ? "border-emerald-500/40 bg-emerald-500/15 text-emerald-300 hover:bg-emerald-500/25"
              : "border-indigo-500/40 bg-indigo-600 text-white hover:bg-indigo-500"
          }`}
        >
          {propertySaved ? "✓ Property Saved" : "Save Property"}
        </button>

        {societyId != null && (
          <button
            type="button"
            disabled={busy}
            onClick={handleToggleSociety}
            className={`rounded-lg border px-3.5 py-1.5 text-xs font-medium transition disabled:opacity-60 ${
              societySaved
                ? "border-emerald-500/40 bg-emerald-500/15 text-emerald-300 hover:bg-emerald-500/25"
                : "border-slate-700 bg-slate-800 text-slate-200 hover:bg-slate-700"
            }`}
          >
            {societySaved
              ? `✓ Saved ${societyName ?? "Society"}`
              : `Save ${societyName ?? "Society"}`}
          </button>
        )}
      </div>

      {feedback && (
        <p className="mt-2 text-[11px] text-slate-300">{feedback}</p>
      )}
    </div>
  );
}
