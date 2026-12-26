import BackendHealthCard from "@/components/BackendHealthCard";
import AuthStatusCard from "@/components/auth/AuthStatusCard";
import PropertyDiscoveryFeed from "@/components/discovery/PropertyDiscoveryFeed";

export default function Home() {
  return (
    <main className="px-6 py-10 text-slate-100">
      <div className="mx-auto max-w-6xl space-y-10">
        <header className="space-y-3">
          <p className="text-xs font-semibold uppercase tracking-[0.2em] text-indigo-400">
            Geospatial Rental Discovery · Pune Metropolitan Region
          </p>

          <h1 className="text-3xl font-bold tracking-tight sm:text-4xl">
            Verified Rentals &amp; Local Price Intelligence
          </h1>

          <p className="max-w-2xl text-sm text-slate-400">
            Search approved properties across Baner, Wakad, Hinjawadi, and
            Kharadi using PostGIS radius distance queries and verified median
            rent benchmarks.
          </p>
        </header>

        <PropertyDiscoveryFeed />

        <details className="rounded-2xl border border-slate-800/80 bg-slate-900/50 p-5">
          <summary className="cursor-pointer text-xs font-semibold uppercase tracking-wider text-slate-400 hover:text-slate-200">
            System &amp; Session Diagnostics
          </summary>
          <div className="mt-5 grid gap-6 lg:grid-cols-2">
            <AuthStatusCard />
            <BackendHealthCard />
          </div>
        </details>
      </div>
    </main>
  );
}
