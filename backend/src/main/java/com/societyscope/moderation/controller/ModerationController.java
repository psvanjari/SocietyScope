
package com.societyscope.moderation.controller;

import com.societyscope.analytics.dto.PriceRecordDto;
import com.societyscope.analytics.entity.PriceVerificationStatus;
import com.societyscope.analytics.service.PriceAnalyticsService;
import com.societyscope.geospatial.dto.NearbyPlaceDto;
import com.societyscope.geospatial.entity.PlaceVerificationStatus;
import com.societyscope.geospatial.service.NearbyPlaceService;
import com.societyscope.infrastructure.security.AuthenticatedUser;
import com.societyscope.infrastructure.web.PageResponse;
import com.societyscope.moderation.dto.ApprovePropertyRequest;
import com.societyscope.moderation.dto.CreateListingReportRequest;
import com.societyscope.moderation.dto.ListingReportDto;
import com.societyscope.moderation.dto.ModerationAuditLogDto;
import com.societyscope.moderation.dto.ModerationDecisionRequest;
import com.societyscope.moderation.dto.OptionalReasonRequest;
import com.societyscope.moderation.entity.ListingReport;
import com.societyscope.moderation.entity.ReportStatus;
import com.societyscope.moderation.service.ModerationService;
import com.societyscope.property.dto.PropertyDetailDto;
import com.societyscope.property.dto.PropertySummaryDto;
import com.societyscope.property.entity.ListingStatus;
import com.societyscope.property.service.PropertyService;
import com.societyscope.society.dto.SocietyDto;
import com.societyscope.society.entity.VerificationStatus;
import com.societyscope.society.service.SocietyService;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@RestController
@RequestMapping("/api/v1")
public class ModerationController {

    private final ModerationService moderationService;
    private final PropertyService propertyService;
    private final SocietyService societyService;
    private final NearbyPlaceService nearbyPlaceService;
    private final PriceAnalyticsService priceAnalyticsService;

    public ModerationController(
            ModerationService moderationService,
            PropertyService propertyService,
            SocietyService societyService,
            NearbyPlaceService nearbyPlaceService,
            PriceAnalyticsService priceAnalyticsService
    ) {
        this.moderationService = moderationService;
        this.propertyService = propertyService;
        this.societyService = societyService;
        this.nearbyPlaceService = nearbyPlaceService;
        this.priceAnalyticsService = priceAnalyticsService;
    }

    // ---------------------------------------------------------
    // Property moderation
    // ---------------------------------------------------------

    @GetMapping("/moderation/properties")
    @PreAuthorize("hasAnyRole('MODERATOR', 'ADMIN')")
    public ResponseEntity<PageResponse<PropertySummaryDto>> listPropertiesForModeration(
            @RequestParam(defaultValue = "PENDING_REVIEW") ListingStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "ASC") String sortDir
    ) {
        return ResponseEntity.ok(
                propertyService.listPropertiesByStatus(
                        status, page, size, sortBy, sortDir
                )
        );
    }

    @PostMapping("/moderation/properties/{id}/approve")
    @PreAuthorize("hasAnyRole('MODERATOR', 'ADMIN')")
    public ResponseEntity<PropertyDetailDto> approveProperty(
            @PathVariable Long id,
            @Valid @RequestBody ApprovePropertyRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        moderationService.approveProperty(
                id,
                request.latitude(),
                request.longitude(),
                request.reason(),
                currentUser
        );

        return ResponseEntity.ok(
                propertyService.getPropertyById(id, currentUser)
        );
    }

    @PostMapping("/moderation/properties/{id}/reject")
    @PreAuthorize("hasAnyRole('MODERATOR', 'ADMIN')")
    public ResponseEntity<PropertyDetailDto> rejectProperty(
            @PathVariable Long id,
            @Valid @RequestBody ModerationDecisionRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        moderationService.rejectProperty(
                id, request.reason(), currentUser
        );

        return ResponseEntity.ok(
                propertyService.getPropertyById(id, currentUser)
        );
    }

    @PostMapping("/moderation/properties/{id}/archive")
    @PreAuthorize("hasAnyRole('MODERATOR', 'ADMIN')")
    public ResponseEntity<PropertyDetailDto> archiveProperty(
            @PathVariable Long id,
            @Valid @RequestBody ModerationDecisionRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        moderationService.archiveProperty(
                id, request.reason(), currentUser
        );

        return ResponseEntity.ok(
                propertyService.getPropertyById(id, currentUser)
        );
    }

    // ---------------------------------------------------------
    // Society moderation
    // ---------------------------------------------------------

    @GetMapping("/moderation/societies")
    @PreAuthorize("hasAnyRole('MODERATOR', 'ADMIN')")
    public ResponseEntity<PageResponse<SocietyDto>> listSocietiesForModeration(
            @RequestParam(defaultValue = "PENDING") VerificationStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "ASC") String sortDir
    ) {
        return ResponseEntity.ok(
                societyService.listSocietiesByStatus(
                        status, page, size, sortBy, sortDir
                )
        );
    }

    @PostMapping("/moderation/societies/{id}/verify")
    @PreAuthorize("hasAnyRole('MODERATOR', 'ADMIN')")
    public ResponseEntity<SocietyDto> verifySociety(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) OptionalReasonRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        String reason = request == null ? null : request.reason();
        moderationService.verifySociety(
                id, reason, currentUser
        );

        return ResponseEntity.ok(
                societyService.getSocietyById(id)
        );
    }

    @PostMapping("/moderation/societies/{id}/reject")
    @PreAuthorize("hasAnyRole('MODERATOR', 'ADMIN')")
    public ResponseEntity<SocietyDto> rejectSociety(
            @PathVariable Long id,
            @Valid @RequestBody ModerationDecisionRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        moderationService.rejectSociety(
                id, request.reason(), currentUser
        );

        return ResponseEntity.ok(
                societyService.getSocietyById(id)
        );
    }

    // ---------------------------------------------------------
    // Nearby place moderation
    // ---------------------------------------------------------

    @GetMapping("/moderation/nearby-places")
    @PreAuthorize("hasAnyRole('MODERATOR', 'ADMIN')")
    public ResponseEntity<PageResponse<NearbyPlaceDto>> listNearbyPlacesForModeration(
            @RequestParam(defaultValue = "PENDING") PlaceVerificationStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(
                nearbyPlaceService.listByStatus(status, page, size)
        );
    }

    @PostMapping("/moderation/nearby-places/{id}/verify")
    @PreAuthorize("hasAnyRole('MODERATOR', 'ADMIN')")
    public ResponseEntity<NearbyPlaceDto> verifyNearbyPlace(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) OptionalReasonRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        String reason = request == null ? null : request.reason();
        return ResponseEntity.ok(
                moderationService.verifyNearbyPlace(id, reason, currentUser)
        );
    }

    @PostMapping("/moderation/nearby-places/{id}/reject")
    @PreAuthorize("hasAnyRole('MODERATOR', 'ADMIN')")
    public ResponseEntity<NearbyPlaceDto> rejectNearbyPlace(
            @PathVariable Long id,
            @Valid @RequestBody ModerationDecisionRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(
                moderationService.rejectNearbyPlace(id, request.reason(), currentUser)
        );
    }

    // ---------------------------------------------------------
    // Price record moderation
    // ---------------------------------------------------------

    @GetMapping("/moderation/price-records")
    @PreAuthorize("hasAnyRole('MODERATOR', 'ADMIN')")
    public ResponseEntity<PageResponse<PriceRecordDto>> listPriceRecords(
            @RequestParam(defaultValue = "PENDING") PriceVerificationStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(
                priceAnalyticsService.listPriceRecordsForModeration(status, page, size)
        );
    }

    @PostMapping("/moderation/price-records/{id}/verify")
    @PreAuthorize("hasAnyRole('MODERATOR', 'ADMIN')")
    public ResponseEntity<PriceRecordDto> verifyPriceRecord(@PathVariable Long id) {
        return ResponseEntity.ok(priceAnalyticsService.verifyPriceRecord(id));
    }

    @PostMapping("/moderation/price-records/{id}/reject")
    @PreAuthorize("hasAnyRole('MODERATOR', 'ADMIN')")
    public ResponseEntity<PriceRecordDto> rejectPriceRecord(@PathVariable Long id) {
        return ResponseEntity.ok(priceAnalyticsService.rejectPriceRecord(id));
    }

    // ---------------------------------------------------------
    // Listing reports
    // ---------------------------------------------------------

    @PostMapping("/properties/{id}/reports")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ListingReportDto> createListingReport(
            @PathVariable Long id,
            @Valid @RequestBody CreateListingReportRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        ListingReport report = moderationService.createListingReport(
                id, request, currentUser
        );

        URI location = URI.create(
                "/api/v1/moderation/reports/" + report.getId()
        );

        return ResponseEntity
                .created(location)
                .body(toListingReportDto(report));
    }

    @GetMapping("/moderation/reports")
    @PreAuthorize("hasAnyRole('MODERATOR', 'ADMIN')")
    public ResponseEntity<PageResponse<ListingReportDto>> listReports(
            @RequestParam(required = false) ReportStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(
                PageResponse.from(
                        moderationService.listReports(
                                status, page, size, currentUser
                        )
                )
        );
    }

    @PostMapping("/moderation/reports/{id}/review")
    @PreAuthorize("hasAnyRole('MODERATOR', 'ADMIN')")
    public ResponseEntity<ListingReportDto> startReportReview(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) OptionalReasonRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        String reason = request == null ? null : request.reason();
        ListingReport report = moderationService.startReportReview(
                id, reason, currentUser
        );

        return ResponseEntity.ok(toListingReportDto(report));
    }

    @PostMapping("/moderation/reports/{id}/resolve")
    @PreAuthorize("hasAnyRole('MODERATOR', 'ADMIN')")
    public ResponseEntity<ListingReportDto> resolveReport(
            @PathVariable Long id,
            @Valid @RequestBody ModerationDecisionRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        ListingReport report = moderationService.resolveReport(
                id, request.reason(), currentUser
        );

        return ResponseEntity.ok(toListingReportDto(report));
    }

    @PostMapping("/moderation/reports/{id}/reject")
    @PreAuthorize("hasAnyRole('MODERATOR', 'ADMIN')")
    public ResponseEntity<ListingReportDto> rejectReport(
            @PathVariable Long id,
            @Valid @RequestBody ModerationDecisionRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        ListingReport report = moderationService.rejectReport(
                id, request.reason(), currentUser
        );

        return ResponseEntity.ok(toListingReportDto(report));
    }

    @PostMapping("/moderation/reports/{id}/close")
    @PreAuthorize("hasAnyRole('MODERATOR', 'ADMIN')")
    public ResponseEntity<ListingReportDto> closeReport(
            @PathVariable Long id,
            @Valid @RequestBody ModerationDecisionRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        ListingReport report = moderationService.closeReport(
                id, request.reason(), currentUser
        );

        return ResponseEntity.ok(toListingReportDto(report));
    }

    // ---------------------------------------------------------
    // Audit history
    // ---------------------------------------------------------

    @GetMapping("/moderation/properties/{id}/audit")
    @PreAuthorize("hasAnyRole('MODERATOR', 'ADMIN')")
    public ResponseEntity<PageResponse<ModerationAuditLogDto>>
    getPropertyAuditHistory(
            @PathVariable Long id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(
                PageResponse.from(
                        moderationService.getPropertyAuditHistory(
                                id, page, size, currentUser
                        )
                )
        );
    }

    @GetMapping("/moderation/societies/{id}/audit")
    @PreAuthorize("hasAnyRole('MODERATOR', 'ADMIN')")
    public ResponseEntity<PageResponse<ModerationAuditLogDto>>
    getSocietyAuditHistory(
            @PathVariable Long id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(
                PageResponse.from(
                        moderationService.getSocietyAuditHistory(
                                id, page, size, currentUser
                        )
                )
        );
    }

    @GetMapping("/moderation/reports/{id}/audit")
    @PreAuthorize("hasAnyRole('MODERATOR', 'ADMIN')")
    public ResponseEntity<PageResponse<ModerationAuditLogDto>>
    getReportAuditHistory(
            @PathVariable Long id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(
                PageResponse.from(
                        moderationService.getReportAuditHistory(
                                id, page, size, currentUser
                        )
                )
        );
    }

    @GetMapping("/moderation/nearby-places/{id}/audit")
    @PreAuthorize("hasAnyRole('MODERATOR', 'ADMIN')")
    public ResponseEntity<PageResponse<ModerationAuditLogDto>>
    getNearbyPlaceAuditHistory(
            @PathVariable Long id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(
                PageResponse.from(
                        moderationService.getNearbyPlaceAuditHistory(
                                id, page, size, currentUser
                        )
                )
        );
    }

    // ---------------------------------------------------------
    // DTO mapping
    // ---------------------------------------------------------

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
}
