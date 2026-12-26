import BackendHealthCard from "@/components/BackendHealthCard";
import AuthStatusCard from "@/components/auth/AuthStatusCard";

export default function Home() {
  return (
    <main className="px-6 py-12 text-slate-100">
      <div className="mx-auto max-w-6xl space-y-10">
        <header className="space-y-4">
          <p className="text-xs font-semibold uppercase tracking-[0.2em] text-indigo-400">
            Geospatial Rental Discovery · Phase 8
          </p>

          <h1 className="text-4xl font-bold tracking-tight sm:text-5xl">
            SocietyScope
          </h1>

          <p className="max-w-2xl text-slate-400">
            Geospatial housing and rental intelligence for the Pune Metropolitan
            Region — built on verified listings, PostGIS spatial search, and
            transparent pricing analytics.
          </p>

          <div className="flex flex-wrap gap-2 pt-1 text-xs text-slate-300">
            {["Baner", "Wakad", "Hinjawadi", "Kharadi"].map((locality) => (
              <span
                key={locality}
                className="rounded-full border border-slate-800 bg-slate-900 px-3 py-1"
              >
                {locality}
              </span>
            ))}
          </div>
        </header>

        <section className="grid gap-6 lg:grid-cols-2">
          <AuthStatusCard />
          <BackendHealthCard />
        </section>
      </div>
    </main>
  );
}
