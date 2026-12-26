package com.societyscope.search.service;

import com.societyscope.geospatial.service.CoordinateValidator;
import com.societyscope.infrastructure.exception.BusinessValidationException;
import com.societyscope.property.entity.FurnishingStatus;
import com.societyscope.property.entity.PropertyType;
import com.societyscope.property.entity.RoomConfiguration;
import com.societyscope.search.dto.PropertySearchFilter;
import com.societyscope.search.repository.PropertySearchRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PropertySearchServiceTest {

    @Mock
    private PropertySearchRepository propertySearchRepository;

    @Spy
    private CoordinateValidator coordinateValidator = new CoordinateValidator();

    @InjectMocks
    private PropertySearchService propertySearchService;

    @Test
    void searchProperties_spatialWithoutRadius_defaultsRadiusAndSortsByDistanceAsc() {
        when(propertySearchRepository.searchApprovedProperties(any(), any()))
                .thenReturn(Page.empty());

        propertySearchService.searchProperties(
                null,
                BigDecimal.valueOf(15000),
                BigDecimal.valueOf(35000),
                PropertyType.APARTMENT,
                RoomConfiguration.BHK,
                (short) 2,
                FurnishingStatus.SEMI_FURNISHED,
                null,
                18.5590,
                73.7868,
                null,
                0,
                10,
                null,
                null
        );

        ArgumentCaptor<PropertySearchFilter> filterCaptor = ArgumentCaptor.forClass(PropertySearchFilter.class);
        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(propertySearchRepository).searchApprovedProperties(filterCaptor.capture(), pageableCaptor.capture());

        PropertySearchFilter filter = filterCaptor.getValue();
        assertTrue(filter.hasRadiusCriteria());
        assertEquals(PropertySearchService.DEFAULT_RADIUS_KM, filter.radiusKm());
        assertEquals(18.5590, filter.latitude());
        assertEquals(73.7868, filter.longitude());

        Sort.Order order = pageableCaptor.getValue().getSort().getOrderFor("distanceKm");
        assertNotNull(order);
        assertEquals(Sort.Direction.ASC, order.getDirection());
    }

    @Test
    void searchProperties_nonSpatial_defaultsToCreatedAtDescAndNormalizesLocality() {
        when(propertySearchRepository.searchApprovedProperties(any(), any()))
                .thenReturn(Page.empty());

        propertySearchService.searchProperties(
                "  baner ",
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                0,
                100,
                null,
                null
        );

        ArgumentCaptor<PropertySearchFilter> filterCaptor = ArgumentCaptor.forClass(PropertySearchFilter.class);
        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(propertySearchRepository).searchApprovedProperties(filterCaptor.capture(), pageableCaptor.capture());

        assertEquals("BANER", filterCaptor.getValue().localityCode());
        assertFalse(filterCaptor.getValue().hasRadiusCriteria());
        assertEquals(50, pageableCaptor.getValue().getPageSize());

        Sort.Order order = pageableCaptor.getValue().getSort().getOrderFor("createdAt");
        assertNotNull(order);
        assertEquals(Sort.Direction.DESC, order.getDirection());
    }

    @Test
    void searchProperties_radiusWithoutCoordinates_throwsBusinessValidation() {
        assertThrows(
                BusinessValidationException.class,
                () -> propertySearchService.searchProperties(
                        null, null, null, null, null, null, null, null,
                        null, null, 5.0, 0, 10, null, null
                )
        );

        verifyNoInteractions(propertySearchRepository);
    }

    @Test
    void searchProperties_halfCoordinates_throwsBusinessValidation() {
        assertThrows(
                BusinessValidationException.class,
                () -> propertySearchService.searchProperties(
                        null, null, null, null, null, null, null, null,
                        18.5590, null, 5.0, 0, 10, null, null
                )
        );

        verifyNoInteractions(propertySearchRepository);
    }

    @Test
    void searchProperties_radiusExceedingMax_throwsBusinessValidation() {
        assertThrows(
                BusinessValidationException.class,
                () -> propertySearchService.searchProperties(
                        null, null, null, null, null, null, null, null,
                        18.5590, 73.7868, 75.0, 0, 10, null, null
                )
        );

        verifyNoInteractions(propertySearchRepository);
    }

    @Test
    void searchProperties_minRentExceedingMaxRent_throwsBusinessValidation() {
        assertThrows(
                BusinessValidationException.class,
                () -> propertySearchService.searchProperties(
                        null, BigDecimal.valueOf(40000), BigDecimal.valueOf(20000),
                        null, null, null, null, null,
                        null, null, null, 0, 10, null, null
                )
        );

        verifyNoInteractions(propertySearchRepository);
    }

    @Test
    void searchProperties_distanceSortWithoutCoordinates_throwsBusinessValidation() {
        assertThrows(
                BusinessValidationException.class,
                () -> propertySearchService.searchProperties(
                        null, null, null, null, null, null, null, null,
                        null, null, null, 0, 10, "distanceKm", "ASC"
                )
        );

        verifyNoInteractions(propertySearchRepository);
    }
}
