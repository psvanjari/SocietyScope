
package com.societyscope.property.service;

import com.societyscope.dataimport.entity.DataSource;
import com.societyscope.dataimport.service.DataSourceService;
import com.societyscope.geospatial.entity.Locality;
import com.societyscope.geospatial.service.CoordinateValidator;
import com.societyscope.geospatial.service.GeographyService;
import com.societyscope.property.dto.CreatePropertyRequest;
import com.societyscope.property.dto.PropertyContactDto;
import com.societyscope.property.dto.UpsertPropertyContactRequest;
import com.societyscope.property.entity.Amenity;
import com.societyscope.property.entity.Property;
import com.societyscope.property.entity.*;
import com.societyscope.property.repository.AmenityRepository;
import com.societyscope.property.repository.PropertyContactRepository;
import com.societyscope.property.repository.PropertyRepository;
import com.societyscope.society.entity.Society;
import com.societyscope.society.service.SocietyService;
import com.societyscope.infrastructure.exception.BusinessValidationException;
import com.societyscope.infrastructure.exception.ResourceNotFoundException;
import com.societyscope.infrastructure.security.AuthenticatedUser;
import com.societyscope.user.entity.AccountStatus;
import com.societyscope.user.entity.User;
import com.societyscope.user.entity.UserRole;

import com.societyscope.user.service.UserLookupService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PropertyServiceTest {

    @Mock
    private PropertyRepository propertyRepository;

    @Mock
    private PropertyContactRepository propertyContactRepository;

    @Mock
    private AmenityRepository amenityRepository;

    @Mock
    private GeographyService geographyService;

    @Mock
    private SocietyService societyService;

    @Mock
    private DataSourceService dataSourceService;

    @Mock
    private UserLookupService userLookupService;

    @Spy
    private CoordinateValidator coordinateValidator = new CoordinateValidator();

    @InjectMocks
    private PropertyService propertyService;

    private Locality locality;
    private DataSource dataSource;
    private User submitter;
    private final Long submitterUserId = 42L;

    @BeforeEach
    void setUp() {
        locality = mock(Locality.class, RETURNS_DEEP_STUBS);

        lenient().when(locality.getId()).thenReturn(1L);
        lenient().when(locality.getLocalityCode()).thenReturn("HINJEWADI");
        lenient().when(locality.getLocalityName()).thenReturn("Hinjewadi");
        lenient().when(
                locality.getAdministrativeJurisdiction().getJurisdictionCode()
        ).thenReturn("PUNE");
        lenient().when(
                locality.getMetropolitanRegion().getRegionCode()
        ).thenReturn("PUNE_METRO");

        dataSource = mock(DataSource.class);
        lenient().when(dataSource.getSourceCode()).thenReturn("USER_SUBMISSION");

        submitter = mock(User.class);
        lenient().when(submitter.getId()).thenReturn(submitterUserId);
    }

    // ----------------------------------------------------
    // 1. RK must not have a BHK value
    // ----------------------------------------------------

    @Test
    void createProperty_shouldRejectRkWithBhkValue() {

        CreatePropertyRequest request = createRequest(
                RoomConfiguration.RK,
                (short) 1,
                CarpetAreaStatus.KNOWN,
                BigDecimal.valueOf(500),
                Set.of()
        );

        assertThrows(
                BusinessValidationException.class,
                () -> propertyService.createProperty(request, submitterUserId)
        );

        verify(propertyRepository, never()).save(any());
    }

    // ----------------------------------------------------
    // 2. BHK must have a BHK value
    // ----------------------------------------------------

    @Test
    void createProperty_shouldRejectBhkWithoutBhkCount() {

        CreatePropertyRequest request = createRequest(
                RoomConfiguration.BHK,
                null,
                CarpetAreaStatus.KNOWN,
                BigDecimal.valueOf(500),
                Set.of()
        );

        assertThrows(
                BusinessValidationException.class,
                () -> propertyService.createProperty(request, submitterUserId)
        );

        verify(propertyRepository, never()).save(any());
    }

    // ----------------------------------------------------
    // 3. Known carpet area must have a positive area
    // ----------------------------------------------------

    @Test
    void createProperty_shouldRejectKnownCarpetAreaWithoutValue() {

        CreatePropertyRequest request = createRequest(
                RoomConfiguration.BHK,
                (short) 2,
                CarpetAreaStatus.KNOWN,
                null,
                Set.of()
        );

        assertThrows(
                BusinessValidationException.class,
                () -> propertyService.createProperty(request, submitterUserId)
        );

        verify(propertyRepository, never()).save(any());
    }

    // ----------------------------------------------------
    // 4. Unknown carpet area must not have an area value
    // ----------------------------------------------------

    @Test
    void createProperty_shouldRejectUnknownCarpetAreaWithValue() {

        CreatePropertyRequest request = createRequest(
                RoomConfiguration.BHK,
                (short) 2,
                CarpetAreaStatus.UNKNOWN,
                BigDecimal.valueOf(600),
                Set.of()
        );

        assertThrows(
                BusinessValidationException.class,
                () -> propertyService.createProperty(request, submitterUserId)
        );

        verify(propertyRepository, never()).save(any());
    }

    // ----------------------------------------------------
    // 5. Society must belong to the selected locality
    // ----------------------------------------------------

    @Test
    void createProperty_shouldRejectSocietyFromDifferentLocality() {

        Society society = mock(Society.class, RETURNS_DEEP_STUBS);

        when(society.getLocality().getId()).thenReturn(99L);
        when(societyService.requireSocietyById(10L)).thenReturn(society);

        when(geographyService.requireLocalityByCode("HINJEWADI"))
                .thenReturn(locality);

        CreatePropertyRequest request = createRequestWithSociety(
                10L,
                Set.of()
        );

        assertThrows(
                BusinessValidationException.class,
                () -> propertyService.createProperty(request, submitterUserId)
        );

        verify(propertyRepository, never()).save(any());
    }

    // ----------------------------------------------------
    // 6. Unknown or inactive amenity must be rejected
    // ----------------------------------------------------

    @Test
    void createProperty_shouldRejectUnknownAmenity() {

        when(geographyService.requireLocalityByCode("HINJEWADI"))
                .thenReturn(locality);

        when(dataSourceService.requireActiveSourceByCode("USER_SUBMISSION"))
                .thenReturn(dataSource);

        when(userLookupService.requireActiveUserById(submitterUserId))
                .thenReturn(submitter);

        when(amenityRepository.findByAmenityCodeInIgnoreCaseAndIsActiveTrue(
                anyCollection()
        )).thenReturn(List.of());

        CreatePropertyRequest request = createRequest(
                RoomConfiguration.BHK,
                (short) 2,
                CarpetAreaStatus.KNOWN,
                BigDecimal.valueOf(600),
                Set.of("UNKNOWN_AMENITY")
        );

        assertThrows(
                BusinessValidationException.class,
                () -> propertyService.createProperty(request, submitterUserId)
        );

        verify(propertyRepository, never()).save(any());
    }

    // ----------------------------------------------------
    // 7. Valid submission should be pending review
    // ----------------------------------------------------


    @Test
    void createProperty_shouldSaveValidPropertyAsPendingReview() {

        when(geographyService.requireLocalityByCode("HINJEWADI"))
                .thenReturn(locality);

        when(dataSourceService.requireActiveSourceByCode("USER_SUBMISSION"))
                .thenReturn(dataSource);

        when(userLookupService.requireActiveUserById(submitterUserId))
                .thenReturn(submitter);

        Amenity amenity = mock(Amenity.class);

        when(amenity.getAmenityCode()).thenReturn("LIFT");
        when(amenity.getAmenityName()).thenReturn("Lift");
       // when(amenity.getCategory()).thenReturn("BUILDING");

        when(amenityRepository.findByAmenityCodeInIgnoreCaseAndIsActiveTrue(
                anyCollection()
        )).thenReturn(List.of(amenity));

        when(propertyRepository.save(any(Property.class)))
                .thenAnswer(invocation -> {
                    Property property = invocation.getArgument(0);
                    ReflectionTestUtils.setField(property, "id", 100L);
                    return property;
                });

        when(propertyRepository.findDetailedById(100L))
                .thenAnswer(invocation -> {
                    var captor = org.mockito.ArgumentCaptor
                            .forClass(Property.class);

                    verify(propertyRepository).save(captor.capture());

                    return Optional.of(captor.getValue());
                });

        CreatePropertyRequest request = createRequest(
                RoomConfiguration.BHK,
                (short) 2,
                CarpetAreaStatus.KNOWN,
                BigDecimal.valueOf(650),
                Set.of("LIFT")
        );

        var result = propertyService.createProperty(request, submitterUserId);

        assertEquals(ListingStatus.PENDING_REVIEW, result.listingStatus());
        assertFalse(result.isSampleData());
        assertEquals("USER_SUBMISSION", result.sourceCode());
        assertEquals(1, result.amenities().size());

        var savedCaptor = org.mockito.ArgumentCaptor.forClass(Property.class);
        verify(propertyRepository).save(savedCaptor.capture());
        assertSame(submitter, savedCaptor.getValue().getSubmittedByUser());
        verify(userLookupService).requireActiveUserById(submitterUserId);
        verify(propertyRepository).findDetailedById(100L);
    }


    // ----------------------------------------------------
    // 8. Public listings should query approved,
    //    non-sample properties only
    // ----------------------------------------------------

    @Test
    void listApprovedProperties_shouldQueryOnlyApprovedNonSampleProperties() {

        when(propertyRepository.findByListingStatusAndIsSampleDataFalse(
                eq(ListingStatus.APPROVED),
                any()
        )).thenReturn(new PageImpl<>(List.of()));

        propertyService.listApprovedProperties(
                null,
                0,
                10,
                "createdAt",
                "DESC"
        );

        verify(propertyRepository).findByListingStatusAndIsSampleDataFalse(
                eq(ListingStatus.APPROVED),
                any()
        );

        verify(propertyRepository, never())
                .findByListingStatusAndIsSampleDataFalseAndLocalityLocalityCodeIgnoreCase(
                        any(),
                        anyString(),
                        any()
                );
    }

    // ----------------------------------------------------
    // 9. Visibility enforcement for getPropertyById
    // ----------------------------------------------------

    @Test
    void getPropertyById_shouldAllowApprovedNonSamplePropertyForAnonymousViewer() {
        Property property = createMockProperty(200L, ListingStatus.APPROVED, false, submitterUserId);
        when(propertyRepository.findDetailedById(200L)).thenReturn(Optional.of(property));

        var result = propertyService.getPropertyById(200L, null);

        assertEquals(200L, result.id());
        assertEquals(ListingStatus.APPROVED, result.listingStatus());
    }

    @Test
    void getPropertyById_shouldHidePendingPropertyFromAnonymousViewer() {
        Property property = createMockProperty(201L, ListingStatus.PENDING_REVIEW, false, submitterUserId);
        when(propertyRepository.findDetailedById(201L)).thenReturn(Optional.of(property));

        assertThrows(
                ResourceNotFoundException.class,
                () -> propertyService.getPropertyById(201L, null)
        );
    }

    @Test
    void getPropertyById_shouldHidePendingPropertyFromDifferentUser() {
        Property property = createMockProperty(202L, ListingStatus.PENDING_REVIEW, false, submitterUserId);
        when(propertyRepository.findDetailedById(202L)).thenReturn(Optional.of(property));

        AuthenticatedUser otherUser = createViewer(999L, UserRole.USER);

        assertThrows(
                ResourceNotFoundException.class,
                () -> propertyService.getPropertyById(202L, otherUser)
        );
    }

    @Test
    void getPropertyById_shouldAllowPendingPropertyForSubmitter() {
        Property property = createMockProperty(203L, ListingStatus.PENDING_REVIEW, false, submitterUserId);
        when(propertyRepository.findDetailedById(203L)).thenReturn(Optional.of(property));

        AuthenticatedUser owner = createViewer(submitterUserId, UserRole.USER);
        var result = propertyService.getPropertyById(203L, owner);

        assertEquals(203L, result.id());
        assertEquals(ListingStatus.PENDING_REVIEW, result.listingStatus());
    }

    @Test
    void getPropertyById_shouldAllowPendingPropertyForModerator() {
        Property property = createMockProperty(204L, ListingStatus.PENDING_REVIEW, false, submitterUserId);
        when(propertyRepository.findDetailedById(204L)).thenReturn(Optional.of(property));

        AuthenticatedUser moderator = createViewer(77L, UserRole.MODERATOR);
        var result = propertyService.getPropertyById(204L, moderator);

        assertEquals(204L, result.id());
    }

    @Test
    void getPropertyById_shouldHideSamplePropertyFromAnonymousViewer() {
        Property property = createMockProperty(205L, ListingStatus.APPROVED, true, null);
        when(propertyRepository.findDetailedById(205L)).thenReturn(Optional.of(property));

        assertThrows(
                ResourceNotFoundException.class,
                () -> propertyService.getPropertyById(205L, null)
        );
    }

    // ----------------------------------------------------
    // 10. Owner listing query
    // ----------------------------------------------------

    @Test
    void listMyProperties_shouldQueryByOwnerUserId() {
        when(propertyRepository.findBySubmittedByUserId(eq(submitterUserId), any()))
                .thenReturn(new PageImpl<>(List.of()));

        propertyService.listMyProperties(submitterUserId, 0, 10, "createdAt", "DESC");

        verify(propertyRepository).findBySubmittedByUserId(eq(submitterUserId), any());
    }

    private Property createMockProperty(
            Long id,
            ListingStatus listingStatus,
            boolean isSampleData,
            Long ownerId
    ) {
        Property property = mock(Property.class);
        lenient().when(property.getId()).thenReturn(id);
        lenient().when(property.getPropertyTitle()).thenReturn("2 BHK Apartment");
        lenient().when(property.getPropertyType()).thenReturn(PropertyType.APARTMENT);
        lenient().when(property.getRoomConfiguration()).thenReturn(RoomConfiguration.BHK);
        lenient().when(property.getBhk()).thenReturn((short) 2);
        lenient().when(property.getMonthlyRentInr()).thenReturn(BigDecimal.valueOf(20000));
        lenient().when(property.getCarpetAreaStatus()).thenReturn(CarpetAreaStatus.KNOWN);
        lenient().when(property.getCarpetAreaSqft()).thenReturn(BigDecimal.valueOf(650));
        lenient().when(property.getListingStatus()).thenReturn(listingStatus);
        lenient().when(property.isSampleData()).thenReturn(isSampleData);
        lenient().when(property.getLocality()).thenReturn(locality);
        lenient().when(property.getDataSource()).thenReturn(dataSource);
        lenient().when(property.getPropertyAmenities()).thenReturn(List.of());

        if (ownerId != null) {
            User owner = mock(User.class);
            lenient().when(owner.getId()).thenReturn(ownerId);
            lenient().when(property.getSubmittedByUser()).thenReturn(owner);
        }

        return property;
    }

    private AuthenticatedUser createViewer(Long userId, UserRole role) {
        return new AuthenticatedUser(
                userId,
                "viewer" + userId + "@societyscope.dev",
                "hash",
                role,
                AccountStatus.ACTIVE
        );
    }

    // ----------------------------------------------------
    // 11. Moderation & coordinate guards
    // ----------------------------------------------------

    @Test
    void approvePropertyForModeration_submitterCannotApproveOwnProperty() {
        Property property = createMockProperty(206L, ListingStatus.PENDING_REVIEW, false, submitterUserId);
        when(propertyRepository.findDetailedById(206L)).thenReturn(Optional.of(property));

        User selfReviewer = mock(User.class);
        when(selfReviewer.getId()).thenReturn(submitterUserId);

        assertThrows(
                BusinessValidationException.class,
                () -> propertyService.approvePropertyForModeration(206L, selfReviewer, 18.5913, 73.7389)
        );

        verify(propertyRepository, never()).save(any());
        verify(propertyRepository, never()).updateLocation(anyLong(), anyDouble(), anyDouble());
    }

    @Test
    void approvePropertyForModeration_missingCoordinates_throwsBusinessValidation() {
        Property property = createMockProperty(207L, ListingStatus.PENDING_REVIEW, false, submitterUserId);
        when(propertyRepository.findDetailedById(207L)).thenReturn(Optional.of(property));
        when(propertyRepository.findCoordinatesById(207L)).thenReturn(Optional.empty());

        User moderator = mock(User.class);
        when(moderator.getId()).thenReturn(7L);

        assertThrows(
                BusinessValidationException.class,
                () -> propertyService.approvePropertyForModeration(207L, moderator, null, null)
        );

        verify(propertyRepository, never()).save(any());
    }

    @Test
    void approvePropertyForModeration_withCoordinates_updatesLocationBeforeApproving() {
        Property property = new Property(
                locality,
                null,
                dataSource,
                submitter,
                "2 BHK Apartment",
                PropertyType.APARTMENT,
                RoomConfiguration.BHK,
                (short) 2,
                CarpetAreaStatus.KNOWN,
                BigDecimal.valueOf(650),
                BigDecimal.valueOf(25000),
                null,
                null,
                null
        );
        ReflectionTestUtils.setField(property, "id", 208L);

        User moderator = mock(User.class);
        when(moderator.getId()).thenReturn(7L);

        when(propertyRepository.findDetailedById(208L)).thenReturn(Optional.of(property));
        when(propertyRepository.updateLocation(208L, 73.7389, 18.5913)).thenReturn(1);
        when(propertyRepository.save(any(Property.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PropertyApprovalResult result = propertyService.approvePropertyForModeration(
                208L, moderator, 18.5913, 73.7389
        );

        InOrder inOrder = inOrder(propertyRepository);
        inOrder.verify(propertyRepository).updateLocation(208L, 73.7389, 18.5913);
        inOrder.verify(propertyRepository).save(property);

        assertEquals(ListingStatus.PENDING_REVIEW, result.oldStatus());
        assertEquals(ListingStatus.APPROVED, result.property().getListingStatus());
        assertSame(moderator, result.property().getReviewedByUser());
        assertNotNull(result.property().getPublishedAt());
    }

    @Test
    void updatePropertyLocation_nonOwnerRegularUser_throwsAccessDenied() {
        Property property = createMockProperty(209L, ListingStatus.PENDING_REVIEW, false, submitterUserId);
        when(propertyRepository.findDetailedById(209L)).thenReturn(Optional.of(property));

        AuthenticatedUser otherUser = createViewer(999L, UserRole.USER);

        assertThrows(
                AccessDeniedException.class,
                () -> propertyService.updatePropertyLocation(209L, 18.5913, 73.7389, otherUser)
        );

        verify(propertyRepository, never()).updateLocation(anyLong(), anyDouble(), anyDouble());
    }

    @Test
    void requireApprovedPropertyForReporting_pendingProperty_throwsNotFound() {
        Property property = createMockProperty(210L, ListingStatus.PENDING_REVIEW, false, submitterUserId);
        when(propertyRepository.findDetailedById(210L)).thenReturn(Optional.of(property));

        assertThrows(
                ResourceNotFoundException.class,
                () -> propertyService.requireApprovedPropertyForReporting(210L)
        );
    }

    // ----------------------------------------------------
    // Request helper methods
    // ----------------------------------------------------

    private CreatePropertyRequest createRequest(
            RoomConfiguration roomConfiguration,
            Short bhk,
            CarpetAreaStatus carpetAreaStatus,
            BigDecimal carpetAreaSqft,
            Set<String> amenityCodes
    ) {
        return new CreatePropertyRequest(
                "HINJEWADI",
                null,
                "2 BHK Apartment",
                PropertyType.APARTMENT,
                roomConfiguration,
                bhk,
                carpetAreaStatus,
                carpetAreaSqft,
                BigDecimal.valueOf(20000),
                null,
                null,
                "Test property",
                amenityCodes
        );
    }

    private CreatePropertyRequest createRequestWithSociety(
            Long societyId,
            Set<String> amenityCodes
    ) {
        return new CreatePropertyRequest(
                "HINJEWADI",
                societyId,
                "2 BHK Apartment",
                PropertyType.APARTMENT,
                RoomConfiguration.BHK,
                (short) 2,
                CarpetAreaStatus.KNOWN,
                BigDecimal.valueOf(650),
                BigDecimal.valueOf(20000),
                null,
                null,
                "Test property",
                amenityCodes
        );
    }

    // ----------------------------------------------------
    // 12. Property private contact controls
    // ----------------------------------------------------

    @Test
    void upsertPropertyContact_owner_savesAndNormalizesContact() {
        Property property = createMockProperty(301L, ListingStatus.PENDING_REVIEW, false, submitterUserId);
        when(propertyRepository.findDetailedById(301L)).thenReturn(Optional.of(property));
        when(propertyContactRepository.findByPropertyId(301L)).thenReturn(Optional.empty());
        when(propertyContactRepository.saveAndFlush(any(PropertyContact.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        AuthenticatedUser owner = createViewer(submitterUserId, UserRole.USER);
        PropertyContactDto dto = propertyService.upsertPropertyContact(
                301L,
                new UpsertPropertyContactRequest(
                        "  Aarav Kulkarni ",
                        "+91-9876543210",
                        "Aarav@Example.COM",
                        PreferredContactMethod.EITHER
                ),
                owner
        );

        assertEquals(301L, dto.propertyId());
        assertEquals("Aarav Kulkarni", dto.contactName());
        assertEquals("aarav@example.com", dto.email());
        assertEquals(PreferredContactMethod.EITHER, dto.preferredContactMethod());
    }

    @Test
    void upsertPropertyContact_nonOwnerUser_throwsAccessDenied() {
        Property property = createMockProperty(302L, ListingStatus.APPROVED, false, submitterUserId);
        when(propertyRepository.findDetailedById(302L)).thenReturn(Optional.of(property));

        AuthenticatedUser otherUser = createViewer(999L, UserRole.USER);

        assertThrows(
                AccessDeniedException.class,
                () -> propertyService.upsertPropertyContact(
                        302L,
                        new UpsertPropertyContactRequest("Other", "+91-9000000000", null, PreferredContactMethod.PHONE),
                        otherUser
                )
        );

        verify(propertyContactRepository, never()).saveAndFlush(any());
    }

    @Test
    void upsertPropertyContact_phonePreferredWithoutPhone_throwsBusinessValidation() {
        Property property = createMockProperty(303L, ListingStatus.PENDING_REVIEW, false, submitterUserId);
        when(propertyRepository.findDetailedById(303L)).thenReturn(Optional.of(property));
        when(propertyContactRepository.findByPropertyId(303L)).thenReturn(Optional.empty());

        AuthenticatedUser owner = createViewer(submitterUserId, UserRole.USER);

        assertThrows(
                BusinessValidationException.class,
                () -> propertyService.upsertPropertyContact(
                        303L,
                        new UpsertPropertyContactRequest("Owner", "   ", "a@b.com", PreferredContactMethod.PHONE),
                        owner
                )
        );
    }

    @Test
    void getPropertyContact_hiddenPendingPropertyForNonOwner_throwsNotFound() {
        Property property = createMockProperty(304L, ListingStatus.PENDING_REVIEW, false, submitterUserId);
        when(propertyRepository.findDetailedById(304L)).thenReturn(Optional.of(property));

        AuthenticatedUser otherUser = createViewer(999L, UserRole.USER);

        assertThrows(
                ResourceNotFoundException.class,
                () -> propertyService.getPropertyContact(304L, otherUser)
        );

        verifyNoInteractions(propertyContactRepository);
    }

    @Test
    void getPropertyContact_approvedProperty_returnsContactToAuthenticatedUser() {
        Property property = createMockProperty(305L, ListingStatus.APPROVED, false, submitterUserId);
        when(propertyRepository.findDetailedById(305L)).thenReturn(Optional.of(property));

        PropertyContact contact = new PropertyContact(
                property, "Owner Name", "+91-9876543210", null, PreferredContactMethod.PHONE
        );
        when(propertyContactRepository.findByPropertyId(305L)).thenReturn(Optional.of(contact));

        AuthenticatedUser viewer = createViewer(999L, UserRole.USER);
        PropertyContactDto dto = propertyService.getPropertyContact(305L, viewer);

        assertEquals(305L, dto.propertyId());
        assertEquals("Owner Name", dto.contactName());
        assertEquals("+91-9876543210", dto.phoneNumber());
    }
}
