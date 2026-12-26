
package com.societyscope.moderation.service;

import com.societyscope.geospatial.dto.NearbyPlaceDto;
import com.societyscope.geospatial.service.NearbyPlaceService;
import com.societyscope.infrastructure.exception.BusinessValidationException;
import com.societyscope.infrastructure.exception.ConflictException;
import com.societyscope.infrastructure.exception.ResourceNotFoundException;
import com.societyscope.infrastructure.security.AuthenticatedUser;
import com.societyscope.moderation.dto.CreateListingReportRequest;
import com.societyscope.moderation.dto.ListingReportDto;
import com.societyscope.moderation.dto.ModerationAuditLogDto;
import com.societyscope.moderation.entity.ListingReport;
import com.societyscope.moderation.entity.ModerationAction;
import com.societyscope.moderation.entity.ModerationAuditLog;
import com.societyscope.moderation.entity.ReportStatus;
import com.societyscope.moderation.repository.ListingReportRepository;
import com.societyscope.moderation.repository.ModerationAuditLogRepository;
import com.societyscope.property.entity.Property;
import com.societyscope.property.service.PropertyApprovalResult;
import com.societyscope.property.service.PropertyService;
import com.societyscope.society.entity.Society;
import com.societyscope.society.service.SocietyService;
import com.societyscope.user.entity.User;
import com.societyscope.user.entity.UserRole;
import com.societyscope.user.service.UserLookupService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class ModerationService {

    private final PropertyService propertyService;
    private final SocietyService societyService;
    private final ModerationAuditLogRepository auditLogRepository;
    private final UserLookupService userLookupService;
    private final ListingReportRepository listingReportRepository;
    private final NearbyPlaceService nearbyPlaceService;

    public ModerationService(
            PropertyService propertyService,
            SocietyService societyService,
            ModerationAuditLogRepository auditLogRepository,
            UserLookupService userLookupService,
            ListingReportRepository listingReportRepository,
            NearbyPlaceService nearbyPlaceService
    ) {
        this.propertyService = propertyService;
        this.societyService = societyService;
        this.auditLogRepository = auditLogRepository;
        this.userLookupService = userLookupService;
        this.listingReportRepository = listingReportRepository;
        this.nearbyPlaceService = nearbyPlaceService;
    }

    // ---------------------------------------------------------
    // Property moderation
    // ---------------------------------------------------------

    @Transactional
    public Property approveProperty(
            Long propertyId,
            Double latitude,
            Double longitude,
            String reason,
            AuthenticatedUser authenticatedUser
    ) {
        User reviewer = requireModerator(authenticatedUser);

        PropertyApprovalResult result =
                propertyService.approvePropertyForModeration(
                        propertyId, reviewer, latitude, longitude
                );

        Property property = result.property();

        auditLogRepository.save(
                ModerationAuditLog.forProperty(
                        reviewer,
                        property,
                        ModerationAction.APPROVE_PROPERTY,
                        reason,
                        result.oldStatus().name(),
                        property.getListingStatus().name()
                )
        );

        return property;
    }

    @Transactional
    public Property rejectProperty(
            Long propertyId,
            String reason,
            AuthenticatedUser authenticatedUser
    ) {
        User reviewer = requireModerator(authenticatedUser);
        PropertyApprovalResult result =
                propertyService.rejectPropertyForModeration(propertyId, reviewer);
        Property property = result.property();

        auditLogRepository.save(
                ModerationAuditLog.forProperty(
                        reviewer,
                        property,
                        ModerationAction.REJECT_PROPERTY,
                        reason,
                        result.oldStatus().name(),
                        property.getListingStatus().name()
                )
        );

        return property;
    }

    @Transactional
    public Property archiveProperty(
            Long propertyId,
            String reason,
            AuthenticatedUser authenticatedUser
    ) {
        User reviewer = requireModerator(authenticatedUser);
        PropertyApprovalResult result =
                propertyService.archivePropertyForModeration(propertyId);
        Property property = result.property();

        auditLogRepository.save(
                ModerationAuditLog.forProperty(
                        reviewer,
                        property,
                        ModerationAction.ARCHIVE_PROPERTY,
                        reason,
                        result.oldStatus().name(),
                        property.getListingStatus().name()
                )
        );

        return property;
    }

    // ---------------------------------------------------------
    // Society moderation
    // ---------------------------------------------------------

    @Transactional
    public Society verifySociety(
            Long societyId,
            String reason,
            AuthenticatedUser authenticatedUser
    ) {
        User reviewer = requireModerator(authenticatedUser);
        var result = societyService.verifySocietyForModeration(societyId);
        Society society = result.society();

        auditLogRepository.save(
                ModerationAuditLog.forSociety(
                        reviewer,
                        society,
                        ModerationAction.VERIFY_SOCIETY,
                        reason,
                        result.oldStatus().name(),
                        society.getVerificationStatus().name()
                )
        );

        return society;
    }

    @Transactional
    public Society rejectSociety(
            Long societyId,
            String reason,
            AuthenticatedUser authenticatedUser
    ) {
        User reviewer = requireModerator(authenticatedUser);
        var result = societyService.rejectSocietyForModeration(societyId);
        Society society = result.society();

        auditLogRepository.save(
                ModerationAuditLog.forSociety(
                        reviewer,
                        society,
                        ModerationAction.REJECT_SOCIETY,
                        reason,
                        result.oldStatus().name(),
                        society.getVerificationStatus().name()
                )
        );

        return society;
    }

    // ---------------------------------------------------------
    // Nearby place moderation
    // ---------------------------------------------------------

    @Transactional
    public NearbyPlaceDto verifyNearbyPlace(
            Long placeId,
            String reason,
            AuthenticatedUser authenticatedUser
    ) {
        User reviewer = requireModerator(authenticatedUser);
        var result = nearbyPlaceService.verifyNearbyPlaceForModeration(placeId);

        auditLogRepository.save(
                ModerationAuditLog.forNearbyPlace(
                        reviewer,
                        result.place().id(),
                        ModerationAction.VERIFY_NEARBY_PLACE,
                        reason,
                        result.oldStatus().name(),
                        result.newStatus().name()
                )
        );

        return result.place();
    }

    @Transactional
    public NearbyPlaceDto rejectNearbyPlace(
            Long placeId,
            String reason,
            AuthenticatedUser authenticatedUser
    ) {
        User reviewer = requireModerator(authenticatedUser);
        var result = nearbyPlaceService.rejectNearbyPlaceForModeration(placeId);

        auditLogRepository.save(
                ModerationAuditLog.forNearbyPlace(
                        reviewer,
                        result.place().id(),
                        ModerationAction.REJECT_NEARBY_PLACE,
                        reason,
                        result.oldStatus().name(),
                        result.newStatus().name()
                )
        );

        return result.place();
    }

    // ---------------------------------------------------------
    // Authorization
    // ---------------------------------------------------------

    private User requireModerator(AuthenticatedUser authenticatedUser) {
        if (authenticatedUser == null) {
            throw new BusinessValidationException(
                    "An authenticated moderator or administrator is required."
            );
        }

        UserRole role = authenticatedUser.role();

        if (role != UserRole.MODERATOR && role != UserRole.ADMIN) {
            throw new AccessDeniedException(
                    "Only moderators and administrators can perform moderation actions."
            );
        }

        return userLookupService.requireActiveUserById(
                authenticatedUser.userId()
        );
    }

    @Transactional
    public ListingReport createListingReport(
            Long propertyId,
            CreateListingReportRequest request,
            AuthenticatedUser authenticatedUser
    ) {
        if (authenticatedUser == null) {
            throw new BusinessValidationException(
                    "Authentication is required to report a property."
            );
        }

        User reporter = userLookupService.requireActiveUserById(
                authenticatedUser.userId()
        );

        Property property =
                propertyService.requireApprovedPropertyForReporting(propertyId);

        boolean duplicate = listingReportRepository
                .existsByPropertyIdAndReporterUserIdAndReportStatusIn(
                        propertyId,
                        reporter.getId(),
                        List.of(ReportStatus.OPEN, ReportStatus.UNDER_REVIEW)
                );

        if (duplicate) {
            throw new ConflictException(
                    "You already have an active report for this property."
            );
        }

        ListingReport report = new ListingReport(
                property,
                reporter,
                request.reportReason(),
                request.description()
        );

        return listingReportRepository.save(report);
    }

    @Transactional
    public ListingReport startReportReview(
            Long reportId,
            String reason,
            AuthenticatedUser authenticatedUser
    ) {
        User reviewer = requireModerator(authenticatedUser);
        ListingReport report = requireReport(reportId);

        ReportStatus oldStatus = report.getReportStatus();

        report.markUnderReview(reviewer);
        listingReportRepository.save(report);

        auditLogRepository.save(
                ModerationAuditLog.forListingReport(
                        reviewer,
                        report,
                        ModerationAction.START_REPORT_REVIEW,
                        reason,
                        oldStatus.name(),
                        report.getReportStatus().name()
                )
        );

        return report;
    }

    @Transactional
    public ListingReport resolveReport(
            Long reportId,
            String reason,
            AuthenticatedUser authenticatedUser
    ) {
        return transitionReport(
                reportId,
                reason,
                authenticatedUser,
                ReportStatus.RESOLVED,
                ModerationAction.RESOLVE_REPORT
        );
    }

    @Transactional
    public ListingReport rejectReport(
            Long reportId,
            String reason,
            AuthenticatedUser authenticatedUser
    ) {
        return transitionReport(
                reportId,
                reason,
                authenticatedUser,
                ReportStatus.REJECTED,
                ModerationAction.REJECT_REPORT
        );
    }

    @Transactional
    public ListingReport closeReport(
            Long reportId,
            String reason,
            AuthenticatedUser authenticatedUser
    ) {
        return transitionReport(
                reportId,
                reason,
                authenticatedUser,
                ReportStatus.CLOSED,
                ModerationAction.CLOSE_REPORT
        );
    }

    private ListingReport transitionReport(
            Long reportId,
            String reason,
            AuthenticatedUser authenticatedUser,
            ReportStatus targetStatus,
            ModerationAction action
    ) {
        User reviewer = requireModerator(authenticatedUser);
        ListingReport report = requireReport(reportId);

        ReportStatus oldStatus = report.getReportStatus();

        switch (targetStatus) {
            case RESOLVED -> report.resolve(reviewer);
            case REJECTED -> report.reject(reviewer);
            case CLOSED -> report.close(reviewer);
            default -> throw new BusinessValidationException(
                    "Unsupported report transition."
            );
        }

        listingReportRepository.save(report);

        auditLogRepository.save(
                ModerationAuditLog.forListingReport(
                        reviewer,
                        report,
                        action,
                        reason,
                        oldStatus.name(),
                        report.getReportStatus().name()
                )
        );

        return report;
    }

    private ListingReport requireReport(Long reportId) {
        if (reportId == null) {
            throw new BusinessValidationException(
                    "Report ID is required."
            );
        }

        return listingReportRepository.findDetailedById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Listing report not found with ID: " + reportId
                ));
    }

    public Page<ListingReportDto> listReports(
            ReportStatus status,
            int page,
            int size,
            AuthenticatedUser authenticatedUser
    ) {
        requireModerator(authenticatedUser);

        Pageable pageable = buildPageable(page, size);

        Page<ListingReport> reports = status == null
                ? listingReportRepository.findAllBy(pageable)
                : listingReportRepository.findByReportStatus(status, pageable);

        return reports.map(this::toListingReportDto);
    }

    public Page<ModerationAuditLogDto> getPropertyAuditHistory(
            Long propertyId,
            int page,
            int size,
            AuthenticatedUser authenticatedUser
    ) {
        requireModerator(authenticatedUser);

        return auditLogRepository
                .findByPropertyIdOrderByCreatedAtDesc(
                        propertyId, buildPageable(page, size)
                )
                .map(this::toAuditLogDto);
    }

    public Page<ModerationAuditLogDto> getSocietyAuditHistory(
            Long societyId,
            int page,
            int size,
            AuthenticatedUser authenticatedUser
    ) {
        requireModerator(authenticatedUser);

        return auditLogRepository
                .findBySocietyIdOrderByCreatedAtDesc(
                        societyId, buildPageable(page, size)
                )
                .map(this::toAuditLogDto);
    }

    public Page<ModerationAuditLogDto> getReportAuditHistory(
            Long reportId,
            int page,
            int size,
            AuthenticatedUser authenticatedUser
    ) {
        requireModerator(authenticatedUser);

        return auditLogRepository
                .findByListingReportIdOrderByCreatedAtDesc(
                        reportId, buildPageable(page, size)
                )
                .map(this::toAuditLogDto);
    }

    public Page<ModerationAuditLogDto> getNearbyPlaceAuditHistory(
            Long placeId,
            int page,
            int size,
            AuthenticatedUser authenticatedUser
    ) {
        requireModerator(authenticatedUser);

        return auditLogRepository
                .findByNearbyPlaceIdOrderByCreatedAtDesc(
                        placeId, buildPageable(page, size)
                )
                .map(this::toAuditLogDto);
    }

    private ListingReportDto toListingReportDto(ListingReport report) {
        return new ListingReportDto(
                report.getId(),
                report.getProperty().getId(),
                report.getProperty().getPropertyTitle(),
                report.getReporterUser().getId(),
                report.getReportReason(),
                report.getDescription(),
                report.getReportStatus(),
                report.getReviewedByUser() != null
                        ? report.getReviewedByUser().getId()
                        : null,
                report.getReviewedAt(),
                report.getCreatedAt(),
                report.getUpdatedAt()
        );
    }

    private ModerationAuditLogDto toAuditLogDto(ModerationAuditLog log) {
        return new ModerationAuditLogDto(
                log.getId(),
                log.getActorUser().getId(),
                log.getActorUser().getEmailNormalized(),
                log.getAction(),
                log.getReason(),
                log.getOldStatus(),
                log.getNewStatus(),
                log.getProperty() != null ? log.getProperty().getId() : null,
                log.getListingReport() != null
                        ? log.getListingReport().getId()
                        : null,
                log.getSociety() != null ? log.getSociety().getId() : null,
                log.getNearbyPlaceId(),
                log.getCreatedAt()
        );
    }

    private Pageable buildPageable(int page, int size) {
        if (page < 0) {
            throw new BusinessValidationException(
                    "Page number cannot be negative."
            );
        }

        if (size < 1 || size > 50) {
            throw new BusinessValidationException(
                    "Page size must be between 1 and 50."
            );
        }

        return PageRequest.of(
                page,
                size,
                Sort.by(Sort.Direction.DESC, "createdAt")
        );
    }
}
