"use client";

import { useParams } from "next/navigation";
import PropertyDetailView from "@/components/property/PropertyDetailView";

export default function PropertyDetailPage() {
  const params = useParams<{ id: string }>();
  return <PropertyDetailView propertyId={params.id} />;
}
