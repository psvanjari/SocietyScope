package com.societyscope.search.dto;

import com.societyscope.property.entity.CarpetAreaStatus;
import com.societyscope.property.entity.FurnishingStatus;
import com.societyscope.property.entity.ListingStatus;
import com.societyscope.property.entity.PropertyType;
import com.societyscope.property.entity.RoomConfiguration;
import com.societyscope.property.entity.TenantPreference;

import java.math.BigDecimal;
import java.time.Instant;

public record PropertySearchResultDto(
        Long id,
        String propertyTitle,
        PropertyType propertyType,
        RoomConfiguration roomConfiguration,
        Short bhk,
        BigDecimal monthlyRentInr,
        CarpetAreaStatus carpetAreaStatus,
        BigDecimal carpetAreaSqft,
        FurnishingStatus furnishingStatus,
        TenantPreference tenantPreference,
        ListingStatus listingStatus,
        String localityCode,
        String localityName,
        Long societyId,
        String societyName,
        Double latitude,
        Double longitude,
        Double distanceKm,
        Instant createdAt
) {
}
