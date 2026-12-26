"use client";

import { useEffect, useState } from "react";
import {
  ApiClientError,
  fetchModerationAuditHistory,
  type AuditTargetType,
} from "@/lib/api";
import { formatEnumLabel, formatShortDate } from "@/lib/formatters";
import type { ModerationAuditLog } from "@/types/moderation";

interface AuditHistoryDrawerProps {
  targetType: AuditTargetType;
  targetId: number;
}

export default function AuditHistoryDrawer({
  targetType,
  targetId,
}: AuditHistoryDrawerProps) {
  const [logs, setLogs] = useState<ModerationAuditLog[]>([]);
  const [loading, setLoading] = useState<boolean>(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    const controller = new AbortController();

    void Promise.resolve().then(async () => {
      if (controller.signal.aborted) return;
      setLoading(true);
      setError(null);
      try {
        const page = await fetchModerationAuditHistory(
          targetType,
          targetId,
          controller.signal
        );
        if (!controller.signal.aborted) {
          setLogs(page.items);
          setLoading(false);
        }
      } catch (err: unknown) {
        if (controller.signal.aborted) return;
        setError(
          err instanceof ApiClientError
            ? err.message
            : "Unable to load audit log."
        );
        setLoading(false);
      }
    });

    return () => {
      controller.abort();
    };
  }, [targetType, targetId]);

  if (loading) {
    return (
      <p className="mt-3 text-xs text-slate-400">Loading audit trail...</p>
    );
  }

  if (error) {
    return <p className="mt-3 text-xs text-rose-400">{error}</p>;
  }

  if (logs.length === 0) {
    return (
      <p className="mt-3 text-xs text-slate-500">
        No moderation audit entries recorded yet.
      </p>
    );
  }

  return (
    <div className="mt-3 space-y-2 rounded-xl border border-slate-800 bg-slate-950/80 p-3">
      <p className="text-[11px] font-semibold uppercase tracking-wider text-slate-400">
        Append-Only Audit Trail
      </p>
      {logs.map((entry) => (
        <div
          key={entry.id}
          className="border-t border-slate-800/80 pt-2 text-xs first:border-t-0 first:pt-0"
        >
          <div className="flex flex-wrap items-center justify-between gap-2">
            <span className="font-medium text-indigo-300">
              {formatEnumLabel(entry.action)}
              {entry.oldStatus || entry.newStatus
                ? ` (${entry.oldStatus ?? "—"} → ${entry.newStatus ?? "—"})`
                : ""}
            </span>
            <span className="text-[11px] text-slate-500">
              {formatShortDate(entry.createdAt)} ·{" "}
              {entry.actorEmail ?? `User #${entry.actorUserId ?? "?"}`}
            </span>
          </div>
          {entry.reason && (
            <p className="mt-0.5 text-slate-300">Reason: {entry.reason}</p>
          )}
        </div>
      ))}
    </div>
  );
}
