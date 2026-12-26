"use client";

import L from "leaflet";
import { useEffect, useRef } from "react";

export type MapMarkerVariant = "property" | "place" | "target";

export interface MapMarker {
  id: string;
  latitude: number;
  longitude: number;
  title: string;
  subtitle?: string;
  badgeText?: string;
  href?: string;
  variant: MapMarkerVariant;
}

export interface MapRadiusCircle {
  latitude: number;
  longitude: number;
  radiusKm: number;
}

export interface InteractiveMapProps {
  center: [number, number];
  zoom?: number;
  heightClass?: string;
  markers?: MapMarker[];
  radiusCircle?: MapRadiusCircle | null;
  interactivePick?: boolean;
  onPickCoordinates?: (latitude: number, longitude: number) => void;
  fitBoundsToContent?: boolean;
}

const VARIANT_COLORS: Record<
  MapMarkerVariant,
  { stroke: string; fill: string; radius: number }
> = {
  property: { stroke: "#4f46e5", fill: "#10b981", radius: 8 },
  place: { stroke: "#f59e0b", fill: "#fbbf24", radius: 7 },
  target: { stroke: "#38bdf8", fill: "#0284c7", radius: 9 },
};

function buildSafePopupContent(marker: MapMarker): HTMLElement {
  const wrapper = document.createElement("div");
  wrapper.style.minWidth = "160px";
  wrapper.style.color = "#0f172a";

  if (marker.badgeText) {
    const badge = document.createElement("div");
    badge.textContent = marker.badgeText;
    badge.style.fontSize = "11px";
    badge.style.fontWeight = "700";
    badge.style.color = "#059669";
    badge.style.marginBottom = "2px";
    wrapper.appendChild(badge);
  }

  const title = document.createElement("div");
  title.textContent = marker.title;
  title.style.fontSize = "13px";
  title.style.fontWeight = "600";
  wrapper.appendChild(title);

  if (marker.subtitle) {
    const subtitle = document.createElement("div");
    subtitle.textContent = marker.subtitle;
    subtitle.style.fontSize = "11px";
    subtitle.style.color = "#475569";
    subtitle.style.marginTop = "2px";
    wrapper.appendChild(subtitle);
  }

  if (marker.href) {
    const link = document.createElement("a");
    link.href = marker.href;
    link.textContent = "View property →";
    link.style.display = "inline-block";
    link.style.marginTop = "6px";
    link.style.fontSize = "11px";
    link.style.fontWeight = "600";
    link.style.color = "#4f46e5";
    wrapper.appendChild(link);
  }

  return wrapper;
}

export default function LeafletMapInner({
  center,
  zoom = 13,
  heightClass = "h-80",
  markers = [],
  radiusCircle = null,
  interactivePick = false,
  onPickCoordinates,
  fitBoundsToContent = true,
}: InteractiveMapProps) {
  const containerRef = useRef<HTMLDivElement | null>(null);
  const mapRef = useRef<L.Map | null>(null);
  const layerGroupRef = useRef<L.LayerGroup | null>(null);
  const pickCallbackRef = useRef(onPickCoordinates);
  const interactivePickRef = useRef(interactivePick);

  useEffect(() => {
    pickCallbackRef.current = onPickCoordinates;
    interactivePickRef.current = interactivePick;
  }, [onPickCoordinates, interactivePick]);

  useEffect(() => {
    if (!containerRef.current || mapRef.current) {
      return;
    }

    const map = L.map(containerRef.current, {
      center,
      zoom,
      scrollWheelZoom: true,
    });

    L.tileLayer("https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png", {
      attribution:
        '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors',
      maxZoom: 19,
    }).addTo(map);

    const layerGroup = L.layerGroup().addTo(map);

    map.on("click", (event: L.LeafletMouseEvent) => {
      if (interactivePickRef.current && pickCallbackRef.current) {
        const pickedLat = Number(event.latlng.lat.toFixed(5));
        const pickedLng = Number(event.latlng.lng.toFixed(5));
        pickCallbackRef.current(pickedLat, pickedLng);
      }
    });

    mapRef.current = map;
    layerGroupRef.current = layerGroup;

    return () => {
      map.remove();
      mapRef.current = null;
      layerGroupRef.current = null;
    };
    // Initialize map once; subsequent data updates happen in the layer effect
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  useEffect(() => {
    const map = mapRef.current;
    const layerGroup = layerGroupRef.current;
    if (!map || !layerGroup) {
      return;
    }

    layerGroup.clearLayers();
    const boundsPoints: L.LatLngExpression[] = [];

    if (
      radiusCircle &&
      Number.isFinite(radiusCircle.latitude) &&
      Number.isFinite(radiusCircle.longitude) &&
      radiusCircle.radiusKm > 0
    ) {
      const circle = L.circle(
        [radiusCircle.latitude, radiusCircle.longitude],
        {
          radius: radiusCircle.radiusKm * 1000,
          color: "#38bdf8",
          weight: 2,
          fillColor: "#0284c7",
          fillOpacity: 0.1,
        }
      );
      circle.addTo(layerGroup);
      boundsPoints.push([radiusCircle.latitude, radiusCircle.longitude]);
    }

    for (const marker of markers) {
      if (
        !Number.isFinite(marker.latitude) ||
        !Number.isFinite(marker.longitude)
      ) {
        continue;
      }

      const style = VARIANT_COLORS[marker.variant];
      const circleMarker = L.circleMarker(
        [marker.latitude, marker.longitude],
        {
          radius: style.radius,
          color: "#ffffff",
          weight: 2,
          fillColor: style.fill,
          fillOpacity: 0.95,
        }
      );

      circleMarker.bindPopup(buildSafePopupContent(marker));
      circleMarker.addTo(layerGroup);
      boundsPoints.push([marker.latitude, marker.longitude]);
    }

    if (fitBoundsToContent && boundsPoints.length > 1) {
      map.fitBounds(L.latLngBounds(boundsPoints), {
        padding: [36, 36],
        maxZoom: 15,
      });
    } else if (boundsPoints.length === 1) {
      map.setView(boundsPoints[0], zoom);
    } else {
      map.setView(center, zoom);
    }
  }, [center, zoom, markers, radiusCircle, fitBoundsToContent]);

  return (
    <div
      ref={containerRef}
      className={`w-full overflow-hidden rounded-xl border border-slate-700 bg-slate-950 ${heightClass} ${
        interactivePick ? "cursor-crosshair" : ""
      }`}
    />
  );
}
