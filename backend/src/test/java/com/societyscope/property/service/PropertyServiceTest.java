
package com.societyscope.property.service;

import com.societyscope.dataimport.entity.DataSource;
import com.societyscope.dataimport.service.DataSourceService;
import com.societyscope.geospatial.entity.Locality;
import com.societyscope.geospatial.service.GeographyService;
import com.societyscope.property.dto.CreatePropertyRequest;
import com.societyscope.property.entity.Amenity;
import com.societyscope.property.entity.Property;
import com.societyscope.property.entity.*;
import com.societyscope.property.repository.AmenityRepository;
import com.societyscope.property.repository.PropertyRepository;
import com.societyscope.society.entity.Society;
import com.societyscope.society.service.SocietyService;
import com.societyscope.infrastructure.exception.BusinessValidationException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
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
    private AmenityRepository amenityRepository;

    @Mock
    private GeographyService geographyService;

    @Mock
    private SocietyService societyService;

    @Mock
    private DataSourceService dataSourceService;

    @InjectMocks
    private PropertyService propertyService;

    private Locality locality;
    private DataSource dataSource;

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
                () -> propertyService.createProperty(request)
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
                () -> propertyService.createProperty(request)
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
                () -> propertyService.createProperty(request)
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
                () -> propertyService.createProperty(request)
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
                () -> propertyService.createProperty(request)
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
                () -> propertyService.createProperty(request)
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

        var result = propertyService.createProperty(request);

        assertEquals(ListingStatus.PENDING_REVIEW, result.listingStatus());
        assertFalse(result.isSampleData());
        assertEquals("USER_SUBMISSION", result.sourceCode());
        assertEquals(1, result.amenities().size());

        verify(propertyRepository).save(any(Property.class));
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
}
