package com.societyscope.geospatial.dto;

import com.societyscope.geospatial.entity.PlaceVerificationStatus;

import java.time.Instant;

public record NearbyPlaceDto(
        Long id,
        String placeName,
        String placeCategory,
        PlaceVerificationStatus verificationStatus,
        String localityCode,
        String localityName,
        String sourceCode,
        String sourceName,
        String licenceName,
        String attributionText,
        Double latitude,
        Double longitude,
        Double distanceKm,
        Instant createdAt
) {
}
