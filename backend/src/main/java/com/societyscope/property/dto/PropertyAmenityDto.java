package com.societyscope.property.dto;

import com.societyscope.property.entity.AmenityVerificationStatus;

public record PropertyAmenityDto(
        String amenityCode,
        String amenityName,
        AmenityVerificationStatus verificationStatus
) {
}