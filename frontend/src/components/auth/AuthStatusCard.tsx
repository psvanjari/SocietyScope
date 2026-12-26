"use client";

import Link from "next/link";
import { useAuth } from "@/components/auth/AuthContext";

export default function AuthStatusCard() {
  const { user, isAuthenticated, isModeratorOrAdmin, isLoading, logout } =
    useAuth();

  return (
    <section className="w-full rounded-xl border border-slate-800 bg-slate-900 p-6 shadow-xl">
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <h2 className="text-base font-semibold text-white">
            Authentication Session
          </h2>
          <p className="mt-1 text-xs text-slate-400">
            Stateless Bearer JWT hydration via <code className="text-slate-300">/api/v1/auth/me</code>
          </p>
        </div>
        <span
          className={`rounded-full border px-3 py-1 text-xs font-semibold ${
            isLoading
              ? "border-slate-700 bg-slate-800 text-slate-300"
              : isAuthenticated
                ? "border-emerald-500/30 bg-emerald-500/10 text-emerald-400"
                : "border-amber-500/30 bg-amber-500/10 text-amber-300"
          }`}
        >
          {isLoading
            ? "CHECKING..."
            : isAuthenticated
              ? `SIGNED IN · ${user?.role}`
              : "GUEST SESSION"}
        </span>
      </div>

      {isLoading ? (
        <p className="mt-4 text-sm text-slate-400">
          Verifying local session token...
        </p>
      ) : isAuthenticated && user ? (
        <div className="mt-4 space-y-3">
          <div className="rounded-lg border border-slate-800 bg-slate-950/70 p-4 text-sm">
            <p className="font-medium text-slate-100">
              {user.fullName || "Unnamed user"}
            </p>
            <p className="mt-0.5 text-xs text-slate-400">{user.email}</p>
            <p className="mt-2 text-xs text-slate-500">
              Account status: <span className="text-slate-300">{user.accountStatus}</span>
              {isModeratorOrAdmin && (
                <span className="ml-3 text-indigo-400">
                  · Moderator controls enabled
                </span>
              )}
            </p>
          </div>
          <div className="flex flex-wrap gap-2">
            <button
              type="button"
              onClick={logout}
              className="rounded-lg border border-slate-700 bg-slate-800 px-3 py-1.5 text-xs font-medium text-slate-200 transition hover:bg-slate-700"
            >
              Sign out
            </button>
          </div>
        </div>
      ) : (
        <div className="mt-4 space-y-4">
          <p className="text-sm text-slate-400">
            Sign in or register to unlock bookmarks, private property contact reveal, listing submissions, and moderation actions.
          </p>
          <div className="flex flex-wrap gap-3">
            <Link
              href="/login"
              className="rounded-lg bg-indigo-600 px-4 py-2 text-xs font-semibold text-white transition hover:bg-indigo-500"
            >
              Sign in
            </Link>
            <Link
              href="/register"
              className="rounded-lg border border-slate-700 bg-slate-800 px-4 py-2 text-xs font-medium text-slate-200 transition hover:bg-slate-700"
            >
              Create account
            </Link>
          </div>
        </div>
      )}
    </section>
  );
}
