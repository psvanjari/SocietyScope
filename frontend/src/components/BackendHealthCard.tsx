
"use client";

import { useCallback, useEffect, useRef, useState } from "react";
import { fetchBackendHealth } from "@/lib/api";
import type { HealthResponse } from "@/types/health";

export default function BackendHealthCard() {
  const [health, setHealth] = useState<HealthResponse | null>(null);
  const [loading, setLoading] = useState<boolean>(true);
  const [error, setError] = useState<string | null>(null);

  const controllerRef = useRef<AbortController | null>(null);

  // Responsible only for fetching and applying the response.
  const fetchAndApplyHealth = useCallback(
    async (controller: AbortController) => {
      try {
        const result = await fetchBackendHealth(controller.signal);

        if (controller.signal.aborted) return;

        setHealth(result);
        setError(null);
      } catch (err: unknown) {
        if (controller.signal.aborted) return;

        // Prevent displaying stale UP information.
        setHealth(null);

        setError(
          err instanceof Error
            ? err.message
            : "Failed to reach backend"
        );
      } finally {
        if (!controller.signal.aborted) {
          setLoading(false);
        }

        // Only clear the controller if it is still the active request.
        if (controllerRef.current === controller) {
          controllerRef.current = null;
        }
      }
    },
    []
  );

  // Initial health check.

useEffect(() => {
  const controller = new AbortController();

  controllerRef.current = controller;

  // Defer execution to a Promise callback.
  void Promise.resolve().then(() => {
    if (!controller.signal.aborted) {
      return fetchAndApplyHealth(controller);
    }
  });

  return () => {
    controller.abort();
  };
}, [fetchAndApplyHealth]);


  // User-triggered refresh.
  const handleRefresh = useCallback(() => {
    setLoading(true);
    setError(null);

    // Cancel any previous request.
    controllerRef.current?.abort();

    const controller = new AbortController();
    controllerRef.current = controller;

    void fetchAndApplyHealth(controller);
  }, [fetchAndApplyHealth]);

  const status = loading
    ? "CHECKING..."
    : error !== null
      ? "DOWN"
      : health?.status ?? "DOWN";

  const statusClasses =
    status === "UP"
      ? "bg-emerald-500/10 text-emerald-400 border-emerald-500/30"
      : status === "CHECKING..."
        ? "bg-slate-700/50 text-slate-300 border-slate-600"
        : "bg-rose-500/10 text-rose-400 border-rose-500/30";

  return (
    <section className="w-full max-w-2xl rounded-xl border border-slate-800 bg-slate-900 p-6 shadow-xl">

      {/* Header */}
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h2 className="text-xl font-semibold text-white">
            Backend Health
          </h2>

          <p className="mt-1 text-sm text-slate-400">
            Live application and database diagnostics
          </p>
        </div>

        <span
          className={`rounded-full border px-3 py-1 text-xs font-semibold ${statusClasses}`}
        >
          {status}
        </span>
      </div>

      {/* Error */}
      {error !== null && (
        <div
          role="alert"
          className="mt-5 rounded-lg border border-rose-500/30 bg-rose-500/10 p-4 text-sm text-rose-300"
        >
          <p className="font-semibold">
            Unable to reach backend
          </p>

          <p className="mt-1 break-words">
            {error}
          </p>
        </div>
      )}

      {/* Health information */}
      <div className="mt-6 grid gap-4 sm:grid-cols-2">

        <div className="rounded-lg bg-slate-800/60 p-4">
          <p className="text-xs uppercase tracking-wide text-slate-400">
            Service
          </p>

          <p className="mt-2 break-words font-medium text-white">
            {health?.service ?? "—"}
          </p>
        </div>

        <div className="rounded-lg bg-slate-800/60 p-4">
          <p className="text-xs uppercase tracking-wide text-slate-400">
            Database
          </p>

          <p className="mt-2 font-medium text-white">
            {loading ? "Checking..." : health?.database ?? "—"}
          </p>
        </div>

        <div className="rounded-lg bg-slate-800/60 p-4 sm:col-span-2">
          <p className="text-xs uppercase tracking-wide text-slate-400">
            PostGIS Version
          </p>

          <p className="mt-2 break-words font-medium text-white">
            {health?.postgisVersion ?? "—"}
          </p>
        </div>

        <div className="rounded-lg bg-slate-800/60 p-4 sm:col-span-2">
          <p className="text-xs uppercase tracking-wide text-slate-400">
            Last Checked
          </p>

          <p className="mt-2 break-words text-sm text-slate-300">
            {health?.timestamp
              ? new Date(health.timestamp).toLocaleString()
              : "—"}
          </p>
        </div>
      </div>

      {/* Refresh */}
      <div className="mt-6 flex items-center justify-between gap-4">
        <p className="text-xs text-slate-500">
          SocietyScope · System diagnostics
        </p>

        <button
          type="button"
          onClick={handleRefresh}
          disabled={loading}
          className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-medium text-white transition hover:bg-indigo-500 disabled:cursor-not-allowed disabled:opacity-50"
        >
          {loading ? "Checking..." : "Refresh Status"}
        </button>
      </div>
    </section>
  );
}
