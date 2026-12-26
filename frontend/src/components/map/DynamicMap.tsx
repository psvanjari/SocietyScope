"use client";

import dynamic from "next/dynamic";
import type { InteractiveMapProps } from "./LeafletMapInner";

const LeafletMapInner = dynamic(() => import("./LeafletMapInner"), {
  ssr: false,
  loading: () => (
    <div className="flex h-80 w-full items-center justify-center rounded-xl border border-slate-800 bg-slate-950 text-xs text-slate-400">
      Loading OpenStreetMap view...
    </div>
  ),
});

export default function DynamicMap(props: InteractiveMapProps) {
  return <LeafletMapInner {...props} />;
}
