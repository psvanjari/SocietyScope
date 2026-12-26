package com.societyscope.bookmark.dto;

import com.societyscope.society.entity.VerificationStatus;

import java.time.Instant;

public record SavedSocietyDto(
        Long id,
        Long societyId,
        String societyName,
        String localityCode,
        String localityName,
        VerificationStatus verificationStatus,
        String note,
        Instant createdAt
) {
}
