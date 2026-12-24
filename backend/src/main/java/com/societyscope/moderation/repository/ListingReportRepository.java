package com.societyscope.moderation.repository;

import com.societyscope.moderation.entity.ListingReport;
import com.societyscope.moderation.entity.ReportStatus;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.Optional;

public interface ListingReportRepository
        extends JpaRepository<ListingReport, Long> {

    @EntityGraph(attributePaths = {
            "property",
            "reporterUser",
            "reviewedByUser"
    })
    Page<ListingReport> findByReportStatus(
            ReportStatus status,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {
            "property",
            "reporterUser",
            "reviewedByUser"
    })
    Page<ListingReport> findAllBy(Pageable pageable);

    @EntityGraph(attributePaths = {
            "property",
            "reporterUser",
            "reviewedByUser"
    })
    Optional<ListingReport> findDetailedById(Long id);

    boolean existsByPropertyIdAndReporterUserIdAndReportStatusIn(
            Long propertyId,
            Long reporterUserId,
            Collection<ReportStatus> statuses
    );
}