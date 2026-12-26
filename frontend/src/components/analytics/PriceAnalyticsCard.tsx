"use client";

import { useEffect, useState } from "react";
import {
  ApiClientError,
  fetchLocalityPriceSummary,
  fetchSocietyPriceSummary,
} from "@/lib/api";
import { formatInr, formatShortDate } from "@/lib/formatters";
import type {
  PriceAnalyticsSummary,
  TransactionType,
} from "@/types/analytics";

interface PriceAnalyticsCardProps {
  localityCode: string;
  localityName?: string;
  societyId?: number | null;
  societyName?: string | null;
  defaultBhk?: number | null;
}

export default function PriceAnalyticsCard({
  localityCode,
  localityName,
  societyId,
  societyName,
  defaultBhk = null,
}: PriceAnalyticsCardProps) {
  const [transactionType, setTransactionType] =
    useState<TransactionType>("RENT");
  const [filterByBhk, setFilterByBhk] = useState<boolean>(
    defaultBhk != null && defaultBhk > 0
  );
  const [summary, setSummary] = useState<PriceAnalyticsSummary | null>(null);
  const [loading, setLoading] = useState<boolean>(true);
  const [error, setError] = useState<string | null>(null);

  const activeBhk =
    filterByBhk && defaultBhk != null && defaultBhk > 0 ? defaultBhk : undefined;

  useEffect(() => {
    const controller = new AbortController();

    void Promise.resolve().then(async () => {
      if (controller.signal.aborted) return;
      setLoading(true);
      setError(null);

      try {
        const result =
          societyId != null
            ? await fetchSocietyPriceSummary(
                societyId,
                { transactionType, bhk: activeBhk },
                controller.signal
              )
            : await fetchLocalityPriceSummary(
                localityCode,
                { transactionType, bhk: activeBhk },
                controller.signal
              );

        if (!controller.signal.aborted) {
          setSummary(result);
          setLoading(false);
        }
      } catch (err: unknown) {
        if (controller.signal.aborted) return;
        setSummary(null);
        setError(
          err instanceof ApiClientError
            ? err.message
            : "Unable to load price analytics"
        );
        setLoading(false);
      }
    });

    return () => {
      controller.abort();
    };
  }, [localityCode, societyId, transactionType, activeBhk]);

  const titleLabel =
    societyId != null
      ? `${societyName ?? `Society #${societyId}`} Price Benchmark`
      : `${localityName ?? localityCode} Market Benchmark`;

  return (
    <section className="rounded-xl border border-slate-800 bg-slate-900/90 p-5 shadow-lg">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <p className="text-[11px] font-semibold uppercase tracking-[0.18em] text-indigo-400">
            Verified Market Analytics
          </p>
          <h3 className="mt-1 text-base font-semibold text-white">
            {titleLabel}
          </h3>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          {defaultBhk != null && defaultBhk > 0 && (
            <button
              type="button"
              onClick={() => setFilterByBhk((prev) => !prev)}
              className={`rounded-lg border px-2.5 py-1 text-xs font-medium transition ${
                filterByBhk
                  ? "border-indigo-500/40 bg-indigo-500/15 text-indigo-300"
                  : "border-slate-700 bg-slate-800 text-slate-400 hover:text-slate-200"
              }`}
            >
              {filterByBhk ? `${defaultBhk} BHK Only` : "All BHK"}
            </button>
          )}

          <div className="inline-flex rounded-lg border border-slate-700 bg-slate-950 p-0.5 text-xs">
            {(["RENT", "SALE"] as const).map((type) => (
              <button
                key={type}
                type="button"
                onClick={() => setTransactionType(type)}
                className={`rounded-md px-2.5 py-1 font-medium transition ${
                  transactionType === type
                    ? "bg-indigo-600 text-white"
                    : "text-slate-400 hover:text-slate-200"
                }`}
              >
                {type === "RENT" ? "Rent" : "Sale"}
              </button>
            ))}
          </div>
        </div>
      </div>

      {loading ? (
        <p className="mt-4 text-xs text-slate-400">
          Computing PostgreSQL median and ₹/sq. ft. benchmarks...
        </p>
      ) : error ? (
        <p className="mt-4 text-xs text-rose-400">{error}</p>
      ) : !summary || summary.recordCount === 0 ? (
        <p className="mt-4 rounded-lg border border-slate-800 bg-slate-950/60 px-3.5 py-3 text-xs text-slate-400">
          No verified non-sample {transactionType.toLowerCase()} price records yet
          for this selection.
        </p>
      ) : (
        <div className="mt-4 space-y-3">
          <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
            <div className="rounded-lg border border-slate-800 bg-slate-950/70 p-3">
              <p className="text-[11px] text-slate-400">Median (P50)</p>
              <p className="mt-1 text-base font-bold text-emerald-400">
                {formatInr(summary.medianPriceInr)}
              </p>
            </div>
            <div className="rounded-lg border border-slate-800 bg-slate-950/70 p-3">
              <p className="text-[11px] text-slate-400">Average</p>
              <p className="mt-1 text-base font-semibold text-white">
                {formatInr(summary.avgPriceInr)}
              </p>
            </div>
            <div className="rounded-lg border border-slate-800 bg-slate-950/70 p-3">
              <p className="text-[11px] text-slate-400">Avg ₹ / sq. ft.</p>
              <p className="mt-1 text-base font-semibold text-indigo-300">
                {summary.avgPricePerSqftInr != null
                  ? `${formatInr(summary.avgPricePerSqftInr)}/sq.ft`
                  : "N/A"}
              </p>
            </div>
            <div className="rounded-lg border border-slate-800 bg-slate-950/70 p-3">
              <p className="text-[11px] text-slate-400">Range (Min – Max)</p>
              <p className="mt-1 text-xs font-medium text-slate-200">
                {formatInr(summary.minPriceInr)} – {formatInr(summary.maxPriceInr)}
              </p>
            </div>
          </div>

          <p className="text-[11px] text-slate-500">
            Based on {summary.recordCount} verified{" "}
            {summary.recordCount === 1 ? "observation" : "observations"} ·
            Latest observed {formatShortDate(summary.latestObservedAt)}
          </p>
        </div>
      )}
    </section>
  );
}
