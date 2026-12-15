
import BackendHealthCard from "@/components/BackendHealthCard";

export default function Home() {
  return (
    <main className="min-h-screen bg-slate-950 px-6 py-16 text-slate-100">
      <div className="mx-auto max-w-5xl">

        {/* Project Header */}
        <header className="mb-12">
          <p className="text-sm font-medium uppercase tracking-[0.2em] text-indigo-400">
            Geospatial Rental Discovery
          </p>

          <h1 className="mt-4 text-4xl font-bold tracking-tight sm:text-5xl">
            SocietyScope
          </h1>

          <p className="mt-4 max-w-2xl text-slate-400">
            Building a smarter housing and rental discovery
            platform for the Pune Metropolitan Region.
          </p>

          <p className="mt-3 text-sm text-slate-500">
            Initial localities: Baner · Wakad · Hinjawadi · Kharadi
          </p>
        </header>

        {/* Backend Integration Section */}
        <section>
          <div className="mb-5">
            <h2 className="text-lg font-semibold">
              Foundation Status
            </h2>

            <p className="mt-1 text-sm text-slate-400">
              Phase 1 — Backend and frontend integration
            </p>
          </div>

          <BackendHealthCard />
        </section>

        {/* Project Footer */}
        <footer className="mt-16 border-t border-slate-800 pt-6 text-sm text-slate-500">
          SocietyScope · Phase 1 diagnostic check
        </footer>

      </div>
    </main>
  );
}
