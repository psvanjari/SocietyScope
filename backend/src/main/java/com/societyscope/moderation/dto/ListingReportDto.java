
package com.societyscope.moderation.dto;

import com.societyscope.moderation.entity.ReportReason;
import com.societyscope.moderation.entity.ReportStatus;

import java.time.Instant;

public record ListingReportDto(
        Long id,
        Long propertyId,
        String propertyTitle,
        Long reporterUserId,
        ReportReason reportReason,
        String description,
        ReportStatus reportStatus,
        Long reviewedByUserId,
        Instant reviewedAt,
        Instant createdAt,
        Instant updatedAt
) {
}
