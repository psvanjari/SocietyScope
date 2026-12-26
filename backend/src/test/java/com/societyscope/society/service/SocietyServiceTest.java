
package com.societyscope.society.service;

import com.societyscope.geospatial.entity.Locality;
import com.societyscope.geospatial.service.CoordinateValidator;
import com.societyscope.geospatial.service.GeographyService;
import com.societyscope.infrastructure.exception.BusinessValidationException;
import com.societyscope.infrastructure.exception.ConflictException;
import com.societyscope.society.dto.CreateSocietyRequest;
import com.societyscope.society.dto.UpdateSocietyRequest;
import com.societyscope.society.entity.Society;
import com.societyscope.society.entity.VerificationStatus;
import com.societyscope.society.repository.SocietyRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SocietyServiceTest {

    @Mock
    private SocietyRepository societyRepository;

    @Mock
    private GeographyService geographyService;

    @Spy
    private CoordinateValidator coordinateValidator = new CoordinateValidator();

    @InjectMocks
    private SocietyService societyService;

    private Locality locality;

    @BeforeEach
    void setUp() {
        locality = createLocality(1L, "WAKAD", "Wakad");
    }

    // 1. Valid creation: trims input and assigns PENDING status
    @Test
    void createSociety_validRequest_setsPendingStatusAndTrimsInput() {

        CreateSocietyRequest request = new CreateSocietyRequest(
                " WAKAD ",
                "  Green Valley Society  ",
                new BigDecimal("5.50")
        );

        when(geographyService.requireLocalityByCode("WAKAD"))
                .thenReturn(locality);

        when(societyRepository
                .existsByLocalityIdAndSocietyNameIgnoreCase(
                        1L,
                        "Green Valley Society"
                ))
                .thenReturn(false);

        when(societyRepository.save(any(Society.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var result = societyService.createSociety(request);

        assertEquals("Green Valley Society", result.societyName());
        assertEquals(VerificationStatus.PENDING, result.verificationStatus());
        assertEquals("WAKAD", result.localityCode());

        verify(societyRepository).save(any(Society.class));
        verify(geographyService).requireLocalityByCode("WAKAD");
    }

    // 2. Duplicate society: must throw ConflictException
    @Test
    void createSociety_duplicateSocietyInLocality_throwsConflict() {

        CreateSocietyRequest request = new CreateSocietyRequest(
                "WAKAD",
                "Green Valley Society",
                null
        );

        when(geographyService.requireLocalityByCode("WAKAD"))
                .thenReturn(locality);

        when(societyRepository
                .existsByLocalityIdAndSocietyNameIgnoreCase(
                        1L,
                        "Green Valley Society"
                ))
                .thenReturn(true);

        assertThrows(
                ConflictException.class,
                () -> societyService.createSociety(request)
        );

        verify(societyRepository, never()).save(any(Society.class));
    }

    // 3. Negative page number must be rejected
    @Test
    void listSocieties_negativePage_throwsBusinessValidation() {

        assertThrows(
                BusinessValidationException.class,
                () -> societyService.listSocieties(
                        null,
                        null,
                        -1,
                        10,
                        "societyName",
                        "asc"
                )
        );

        verifyNoInteractions(societyRepository);
    }

    // 4. Unsupported sort field must be rejected
    @Test
    void listSocieties_unsupportedSortField_throwsBusinessValidation() {

        assertThrows(
                BusinessValidationException.class,
                () -> societyService.listSocieties(
                        null,
                        null,
                        0,
                        10,
                        "password",
                        "asc"
                )
        );

        verifyNoInteractions(societyRepository);
    }

    // 5. Update society: update fields and flush
    @Test
    void updateSociety_validChanges_updatesFieldsAndFlushes() {

        Locality newLocality = createLocality(
                2L,
                "BANER",
                "Baner"
        );

        Society existingSociety = new Society(
                locality,
                "Old Society Name",
                new BigDecimal("2.00")
        );

        ReflectionTestUtils.setField(existingSociety, "id", 10L);

        UpdateSocietyRequest request = new UpdateSocietyRequest(
                "BANER",
                "  New Society Name  ",
                new BigDecimal("8.50")
        );

        when(societyRepository.findWithDetailsById(10L))
                .thenReturn(java.util.Optional.of(existingSociety));

        when(geographyService.requireLocalityByCode("BANER"))
                .thenReturn(newLocality);

        when(societyRepository
                .existsByLocalityIdAndSocietyNameIgnoreCase(
                        2L,
                        "New Society Name"
                ))
                .thenReturn(false);

        var result = societyService.updateSociety(10L, request);

        assertEquals("New Society Name", result.societyName());
        assertEquals("BANER", result.localityCode());
        assertEquals(
                new BigDecimal("8.50"),
                result.coordinateAccuracyM()
        );

        verify(societyRepository).flush();
    }

    // Helper: create a mocked locality with nested relationships
    private Locality createLocality(
            Long id,
            String code,
            String name
    ) {
        Locality locality = mock(Locality.class, RETURNS_DEEP_STUBS);

        lenient().when(locality.getId()).thenReturn(id);
        lenient().when(locality.getLocalityCode()).thenReturn(code);
        lenient().when(locality.getLocalityName()).thenReturn(name);

        lenient().when(
                locality.getAdministrativeJurisdiction()
                        .getJurisdictionCode()
        ).thenReturn("PUNE");

        lenient().when(
                locality.getMetropolitanRegion()
                        .getRegionCode()
        ).thenReturn("PUNE_METRO");

        return locality;
    }
}
