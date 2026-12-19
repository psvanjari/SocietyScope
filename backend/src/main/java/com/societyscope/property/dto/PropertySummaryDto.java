package com.societyscope.property.dto;

import com.societyscope.property.entity.*;

import java.math.BigDecimal;
import java.time.Instant;

public record PropertySummaryDto(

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
        Instant createdAt

) {
}