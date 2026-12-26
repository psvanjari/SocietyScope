"use client";

import Link from "next/link";
import { useCallback, useEffect, useState, type FormEvent } from "react";
import { useAuth } from "@/components/auth/AuthContext";
import RequireAuthGate from "@/components/auth/RequireAuthGate";
import AuditHistoryDrawer from "@/components/moderation/AuditHistoryDrawer";
import {
  ApiClientError,
  approvePropertyModeration,
  archivePropertyModeration,
  closeReportModeration,
  createPriceRecord,
  fetchLocalities,
  fetchModerationNearbyPlaces,
  fetchModerationPriceRecords,
  fetchModerationProperties,
  fetchModerationReports,
  fetchModerationSocieties,
  rejectNearbyPlaceModeration,
  rejectPriceRecordModeration,
  rejectPropertyModeration,
  rejectReportModeration,
  rejectSocietyModeration,
  resolveReportModeration,
  startReportReviewModeration,
  verifyNearbyPlaceModeration,
  verifyPriceRecordModeration,
  verifySocietyModeration,
  type AuditTargetType,
} from "@/lib/api";
import {
  formatCarpetArea,
  formatEnumLabel,
  formatInr,
  formatRoomConfiguration,
  formatShortDate,
  type CarpetAreaStatus,
  type RoomConfiguration,
} from "@/lib/formatters";
import type {
  PriceRecord,
  PriceVerificationStatus,
  TransactionType,
} from "@/types/analytics";
import type {
  Locality,
  NearbyPlace,
  PlaceVerificationStatus,
} from "@/types/geography";
import type { ListingReport, ReportStatus } from "@/types/moderation";
import type { ListingStatus, PropertySummary } from "@/types/property";
import type { Society, VerificationStatus } from "@/types/society";

type QueueTab =
  | "PROPERTIES"
  | "SOCIETIES"
  | "NEARBY_PLACES"
  | "PRICE_RECORDS"
  | "REPORTS";

function ModerationWorkspace() {
  const { isModeratorOrAdmin } = useAuth();

  const [tab, setTab] = useState<QueueTab>("PROPERTIES");
  const [feedback, setFeedback] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState<boolean>(false);

  // Queue data states
  const [propertyStatus, setPropertyStatus] =
    useState<ListingStatus>("PENDING_REVIEW");
  const [properties, setProperties] = useState<PropertySummary[]>([]);

  const [societyStatus, setSocietyStatus] =
    useState<VerificationStatus>("PENDING");
  const [societies, setSocieties] = useState<Society[]>([]);

  const [placeStatus, setPlaceStatus] =
    useState<PlaceVerificationStatus>("PENDING");
  const [nearbyPlaces, setNearbyPlaces] = useState<NearbyPlace[]>([]);

  const [priceStatus, setPriceStatus] =
    useState<PriceVerificationStatus>("PENDING");
  const [priceRecords, setPriceRecords] = useState<PriceRecord[]>([]);

  const [reportStatus, setReportStatus] = useState<ReportStatus | "">("");
  const [reports, setReports] = useState<ListingReport[]>([]);

  // Per-row decision inputs & expanded audit trail
  const [reasonMap, setReasonMap] = useState<Record<string, string>>({});
  const [coordMap, setCoordMap] = useState<
    Record<number, { lat: string; lng: string }>
  >({});
  const [openAudit, setOpenAudit] = useState<{
    type: AuditTargetType;
    id: number;
  } | null>(null);

  // Price record ingestion form
  const [showCreatePrice, setShowCreatePrice] = useState<boolean>(false);
  const [localities, setLocalities] = useState<Locality[]>([]);
  const [prLocalityCode, setPrLocalityCode] = useState<string>("BANER");
  const [prTxType, setPrTxType] = useState<TransactionType>("RENT");
  const [prPrice, setPrPrice] = useState<string>("");
  const [prAreaStatus, setPrAreaStatus] = useState<CarpetAreaStatus>("KNOWN");
  const [prAreaSqft, setPrAreaSqft] = useState<string>("");
  const [prRoomConfig, setPrRoomConfig] = useState<RoomConfiguration>("BHK");
  const [prBhk, setPrBhk] = useState<string>("2");
  const [prObservedAt, setPrObservedAt] = useState<string>(
    new Date().toISOString().slice(0, 16)
  );

  const getReason = (key: string) => (reasonMap[key] ?? "").trim();
  const setRowReason = (key: string, value: string) =>
    setReasonMap((prev) => ({ ...prev, [key]: value }));

  const loadActiveQueue = useCallback(
    async (signal?: AbortSignal) => {
      if (!isModeratorOrAdmin) return;
      setLoading(true);
      setError(null);

      try {
        if (tab === "PROPERTIES") {
          const res = await fetchModerationProperties(propertyStatus, 0, 20, signal);
          if (!signal?.aborted) setProperties(res.items);
        } else if (tab === "SOCIETIES") {
          const res = await fetchModerationSocieties(societyStatus, 0, 20, signal);
          if (!signal?.aborted) setSocieties(res.items);
        } else if (tab === "NEARBY_PLACES") {
          const res = await fetchModerationNearbyPlaces(placeStatus, 0, 20, signal);
          if (!signal?.aborted) setNearbyPlaces(res.items);
        } else if (tab === "PRICE_RECORDS") {
          const [res, locPage] = await Promise.all([
            fetchModerationPriceRecords(priceStatus, 0, 20, signal),
            fetchLocalities(signal),
          ]);
          if (!signal?.aborted) {
            setPriceRecords(res.items);
            setLocalities(locPage.items);
          }
        } else if (tab === "REPORTS") {
          const res = await fetchModerationReports(
            reportStatus || undefined,
            0,
            20,
            signal
          );
          if (!signal?.aborted) setReports(res.items);
        }
        if (!signal?.aborted) setLoading(false);
      } catch (err: unknown) {
        if (signal?.aborted) return;
        setError(
          err instanceof ApiClientError
            ? err.message
            : "Failed to load moderation queue."
        );
        setLoading(false);
      }
    },
    [
      isModeratorOrAdmin,
      tab,
      propertyStatus,
      societyStatus,
      placeStatus,
      priceStatus,
      reportStatus,
    ]
  );

  useEffect(() => {
    const controller = new AbortController();
    void Promise.resolve().then(() => {
      if (!controller.signal.aborted) {
        return loadActiveQueue(controller.signal);
      }
    });
    return () => {
      controller.abort();
    };
  }, [loadActiveQueue]);

  if (!isModeratorOrAdmin) {
    return (
      <main className="mx-auto max-w-2xl px-6 py-16">
        <div className="rounded-2xl border border-rose-500/30 bg-slate-900 p-8 text-center shadow-xl">
          <p className="text-xs font-semibold uppercase tracking-[0.2em] text-rose-400">
            403 · Access Denied
          </p>
          <h1 className="mt-2 text-2xl font-bold text-white">
            Moderator Privileges Required
          </h1>
          <p className="mt-2 text-sm text-slate-400">
            Your signed-in account does not hold the <code>MODERATOR</code> or{" "}
            <code>ADMIN</code> role.
          </p>
          <Link
            href="/"
            className="mt-6 inline-block rounded-xl bg-indigo-600 px-5 py-2.5 text-xs font-semibold text-white hover:bg-indigo-500"
          >
            Back to Discovery
          </Link>
        </div>
      </main>
    );
  }

  const runAction = async (label: string, fn: () => Promise<unknown>) => {
    setError(null);
    setFeedback(null);
    try {
      await fn();
      setFeedback(label);
      await loadActiveQueue();
    } catch (err: unknown) {
      setError(err instanceof ApiClientError ? err.message : "Action failed.");
    }
  };

  const handleCreatePriceRecord = async (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    await runAction("Created new PENDING price observation.", async () => {
      await createPriceRecord({
        localityCode: prLocalityCode,
        sourceCode: "ADMIN_ENTRY",
        transactionType: prTxType,
        priceInr: Number(prPrice),
        areaStatus: prAreaStatus,
        areaSqft:
          prAreaStatus === "KNOWN" && prAreaSqft ? Number(prAreaSqft) : null,
        roomConfiguration: prRoomConfig,
        bhk: prRoomConfig === "BHK" ? Number(prBhk) : null,
        observedAt: new Date(prObservedAt).toISOString(),
      });
      setPrPrice("");
      setPrAreaSqft("");
      setShowCreatePrice(false);
    });
  };

  const toggleAudit = (type: AuditTargetType, id: number) => {
    setOpenAudit((prev) =>
      prev && prev.type === type && prev.id === id ? null : { type, id }
    );
  };

  const TABS: { key: QueueTab; label: string }[] = [
    { key: "PROPERTIES", label: "Properties" },
    { key: "SOCIETIES", label: "Societies" },
    { key: "NEARBY_PLACES", label: "Nearby Places" },
    { key: "PRICE_RECORDS", label: "Price Records" },
    { key: "REPORTS", label: "Listing Reports" },
  ];

  return (
    <main className="mx-auto max-w-6xl space-y-6 px-6 py-10">
      <header className="space-y-2">
        <p className="text-xs font-semibold uppercase tracking-[0.2em] text-indigo-400">
          Moderator &amp; Admin Governance
        </p>
        <h1 className="text-3xl font-bold tracking-tight text-white">
          Moderation Queue &amp; Audit Console
        </h1>
        <p className="text-sm text-slate-400">
          Enforce four-eyes approval, verify geospatial coordinates and OSM
          data, adjudicate reports, and inspect append-only audit logs.
        </p>
      </header>

      {/* Queue Tabs */}
      <div className="flex flex-wrap gap-2 border-b border-slate-800 pb-3">
        {TABS.map((item) => (
          <button
            key={item.key}
            type="button"
            onClick={() => {
              setTab(item.key);
              setError(null);
              setFeedback(null);
            }}
            className={`rounded-xl px-4 py-2 text-xs font-semibold transition ${
              tab === item.key
                ? "bg-indigo-600 text-white"
                : "border border-slate-800 bg-slate-900 text-slate-400 hover:text-white"
            }`}
          >
            {item.label}
          </button>
        ))}
      </div>

      {feedback && (
        <div className="rounded-xl border border-emerald-500/30 bg-emerald-500/10 p-3 text-xs text-emerald-300">
          {feedback}
        </div>
      )}

      {error && (
        <div className="rounded-xl border border-rose-500/40 bg-rose-500/10 p-3 text-xs text-rose-300">
          {error}
        </div>
      )}

      {/* 1. PROPERTIES TAB */}
      {tab === "PROPERTIES" && (
        <section className="space-y-4">
          <div className="flex items-center justify-between">
            <select
              value={propertyStatus}
              onChange={(e) =>
                setPropertyStatus(e.target.value as ListingStatus)
              }
              className="rounded-xl border border-slate-700 bg-slate-900 px-3 py-2 text-xs text-white"
            >
              <option value="PENDING_REVIEW">PENDING_REVIEW</option>
              <option value="APPROVED">APPROVED</option>
              <option value="REJECTED">REJECTED</option>
              <option value="ARCHIVED">ARCHIVED</option>
            </select>
            <span className="text-xs text-slate-400">
              {properties.length} items shown
            </span>
          </div>

          {loading ? (
            <p className="text-xs text-slate-400">Loading properties...</p>
          ) : properties.length === 0 ? (
            <p className="rounded-xl border border-slate-800 bg-slate-900/60 p-6 text-xs text-slate-400">
              No properties with status {propertyStatus}.
            </p>
          ) : (
            properties.map((p) => {
              const rKey = `prop-${p.id}`;
              const coords = coordMap[p.id] ?? { lat: "", lng: "" };
              return (
                <div
                  key={p.id}
                  className="rounded-2xl border border-slate-800 bg-slate-900/90 p-5 shadow-md"
                >
                  <div className="flex flex-wrap items-start justify-between gap-3">
                    <div>
                      <p className="text-xs text-slate-400">
                        #{p.id} · {p.localityName} ·{" "}
                        {formatEnumLabel(p.listingStatus)} ·{" "}
                        {formatInr(p.monthlyRentInr)}/mo
                      </p>
                      <h2 className="mt-1 text-base font-semibold text-white">
                        <Link
                          href={`/properties/${p.id}`}
                          className="hover:text-indigo-300"
                        >
                          {p.propertyTitle}
                        </Link>
                      </h2>
                      <p className="mt-0.5 text-xs text-slate-400">
                        {formatRoomConfiguration(p.roomConfiguration, p.bhk)} ·{" "}
                        {formatCarpetArea(p.carpetAreaStatus, p.carpetAreaSqft)}
                      </p>
                    </div>
                    <button
                      type="button"
                      onClick={() => toggleAudit("properties", p.id)}
                      className="rounded-lg border border-slate-700 bg-slate-800 px-3 py-1 text-xs text-slate-200 hover:bg-slate-700"
                    >
                      Audit Log
                    </button>
                  </div>

                  <div className="mt-4 grid gap-2 sm:grid-cols-4">
                    <input
                      type="number"
                      step="0.00001"
                      value={coords.lat}
                      onChange={(e) =>
                        setCoordMap((prev) => ({
                          ...prev,
                          [p.id]: { ...coords, lat: e.target.value },
                        }))
                      }
                      placeholder="Latitude (optional if set)"
                      className="rounded-lg border border-slate-700 bg-slate-950 px-3 py-1.5 text-xs text-white"
                    />
                    <input
                      type="number"
                      step="0.00001"
                      value={coords.lng}
                      onChange={(e) =>
                        setCoordMap((prev) => ({
                          ...prev,
                          [p.id]: { ...coords, lng: e.target.value },
                        }))
                      }
                      placeholder="Longitude (optional if set)"
                      className="rounded-lg border border-slate-700 bg-slate-950 px-3 py-1.5 text-xs text-white"
                    />
                    <input
                      type="text"
                      value={reasonMap[rKey] ?? ""}
                      onChange={(e) => setRowReason(rKey, e.target.value)}
                      placeholder="Reason (required for reject/archive)"
                      className="sm:col-span-2 rounded-lg border border-slate-700 bg-slate-950 px-3 py-1.5 text-xs text-white"
                    />
                  </div>

                  <div className="mt-3 flex flex-wrap gap-2">
                    {(p.listingStatus === "PENDING_REVIEW" ||
                      p.listingStatus === "REJECTED") && (
                      <button
                        type="button"
                        onClick={() =>
                          runAction(`Approved property #${p.id}.`, () =>
                            approvePropertyModeration(p.id, {
                              latitude: coords.lat
                                ? Number(coords.lat)
                                : undefined,
                              longitude: coords.lng
                                ? Number(coords.lng)
                                : undefined,
                              reason: getReason(rKey) || undefined,
                            })
                          )
                        }
                        className="rounded-lg bg-emerald-600 px-3.5 py-1.5 text-xs font-semibold text-white hover:bg-emerald-500"
                      >
                        Approve
                      </button>
                    )}

                    {p.listingStatus === "PENDING_REVIEW" && (
                      <button
                        type="button"
                        onClick={() => {
                          if (!getReason(rKey)) {
                            setError("Enter a rejection reason first.");
                            return;
                          }
                          void runAction(`Rejected property #${p.id}.`, () =>
                            rejectPropertyModeration(p.id, getReason(rKey))
                          );
                        }}
                        className="rounded-lg border border-rose-500/40 bg-rose-500/15 px-3.5 py-1.5 text-xs font-semibold text-rose-200 hover:bg-rose-500/25"
                      >
                        Reject
                      </button>
                    )}

                    {p.listingStatus === "APPROVED" && (
                      <button
                        type="button"
                        onClick={() => {
                          if (!getReason(rKey)) {
                            setError("Enter an archive reason first.");
                            return;
                          }
                          void runAction(`Archived property #${p.id}.`, () =>
                            archivePropertyModeration(p.id, getReason(rKey))
                          );
                        }}
                        className="rounded-lg border border-amber-500/40 bg-amber-500/15 px-3.5 py-1.5 text-xs font-semibold text-amber-200 hover:bg-amber-500/25"
                      >
                        Archive
                      </button>
                    )}
                  </div>

                  {openAudit?.type === "properties" &&
                    openAudit.id === p.id && (
                      <AuditHistoryDrawer
                        targetType="properties"
                        targetId={p.id}
                      />
                    )}
                </div>
              );
            })
          )}
        </section>
      )}

      {/* 2. SOCIETIES TAB */}
      {tab === "SOCIETIES" && (
        <section className="space-y-4">
          <select
            value={societyStatus}
            onChange={(e) =>
              setSocietyStatus(e.target.value as VerificationStatus)
            }
            className="rounded-xl border border-slate-700 bg-slate-900 px-3 py-2 text-xs text-white"
          >
            <option value="PENDING">PENDING</option>
            <option value="VERIFIED">VERIFIED</option>
            <option value="REJECTED">REJECTED</option>
            <option value="UNVERIFIED">UNVERIFIED</option>
          </select>

          {loading ? (
            <p className="text-xs text-slate-400">Loading societies...</p>
          ) : societies.length === 0 ? (
            <p className="rounded-xl border border-slate-800 bg-slate-900/60 p-6 text-xs text-slate-400">
              No societies with status {societyStatus}.
            </p>
          ) : (
            societies.map((s) => {
              const rKey = `soc-${s.id}`;
              return (
                <div
                  key={s.id}
                  className="rounded-2xl border border-slate-800 bg-slate-900/90 p-5"
                >
                  <div className="flex flex-wrap items-start justify-between gap-3">
                    <div>
                      <p className="text-xs text-slate-400">
                        #{s.id} · {s.localityName} · {s.verificationStatus}
                      </p>
                      <h2 className="mt-1 text-base font-semibold text-white">
                        {s.societyName}
                      </h2>
                    </div>
                    <button
                      type="button"
                      onClick={() => toggleAudit("societies", s.id)}
                      className="rounded-lg border border-slate-700 bg-slate-800 px-3 py-1 text-xs text-slate-200 hover:bg-slate-700"
                    >
                      Audit Log
                    </button>
                  </div>

                  <div className="mt-3 flex flex-wrap gap-2">
                    <input
                      type="text"
                      value={reasonMap[rKey] ?? ""}
                      onChange={(e) => setRowReason(rKey, e.target.value)}
                      placeholder="Decision reason (required for reject)"
                      className="min-w-[240px] flex-1 rounded-lg border border-slate-700 bg-slate-950 px-3 py-1.5 text-xs text-white"
                    />
                    <button
                      type="button"
                      onClick={() =>
                        runAction(`Verified society #${s.id}.`, () =>
                          verifySocietyModeration(
                            s.id,
                            getReason(rKey) || undefined
                          )
                        )
                      }
                      className="rounded-lg bg-emerald-600 px-3.5 py-1.5 text-xs font-semibold text-white hover:bg-emerald-500"
                    >
                      Verify
                    </button>
                    <button
                      type="button"
                      onClick={() => {
                        if (!getReason(rKey)) {
                          setError("Enter a rejection reason first.");
                          return;
                        }
                        void runAction(`Rejected society #${s.id}.`, () =>
                          rejectSocietyModeration(s.id, getReason(rKey))
                        );
                      }}
                      className="rounded-lg border border-rose-500/40 bg-rose-500/15 px-3.5 py-1.5 text-xs font-semibold text-rose-200"
                    >
                      Reject
                    </button>
                  </div>

                  {openAudit?.type === "societies" &&
                    openAudit.id === s.id && (
                      <AuditHistoryDrawer
                        targetType="societies"
                        targetId={s.id}
                      />
                    )}
                </div>
              );
            })
          )}
        </section>
      )}

      {/* 3. NEARBY PLACES TAB */}
      {tab === "NEARBY_PLACES" && (
        <section className="space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <select
              value={placeStatus}
              onChange={(e) =>
                setPlaceStatus(e.target.value as PlaceVerificationStatus)
              }
              className="rounded-xl border border-slate-700 bg-slate-900 px-3 py-2 text-xs text-white"
            >
              <option value="PENDING">PENDING</option>
              <option value="VERIFIED">VERIFIED</option>
              <option value="REJECTED">REJECTED</option>
              <option value="UNVERIFIED">UNVERIFIED</option>
            </select>
            <span className="text-[11px] text-slate-400">
              Geographic data attribution: © OpenStreetMap contributors
            </span>
          </div>

          {loading ? (
            <p className="text-xs text-slate-400">Loading nearby places...</p>
          ) : nearbyPlaces.length === 0 ? (
            <p className="rounded-xl border border-slate-800 bg-slate-900/60 p-6 text-xs text-slate-400">
              No nearby places with status {placeStatus}.
            </p>
          ) : (
            nearbyPlaces.map((np) => {
              const rKey = `np-${np.id}`;
              return (
                <div
                  key={np.id}
                  className="rounded-2xl border border-slate-800 bg-slate-900/90 p-5"
                >
                  <div className="flex flex-wrap items-start justify-between gap-3">
                    <div>
                      <p className="text-xs text-slate-400">
                        #{np.id} · {np.placeCategory} · {np.localityName} ·{" "}
                        {np.verificationStatus}
                      </p>
                      <h2 className="mt-1 text-base font-semibold text-white">
                        {np.placeName}
                      </h2>
                      <p className="mt-0.5 text-[11px] text-slate-400">
                        Source: {np.sourceName}
                        {np.attributionText ? ` · ${np.attributionText}` : ""}
                      </p>
                    </div>
                    <button
                      type="button"
                      onClick={() => toggleAudit("nearby-places", np.id)}
                      className="rounded-lg border border-slate-700 bg-slate-800 px-3 py-1 text-xs text-slate-200 hover:bg-slate-700"
                    >
                      Audit Log
                    </button>
                  </div>

                  <div className="mt-3 flex flex-wrap gap-2">
                    <input
                      type="text"
                      value={reasonMap[rKey] ?? ""}
                      onChange={(e) => setRowReason(rKey, e.target.value)}
                      placeholder="Reason (required for reject)"
                      className="min-w-[240px] flex-1 rounded-lg border border-slate-700 bg-slate-950 px-3 py-1.5 text-xs text-white"
                    />
                    <button
                      type="button"
                      onClick={() =>
                        runAction(`Verified nearby place #${np.id}.`, () =>
                          verifyNearbyPlaceModeration(
                            np.id,
                            getReason(rKey) || undefined
                          )
                        )
                      }
                      className="rounded-lg bg-emerald-600 px-3.5 py-1.5 text-xs font-semibold text-white hover:bg-emerald-500"
                    >
                      Verify
                    </button>
                    <button
                      type="button"
                      onClick={() => {
                        if (!getReason(rKey)) {
                          setError("Enter a rejection reason first.");
                          return;
                        }
                        void runAction(`Rejected nearby place #${np.id}.`, () =>
                          rejectNearbyPlaceModeration(np.id, getReason(rKey))
                        );
                      }}
                      className="rounded-lg border border-rose-500/40 bg-rose-500/15 px-3.5 py-1.5 text-xs font-semibold text-rose-200"
                    >
                      Reject
                    </button>
                  </div>

                  {openAudit?.type === "nearby-places" &&
                    openAudit.id === np.id && (
                      <AuditHistoryDrawer
                        targetType="nearby-places"
                        targetId={np.id}
                      />
                    )}
                </div>
              );
            })
          )}
        </section>
      )}

      {/* 4. PRICE RECORDS TAB */}
      {tab === "PRICE_RECORDS" && (
        <section className="space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <select
              value={priceStatus}
              onChange={(e) =>
                setPriceStatus(e.target.value as PriceVerificationStatus)
              }
              className="rounded-xl border border-slate-700 bg-slate-900 px-3 py-2 text-xs text-white"
            >
              <option value="PENDING">PENDING</option>
              <option value="VERIFIED">VERIFIED</option>
              <option value="REJECTED">REJECTED</option>
              <option value="UNVERIFIED">UNVERIFIED</option>
            </select>
            <button
              type="button"
              onClick={() => setShowCreatePrice((prev) => !prev)}
              className="rounded-xl bg-indigo-600 px-4 py-2 text-xs font-semibold text-white hover:bg-indigo-500"
            >
              {showCreatePrice ? "Close Form" : "+ Add Price Observation"}
            </button>
          </div>

          {showCreatePrice && (
            <form
              onSubmit={handleCreatePriceRecord}
              className="grid gap-3 rounded-2xl border border-slate-800 bg-slate-900 p-5 sm:grid-cols-4"
            >
              <select
                value={prLocalityCode}
                onChange={(e) => setPrLocalityCode(e.target.value)}
                className="rounded-lg border border-slate-700 bg-slate-950 px-3 py-2 text-xs text-white"
              >
                {(localities.length > 0
                  ? localities
                  : [
                      { localityCode: "BANER", localityName: "Baner" },
                      { localityCode: "WAKAD", localityName: "Wakad" },
                      { localityCode: "HINJAWADI", localityName: "Hinjawadi" },
                      { localityCode: "KHARADI", localityName: "Kharadi" },
                    ]
                ).map((loc) => (
                  <option key={loc.localityCode} value={loc.localityCode}>
                    {loc.localityName}
                  </option>
                ))}
              </select>
              <select
                value={prTxType}
                onChange={(e) =>
                  setPrTxType(e.target.value as TransactionType)
                }
                className="rounded-lg border border-slate-700 bg-slate-950 px-3 py-2 text-xs text-white"
              >
                <option value="RENT">RENT</option>
                <option value="SALE">SALE</option>
              </select>
              <input
                type="number"
                required
                min={1}
                step="0.01"
                value={prPrice}
                onChange={(e) => setPrPrice(e.target.value)}
                placeholder="Price (INR ₹)"
                className="rounded-lg border border-slate-700 bg-slate-950 px-3 py-2 text-xs text-white"
              />
              <input
                type="datetime-local"
                required
                value={prObservedAt}
                onChange={(e) => setPrObservedAt(e.target.value)}
                className="rounded-lg border border-slate-700 bg-slate-950 px-3 py-2 text-xs text-white"
              />
              <select
                value={prAreaStatus}
                onChange={(e) => {
                  const v = e.target.value as CarpetAreaStatus;
                  setPrAreaStatus(v);
                  if (v === "UNKNOWN") setPrAreaSqft("");
                }}
                className="rounded-lg border border-slate-700 bg-slate-950 px-3 py-2 text-xs text-white"
              >
                <option value="KNOWN">Area: KNOWN</option>
                <option value="UNKNOWN">Area: UNKNOWN</option>
              </select>
              <input
                type="number"
                min={1}
                step="0.01"
                required={prAreaStatus === "KNOWN"}
                disabled={prAreaStatus === "UNKNOWN"}
                value={prAreaSqft}
                onChange={(e) => setPrAreaSqft(e.target.value)}
                placeholder="Area sq. ft."
                className="rounded-lg border border-slate-700 bg-slate-950 px-3 py-2 text-xs text-white disabled:opacity-40"
              />
              <select
                value={prRoomConfig}
                onChange={(e) =>
                  setPrRoomConfig(e.target.value as RoomConfiguration)
                }
                className="rounded-lg border border-slate-700 bg-slate-950 px-3 py-2 text-xs text-white"
              >
                <option value="BHK">BHK</option>
                <option value="RK">1 RK</option>
                <option value="STUDIO">Studio</option>
              </select>
              <div className="flex gap-2">
                <input
                  type="number"
                  min={1}
                  max={20}
                  required={prRoomConfig === "BHK"}
                  disabled={prRoomConfig !== "BHK"}
                  value={prRoomConfig === "BHK" ? prBhk : ""}
                  onChange={(e) => setPrBhk(e.target.value)}
                  placeholder="BHK"
                  className="w-20 rounded-lg border border-slate-700 bg-slate-950 px-2 py-2 text-xs text-white disabled:opacity-40"
                />
                <button
                  type="submit"
                  className="flex-1 rounded-lg bg-emerald-600 px-3 py-2 text-xs font-semibold text-white hover:bg-emerald-500"
                >
                  Save
                </button>
              </div>
            </form>
          )}

          {loading ? (
            <p className="text-xs text-slate-400">Loading price records...</p>
          ) : priceRecords.length === 0 ? (
            <p className="rounded-xl border border-slate-800 bg-slate-900/60 p-6 text-xs text-slate-400">
              No price records with status {priceStatus}.
            </p>
          ) : (
            priceRecords.map((pr) => (
              <div
                key={pr.id}
                className="flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-slate-800 bg-slate-900/90 p-5"
              >
                <div>
                  <p className="text-xs text-slate-400">
                    #{pr.id} · {pr.localityName}
                    {pr.societyName ? ` · ${pr.societyName}` : ""} ·{" "}
                    {pr.transactionType} · {pr.verificationStatus}
                  </p>
                  <p className="mt-1 text-base font-bold text-emerald-400">
                    {formatInr(pr.priceInr)}
                    <span className="ml-2 text-xs font-normal text-slate-300">
                      {formatRoomConfiguration(pr.roomConfiguration, pr.bhk)} ·{" "}
                      {formatCarpetArea(pr.areaStatus, pr.areaSqft)}
                    </span>
                  </p>
                  <p className="mt-0.5 text-[11px] text-slate-500">
                    Observed {formatShortDate(pr.observedAt)} · Source:{" "}
                    {pr.sourceName}
                  </p>
                </div>

                {(pr.verificationStatus === "PENDING" ||
                  pr.verificationStatus === "UNVERIFIED") && (
                  <div className="flex gap-2">
                    <button
                      type="button"
                      onClick={() =>
                        runAction(`Verified price record #${pr.id}.`, () =>
                          verifyPriceRecordModeration(pr.id)
                        )
                      }
                      className="rounded-lg bg-emerald-600 px-3.5 py-1.5 text-xs font-semibold text-white hover:bg-emerald-500"
                    >
                      Verify
                    </button>
                    <button
                      type="button"
                      onClick={() =>
                        runAction(`Rejected price record #${pr.id}.`, () =>
                          rejectPriceRecordModeration(pr.id)
                        )
                      }
                      className="rounded-lg border border-rose-500/40 bg-rose-500/15 px-3.5 py-1.5 text-xs font-semibold text-rose-200"
                    >
                      Reject
                    </button>
                  </div>
                )}
              </div>
            ))
          )}
        </section>
      )}

      {/* 5. REPORTS TAB */}
      {tab === "REPORTS" && (
        <section className="space-y-4">
          <select
            value={reportStatus}
            onChange={(e) =>
              setReportStatus(e.target.value as ReportStatus | "")
            }
            className="rounded-xl border border-slate-700 bg-slate-900 px-3 py-2 text-xs text-white"
          >
            <option value="">ALL STATUSES</option>
            <option value="OPEN">OPEN</option>
            <option value="UNDER_REVIEW">UNDER_REVIEW</option>
            <option value="RESOLVED">RESOLVED</option>
            <option value="REJECTED">REJECTED</option>
            <option value="CLOSED">CLOSED</option>
          </select>

          {loading ? (
            <p className="text-xs text-slate-400">Loading reports...</p>
          ) : reports.length === 0 ? (
            <p className="rounded-xl border border-slate-800 bg-slate-900/60 p-6 text-xs text-slate-400">
              No listing reports found for this filter.
            </p>
          ) : (
            reports.map((rep) => {
              const rKey = `rep-${rep.id}`;
              return (
                <div
                  key={rep.id}
                  className="rounded-2xl border border-slate-800 bg-slate-900/90 p-5"
                >
                  <div className="flex flex-wrap items-start justify-between gap-3">
                    <div>
                      <p className="text-xs text-slate-400">
                        Report #{rep.id} · {formatEnumLabel(rep.reportReason)} ·{" "}
                        {rep.reportStatus}
                      </p>
                      <h2 className="mt-1 text-base font-semibold text-white">
                        <Link
                          href={`/properties/${rep.propertyId}`}
                          className="hover:text-indigo-300"
                        >
                          {rep.propertyTitle} (#{rep.propertyId})
                        </Link>
                      </h2>
                      {rep.description && (
                        <p className="mt-1 text-xs text-slate-300">
                          {rep.description}
                        </p>
                      )}
                    </div>
                    <button
                      type="button"
                      onClick={() => toggleAudit("reports", rep.id)}
                      className="rounded-lg border border-slate-700 bg-slate-800 px-3 py-1 text-xs text-slate-200 hover:bg-slate-700"
                    >
                      Audit Log
                    </button>
                  </div>

                  <div className="mt-3 flex flex-wrap gap-2">
                    <input
                      type="text"
                      value={reasonMap[rKey] ?? ""}
                      onChange={(e) => setRowReason(rKey, e.target.value)}
                      placeholder="Moderation note / resolution reason"
                      className="min-w-[220px] flex-1 rounded-lg border border-slate-700 bg-slate-950 px-3 py-1.5 text-xs text-white"
                    />
                    {rep.reportStatus === "OPEN" && (
                      <button
                        type="button"
                        onClick={() =>
                          runAction(`Started review on report #${rep.id}.`, () =>
                            startReportReviewModeration(
                              rep.id,
                              getReason(rKey) || undefined
                            )
                          )
                        }
                        className="rounded-lg border border-indigo-500/40 bg-indigo-500/15 px-3 py-1.5 text-xs font-semibold text-indigo-200"
                      >
                        Start Review
                      </button>
                    )}
                    {(rep.reportStatus === "OPEN" ||
                      rep.reportStatus === "UNDER_REVIEW") && (
                      <>
                        <button
                          type="button"
                          onClick={() => {
                            if (!getReason(rKey)) {
                              setError("Enter a resolution reason first.");
                              return;
                            }
                            void runAction(`Resolved report #${rep.id}.`, () =>
                              resolveReportModeration(rep.id, getReason(rKey))
                            );
                          }}
                          className="rounded-lg bg-emerald-600 px-3 py-1.5 text-xs font-semibold text-white"
                        >
                          Resolve
                        </button>
                        <button
                          type="button"
                          onClick={() => {
                            if (!getReason(rKey)) {
                              setError("Enter a rejection reason first.");
                              return;
                            }
                            void runAction(`Rejected report #${rep.id}.`, () =>
                              rejectReportModeration(rep.id, getReason(rKey))
                            );
                          }}
                          className="rounded-lg border border-rose-500/40 bg-rose-500/15 px-3 py-1.5 text-xs font-semibold text-rose-200"
                        >
                          Reject
                        </button>
                      </>
                    )}
                    {rep.reportStatus !== "CLOSED" && (
                      <button
                        type="button"
                        onClick={() => {
                          if (!getReason(rKey)) {
                            setError("Enter a closing reason first.");
                            return;
                          }
                          void runAction(`Closed report #${rep.id}.`, () =>
                            closeReportModeration(rep.id, getReason(rKey))
                          );
                        }}
                        className="rounded-lg border border-slate-700 bg-slate-800 px-3 py-1.5 text-xs text-slate-300"
                      >
                        Close
                      </button>
                    )}
                  </div>

                  {openAudit?.type === "reports" && openAudit.id === rep.id && (
                    <AuditHistoryDrawer
                      targetType="reports"
                      targetId={rep.id}
                    />
                  )}
                </div>
              );
            })
          )}
        </section>
      )}
    </main>
  );
}

export default function ModerationPage() {
  return (
    <RequireAuthGate
      nextPath="/moderation"
      heading="Sign in to access Moderation Console"
      description="This console is restricted to SocietyScope Moderators and Administrators."
    >
      <ModerationWorkspace />
    </RequireAuthGate>
  );
}
