package com.societyscope.bookmark.dto;

import com.societyscope.property.entity.ListingStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record SavedPropertyDto(
        Long id,
        Long propertyId,
        String propertyTitle,
        ListingStatus listingStatus,
        BigDecimal monthlyRentInr,
        String localityCode,
        String localityName,
        Long societyId,
        String societyName,
        String note,
        Instant createdAt
) {
}
