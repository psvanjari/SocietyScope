
package com.societyscope.society.dto;

import com.societyscope.society.entity.VerificationStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record SocietyDto(
        Long id,
        String societyName,
        VerificationStatus verificationStatus,
        BigDecimal coordinateAccuracyM,
        String localityCode,
        String localityName,
        String jurisdictionCode,
        String regionCode,
        Instant createdAt,
        Instant updatedAt,
        Double latitude,
        Double longitude
) {
}
