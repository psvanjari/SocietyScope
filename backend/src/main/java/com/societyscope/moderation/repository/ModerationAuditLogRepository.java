package com.societyscope.moderation.repository;

import com.societyscope.moderation.entity.ModerationAuditLog;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ModerationAuditLogRepository
        extends JpaRepository<ModerationAuditLog, Long> {

    @EntityGraph(attributePaths = {"actorUser"})
    Page<ModerationAuditLog> findByPropertyIdOrderByCreatedAtDesc(
            Long propertyId,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {"actorUser"})
    Page<ModerationAuditLog> findBySocietyIdOrderByCreatedAtDesc(
            Long societyId,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {"actorUser"})
    Page<ModerationAuditLog> findByListingReportIdOrderByCreatedAtDesc(
            Long listingReportId,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {"actorUser"})
    Page<ModerationAuditLog> findByNearbyPlaceIdOrderByCreatedAtDesc(
            Long nearbyPlaceId,
            Pageable pageable
    );
}