"use client";

import Link from "next/link";
import type { ReactNode } from "react";
import { useAuth } from "@/components/auth/AuthContext";

interface RequireAuthGateProps {
  nextPath: string;
  heading: string;
  description: string;
  children: ReactNode;
}

export default function RequireAuthGate({
  nextPath,
  heading,
  description,
  children,
}: RequireAuthGateProps) {
  const { isAuthenticated, isLoading } = useAuth();

  if (isLoading) {
    return (
      <main className="mx-auto max-w-4xl px-6 py-12">
        <p className="text-sm text-slate-400">Checking authentication session...</p>
      </main>
    );
  }

  if (!isAuthenticated) {
    return (
      <main className="mx-auto max-w-2xl px-6 py-16">
        <div className="rounded-2xl border border-slate-800 bg-slate-900 p-8 text-center shadow-xl">
          <p className="text-xs font-semibold uppercase tracking-[0.2em] text-indigo-400">
            Authentication Required
          </p>
          <h1 className="mt-2 text-2xl font-bold text-white">{heading}</h1>
          <p className="mt-2 text-sm text-slate-400">{description}</p>
          <div className="mt-6 flex flex-wrap justify-center gap-3">
            <Link
              href={`/login?next=${encodeURIComponent(nextPath)}`}
              className="rounded-xl bg-indigo-600 px-5 py-2.5 text-xs font-semibold text-white transition hover:bg-indigo-500"
            >
              Sign in
            </Link>
            <Link
              href="/register"
              className="rounded-xl border border-slate-700 bg-slate-800 px-5 py-2.5 text-xs font-medium text-slate-200 transition hover:bg-slate-700"
            >
              Create account
            </Link>
          </div>
        </div>
      </main>
    );
  }

  return <>{children}</>;
}
