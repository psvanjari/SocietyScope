package com.societyscope.property.dto;

import com.societyscope.property.entity.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record PropertyDetailDto(

        Long id,
        String propertyTitle,
        PropertyType propertyType,
        RoomConfiguration roomConfiguration,
        Short bhk,
        BigDecimal monthlyRentInr,
        CarpetAreaStatus carpetAreaStatus,
        BigDecimal carpetAreaSqft,
        FurnishingStatus furnishingStatus,
        ListingStatus listingStatus,

        String localityCode,
        String localityName,

        Long societyId,
        String societyName,

        Instant createdAt,

        TenantPreference tenantPreference,
        String description,
        String sourceCode,
        boolean isSampleData,
        List<PropertyAmenityDto> amenities,
        Instant updatedAt,
        Double latitude,
        Double longitude

) {
}