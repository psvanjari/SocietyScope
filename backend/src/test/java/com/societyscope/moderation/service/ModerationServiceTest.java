package com.societyscope.moderation.service;

import com.societyscope.geospatial.dto.NearbyPlaceDto;
import com.societyscope.geospatial.entity.PlaceVerificationStatus;
import com.societyscope.geospatial.service.NearbyPlaceService;
import com.societyscope.infrastructure.exception.ConflictException;
import com.societyscope.infrastructure.security.AuthenticatedUser;
import com.societyscope.moderation.dto.CreateListingReportRequest;
import com.societyscope.moderation.entity.ListingReport;
import com.societyscope.moderation.entity.ModerationAction;
import com.societyscope.moderation.entity.ModerationAuditLog;
import com.societyscope.moderation.entity.ReportReason;
import com.societyscope.moderation.entity.ReportStatus;
import com.societyscope.moderation.repository.ListingReportRepository;
import com.societyscope.moderation.repository.ModerationAuditLogRepository;
import com.societyscope.property.entity.ListingStatus;
import com.societyscope.property.entity.Property;
import com.societyscope.property.service.PropertyApprovalResult;
import com.societyscope.property.service.PropertyService;
import com.societyscope.society.entity.Society;
import com.societyscope.society.entity.VerificationStatus;
import com.societyscope.society.service.SocietyService;
import com.societyscope.user.entity.AccountStatus;
import com.societyscope.user.entity.User;
import com.societyscope.user.entity.UserRole;
import com.societyscope.user.service.UserLookupService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ModerationServiceTest {

    @Mock
    private PropertyService propertyService;

    @Mock
    private SocietyService societyService;

    @Mock
    private ModerationAuditLogRepository auditLogRepository;

    @Mock
    private UserLookupService userLookupService;

    @Mock
    private ListingReportRepository listingReportRepository;

    @Mock
    private NearbyPlaceService nearbyPlaceService;

    @InjectMocks
    private ModerationService moderationService;

    @Test
    void approveProperty_moderator_delegatesAndWritesAuditLog() {
        AuthenticatedUser moderator = createAuthenticatedUser(7L, UserRole.MODERATOR);
        User reviewer = createUser(7L, UserRole.MODERATOR);
        Property approvedProperty = mock(Property.class);
        when(approvedProperty.getListingStatus()).thenReturn(ListingStatus.APPROVED);

        when(userLookupService.requireActiveUserById(7L)).thenReturn(reviewer);
        when(propertyService.approvePropertyForModeration(55L, reviewer, 18.5204, 73.8567))
                .thenReturn(new PropertyApprovalResult(approvedProperty, ListingStatus.PENDING_REVIEW));

        Property result = moderationService.approveProperty(
                55L,
                18.5204,
                73.8567,
                "Verified coordinates and rent",
                moderator
        );

        assertSame(approvedProperty, result);

        ArgumentCaptor<ModerationAuditLog> logCaptor = ArgumentCaptor.forClass(ModerationAuditLog.class);
        verify(auditLogRepository).save(logCaptor.capture());

        ModerationAuditLog savedLog = logCaptor.getValue();
        assertSame(reviewer, savedLog.getActorUser());
        assertSame(approvedProperty, savedLog.getProperty());
        assertNull(savedLog.getSociety());
        assertNull(savedLog.getListingReport());
        assertEquals(ModerationAction.APPROVE_PROPERTY, savedLog.getAction());
        assertEquals("Verified coordinates and rent", savedLog.getReason());
        assertEquals("PENDING_REVIEW", savedLog.getOldStatus());
        assertEquals("APPROVED", savedLog.getNewStatus());
    }

    @Test
    void approveProperty_regularUser_throwsAccessDeniedWithoutSaving() {
        AuthenticatedUser regularUser = createAuthenticatedUser(42L, UserRole.USER);

        assertThrows(
                AccessDeniedException.class,
                () -> moderationService.approveProperty(55L, 18.5204, 73.8567, "Attempt", regularUser)
        );

        verifyNoInteractions(userLookupService, propertyService, auditLogRepository);
    }

    @Test
    void rejectProperty_moderator_callsPropertyServiceAndWritesAuditLog() {
        AuthenticatedUser moderator = createAuthenticatedUser(7L, UserRole.MODERATOR);
        User reviewer = createUser(7L, UserRole.MODERATOR);
        Property rejectedProperty = mock(Property.class);
        when(rejectedProperty.getListingStatus()).thenReturn(ListingStatus.REJECTED);

        when(userLookupService.requireActiveUserById(7L)).thenReturn(reviewer);
        when(propertyService.rejectPropertyForModeration(55L, reviewer))
                .thenReturn(new PropertyApprovalResult(rejectedProperty, ListingStatus.PENDING_REVIEW));

        Property result = moderationService.rejectProperty(55L, "Incomplete property details", moderator);

        assertSame(rejectedProperty, result);

        ArgumentCaptor<ModerationAuditLog> logCaptor = ArgumentCaptor.forClass(ModerationAuditLog.class);
        verify(auditLogRepository).save(logCaptor.capture());

        ModerationAuditLog savedLog = logCaptor.getValue();
        assertEquals(ModerationAction.REJECT_PROPERTY, savedLog.getAction());
        assertEquals("PENDING_REVIEW", savedLog.getOldStatus());
        assertEquals("REJECTED", savedLog.getNewStatus());
        assertEquals("Incomplete property details", savedLog.getReason());
        assertSame(rejectedProperty, savedLog.getProperty());
    }

    @Test
    void archiveProperty_moderator_callsPropertyServiceAndWritesAuditLog() {
        AuthenticatedUser admin = createAuthenticatedUser(1L, UserRole.ADMIN);
        User reviewer = createUser(1L, UserRole.ADMIN);
        Property archivedProperty = mock(Property.class);
        when(archivedProperty.getListingStatus()).thenReturn(ListingStatus.ARCHIVED);

        when(userLookupService.requireActiveUserById(1L)).thenReturn(reviewer);
        when(propertyService.archivePropertyForModeration(55L))
                .thenReturn(new PropertyApprovalResult(archivedProperty, ListingStatus.APPROVED));

        Property result = moderationService.archiveProperty(55L, "Listing rented out", admin);

        assertSame(archivedProperty, result);

        ArgumentCaptor<ModerationAuditLog> logCaptor = ArgumentCaptor.forClass(ModerationAuditLog.class);
        verify(auditLogRepository).save(logCaptor.capture());

        ModerationAuditLog savedLog = logCaptor.getValue();
        assertEquals(ModerationAction.ARCHIVE_PROPERTY, savedLog.getAction());
        assertEquals("APPROVED", savedLog.getOldStatus());
        assertEquals("ARCHIVED", savedLog.getNewStatus());
        assertEquals("Listing rented out", savedLog.getReason());
    }

    @Test
    void verifySociety_moderator_callsSocietyServiceAndWritesAuditLog() {
        AuthenticatedUser moderator = createAuthenticatedUser(7L, UserRole.MODERATOR);
        User reviewer = createUser(7L, UserRole.MODERATOR);
        Society verifiedSociety = mock(Society.class);
        when(verifiedSociety.getVerificationStatus()).thenReturn(VerificationStatus.VERIFIED);

        when(userLookupService.requireActiveUserById(7L)).thenReturn(reviewer);
        when(societyService.verifySocietyForModeration(10L))
                .thenReturn(new SocietyService.VerificationTransitionResult(verifiedSociety, VerificationStatus.PENDING));

        Society result = moderationService.verifySociety(10L, "Official registry match", moderator);

        assertSame(verifiedSociety, result);

        ArgumentCaptor<ModerationAuditLog> logCaptor = ArgumentCaptor.forClass(ModerationAuditLog.class);
        verify(auditLogRepository).save(logCaptor.capture());

        ModerationAuditLog savedLog = logCaptor.getValue();
        assertEquals(ModerationAction.VERIFY_SOCIETY, savedLog.getAction());
        assertEquals("PENDING", savedLog.getOldStatus());
        assertEquals("VERIFIED", savedLog.getNewStatus());
        assertSame(verifiedSociety, savedLog.getSociety());
    }

    @Test
    void rejectSociety_moderator_callsSocietyServiceAndWritesAuditLog() {
        AuthenticatedUser moderator = createAuthenticatedUser(7L, UserRole.MODERATOR);
        User reviewer = createUser(7L, UserRole.MODERATOR);
        Society rejectedSociety = mock(Society.class);
        when(rejectedSociety.getVerificationStatus()).thenReturn(VerificationStatus.REJECTED);

        when(userLookupService.requireActiveUserById(7L)).thenReturn(reviewer);
        when(societyService.rejectSocietyForModeration(10L))
                .thenReturn(new SocietyService.VerificationTransitionResult(rejectedSociety, VerificationStatus.PENDING));

        Society result = moderationService.rejectSociety(10L, "Duplicate society entry", moderator);

        assertSame(rejectedSociety, result);

        ArgumentCaptor<ModerationAuditLog> logCaptor = ArgumentCaptor.forClass(ModerationAuditLog.class);
        verify(auditLogRepository).save(logCaptor.capture());

        ModerationAuditLog savedLog = logCaptor.getValue();
        assertEquals(ModerationAction.REJECT_SOCIETY, savedLog.getAction());
        assertEquals("PENDING", savedLog.getOldStatus());
        assertEquals("REJECTED", savedLog.getNewStatus());
        assertSame(rejectedSociety, savedLog.getSociety());
    }

    @Test
    void createListingReport_approvedProperty_savesOpenReport() {
        AuthenticatedUser regularUser = createAuthenticatedUser(42L, UserRole.USER);
        User reporter = createUser(42L, UserRole.USER);
        Property property = mock(Property.class);

        when(userLookupService.requireActiveUserById(42L)).thenReturn(reporter);
        when(propertyService.requireApprovedPropertyForReporting(55L)).thenReturn(property);
        when(listingReportRepository.existsByPropertyIdAndReporterUserIdAndReportStatusIn(
                55L, 42L, List.of(ReportStatus.OPEN, ReportStatus.UNDER_REVIEW)
        )).thenReturn(false);
        when(listingReportRepository.save(any(ListingReport.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ListingReport saved = moderationService.createListingReport(
                55L,
                new CreateListingReportRequest(ReportReason.INCORRECT_INFORMATION, "Rent mismatch"),
                regularUser
        );

        assertSame(property, saved.getProperty());
        assertSame(reporter, saved.getReporterUser());
        assertEquals(ReportReason.INCORRECT_INFORMATION, saved.getReportReason());
        assertEquals("Rent mismatch", saved.getDescription());
        assertEquals(ReportStatus.OPEN, saved.getReportStatus());
    }

    @Test
    void createListingReport_duplicateActiveReport_throwsConflictAndDoesNotSave() {
        AuthenticatedUser regularUser = createAuthenticatedUser(42L, UserRole.USER);
        User reporter = createUser(42L, UserRole.USER);
        Property property = mock(Property.class);

        when(userLookupService.requireActiveUserById(42L)).thenReturn(reporter);
        when(propertyService.requireApprovedPropertyForReporting(55L)).thenReturn(property);
        when(listingReportRepository.existsByPropertyIdAndReporterUserIdAndReportStatusIn(
                55L, 42L, List.of(ReportStatus.OPEN, ReportStatus.UNDER_REVIEW)
        )).thenReturn(true);

        assertThrows(
                ConflictException.class,
                () -> moderationService.createListingReport(
                        55L,
                        new CreateListingReportRequest(ReportReason.FAKE_LISTING, "Duplicate"),
                        regularUser
                )
        );

        verify(listingReportRepository, never()).save(any());
    }

    @Test
    void resolveReport_moderator_transitionsStatusAndWritesAuditLog() {
        AuthenticatedUser moderator = createAuthenticatedUser(7L, UserRole.MODERATOR);
        User reviewer = createUser(7L, UserRole.MODERATOR);
        User reporter = createUser(42L, UserRole.USER);
        Property property = mock(Property.class);

        ListingReport report = new ListingReport(
                property,
                reporter,
                ReportReason.FAKE_LISTING,
                "Suspicious listing"
        );
        ReflectionTestUtils.setField(report, "id", 99L);

        when(userLookupService.requireActiveUserById(7L)).thenReturn(reviewer);
        when(listingReportRepository.findDetailedById(99L)).thenReturn(Optional.of(report));

        ListingReport resolved = moderationService.resolveReport(99L, "Action taken", moderator);

        assertEquals(ReportStatus.RESOLVED, resolved.getReportStatus());
        assertSame(reviewer, resolved.getReviewedByUser());
        assertNotNull(resolved.getReviewedAt());
        verify(listingReportRepository).save(report);

        ArgumentCaptor<ModerationAuditLog> logCaptor = ArgumentCaptor.forClass(ModerationAuditLog.class);
        verify(auditLogRepository).save(logCaptor.capture());

        ModerationAuditLog savedLog = logCaptor.getValue();
        assertEquals(ModerationAction.RESOLVE_REPORT, savedLog.getAction());
        assertEquals("OPEN", savedLog.getOldStatus());
        assertEquals("RESOLVED", savedLog.getNewStatus());
        assertEquals("Action taken", savedLog.getReason());
        assertSame(report, savedLog.getListingReport());
    }

    @Test
    void verifyNearbyPlace_moderator_writesAuditLog() {
        AuthenticatedUser moderator = createAuthenticatedUser(7L, UserRole.MODERATOR);
        User reviewer = createUser(7L, UserRole.MODERATOR);
        NearbyPlaceDto verifiedDto = new NearbyPlaceDto(
                12L, "Jupiter Hospital", "HOSPITAL", PlaceVerificationStatus.VERIFIED,
                "BANER", "Baner", "OPENSTREETMAP", "OpenStreetMap",
                "ODbL-1.0", "© OpenStreetMap contributors",
                18.5605, 73.7875, null, java.time.Instant.now()
        );

        when(userLookupService.requireActiveUserById(7L)).thenReturn(reviewer);
        when(nearbyPlaceService.verifyNearbyPlaceForModeration(12L))
                .thenReturn(new NearbyPlaceService.PlaceVerificationTransitionResult(
                        verifiedDto, PlaceVerificationStatus.PENDING, PlaceVerificationStatus.VERIFIED
                ));

        NearbyPlaceDto result = moderationService.verifyNearbyPlace(12L, "Confirmed coordinates", moderator);

        assertEquals(PlaceVerificationStatus.VERIFIED, result.verificationStatus());
        ArgumentCaptor<ModerationAuditLog> logCaptor = ArgumentCaptor.forClass(ModerationAuditLog.class);
        verify(auditLogRepository).save(logCaptor.capture());

        ModerationAuditLog savedLog = logCaptor.getValue();
        assertEquals(ModerationAction.VERIFY_NEARBY_PLACE, savedLog.getAction());
        assertEquals(12L, savedLog.getNearbyPlaceId());
        assertEquals("PENDING", savedLog.getOldStatus());
        assertEquals("VERIFIED", savedLog.getNewStatus());
        assertNull(savedLog.getProperty());
        assertNull(savedLog.getSociety());
        assertNull(savedLog.getListingReport());
    }

    private AuthenticatedUser createAuthenticatedUser(Long id, UserRole role) {
        return new AuthenticatedUser(
                id,
                "user" + id + "@societyscope.dev",
                "encoded-hash",
                role,
                AccountStatus.ACTIVE
        );
    }

    private User createUser(Long id, UserRole role) {
        User user = new User(
                "User " + id,
                "user" + id + "@societyscope.dev",
                "encoded-hash",
                role
        );
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }
}
