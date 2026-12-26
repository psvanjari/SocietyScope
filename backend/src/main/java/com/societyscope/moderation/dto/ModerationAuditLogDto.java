
package com.societyscope.moderation.dto;

import com.societyscope.moderation.entity.ModerationAction;

import java.time.Instant;

public record ModerationAuditLogDto(
        Long id,
        Long actorUserId,
        String actorEmail,
        ModerationAction action,
        String reason,
        String oldStatus,
        String newStatus,
        Long propertyId,
        Long listingReportId,
        Long societyId,
        Long nearbyPlaceId,
        Instant createdAt
) {
}
