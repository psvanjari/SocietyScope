package com.societyscope.geospatial.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateNearbyPlaceRequest(

        @NotBlank(message = "placeName is required")
        @Size(max = 200, message = "placeName cannot exceed 200 characters")
        String placeName,

        @NotBlank(message = "placeCategory is required")
        @Size(max = 50, message = "placeCategory cannot exceed 50 characters")
        String placeCategory,

        @NotBlank(message = "sourceCode is required")
        @Size(max = 50, message = "sourceCode cannot exceed 50 characters")
        String sourceCode,

        @Size(max = 50, message = "localityCode cannot exceed 50 characters")
        String localityCode,

        @Size(max = 50, message = "externalFeatureType cannot exceed 50 characters")
        String externalFeatureType,

        @Size(max = 255, message = "externalId cannot exceed 255 characters")
        String externalId,

        @NotNull(message = "latitude is required")
        Double latitude,

        @NotNull(message = "longitude is required")
        Double longitude
) {
}
