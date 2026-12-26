package com.societyscope.geospatial.service;

import com.societyscope.dataimport.entity.DataSource;
import com.societyscope.dataimport.service.DataSourceService;
import com.societyscope.geospatial.dto.CreateNearbyPlaceRequest;
import com.societyscope.geospatial.dto.NearbyPlaceDto;
import com.societyscope.geospatial.entity.Locality;
import com.societyscope.geospatial.entity.NearbyPlace;
import com.societyscope.geospatial.entity.PlaceVerificationStatus;
import com.societyscope.geospatial.repository.GeoPointProjection;
import com.societyscope.geospatial.repository.NearbyPlaceRepository;
import com.societyscope.geospatial.repository.NearbyPlaceSearchRepository;
import com.societyscope.infrastructure.exception.BusinessValidationException;
import com.societyscope.infrastructure.exception.ConflictException;
import com.societyscope.infrastructure.exception.ResourceNotFoundException;
import com.societyscope.infrastructure.security.AuthenticatedUser;
import com.societyscope.user.entity.AccountStatus;
import com.societyscope.user.entity.UserRole;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NearbyPlaceServiceTest {

    @Mock
    private NearbyPlaceRepository nearbyPlaceRepository;

    @Mock
    private NearbyPlaceSearchRepository nearbyPlaceSearchRepository;

    @Mock
    private GeographyService geographyService;

    @Mock
    private DataSourceService dataSourceService;

    @Spy
    private CoordinateValidator coordinateValidator = new CoordinateValidator();

    @InjectMocks
    private NearbyPlaceService nearbyPlaceService;

    @Test
    void createNearbyPlace_validRequest_savesUpdatesLocationAndPreservesAttribution() {
        DataSource osmSource = mock(DataSource.class);
        when(osmSource.getId()).thenReturn(1L);
        when(osmSource.getSourceCode()).thenReturn("OPENSTREETMAP");
        when(osmSource.getSourceName()).thenReturn("OpenStreetMap");
        when(osmSource.getLicenceName()).thenReturn("ODbL-1.0");
        when(osmSource.getAttributionText()).thenReturn("© OpenStreetMap contributors");

        Locality baner = mock(Locality.class);
        when(baner.getLocalityCode()).thenReturn("BANER");
        when(baner.getLocalityName()).thenReturn("Baner");

        when(dataSourceService.requireActiveSourceByCode("OPENSTREETMAP")).thenReturn(osmSource);
        when(geographyService.requireLocalityByCode("BANER")).thenReturn(baner);
        when(nearbyPlaceRepository.existsByDataSourceIdAndExternalFeatureTypeIgnoreCaseAndExternalId(
                1L, "node", "123456"
        )).thenReturn(false);

        when(nearbyPlaceRepository.save(any(NearbyPlace.class))).thenAnswer(invocation -> {
            NearbyPlace entity = invocation.getArgument(0);
            ReflectionTestUtils.setField(entity, "id", 88L);
            return entity;
        });
        when(nearbyPlaceRepository.updateLocation(88L, 73.7875, 18.5605)).thenReturn(1);

        NearbyPlace persisted = new NearbyPlace(baner, osmSource, "node", "123456", "Jupiter Hospital", "HOSPITAL");
        ReflectionTestUtils.setField(persisted, "id", 88L);
        when(nearbyPlaceRepository.findDetailedById(88L)).thenReturn(Optional.of(persisted));

        GeoPointProjection point = mock(GeoPointProjection.class);
        when(point.getLatitude()).thenReturn(18.5605);
        when(point.getLongitude()).thenReturn(73.7875);
        when(nearbyPlaceRepository.findCoordinatesById(88L)).thenReturn(Optional.of(point));

        NearbyPlaceDto result = nearbyPlaceService.createNearbyPlace(new CreateNearbyPlaceRequest(
                "Jupiter Hospital",
                " hospital ",
                "OPENSTREETMAP",
                "BANER",
                "node",
                "123456",
                18.5605,
                73.7875
        ));

        ArgumentCaptor<NearbyPlace> placeCaptor = ArgumentCaptor.forClass(NearbyPlace.class);
        verify(nearbyPlaceRepository).save(placeCaptor.capture());
        assertEquals("HOSPITAL", placeCaptor.getValue().getPlaceCategory());
        assertEquals(PlaceVerificationStatus.PENDING, result.verificationStatus());
        assertEquals("ODbL-1.0", result.licenceName());
        assertEquals("© OpenStreetMap contributors", result.attributionText());
        assertEquals(18.5605, result.latitude());
        assertEquals(73.7875, result.longitude());
    }

    @Test
    void createNearbyPlace_partialExternalIdentity_throwsBusinessValidation() {
        DataSource source = mock(DataSource.class);
        when(dataSourceService.requireActiveSourceByCode("OPENSTREETMAP")).thenReturn(source);

        assertThrows(
                BusinessValidationException.class,
                () -> nearbyPlaceService.createNearbyPlace(new CreateNearbyPlaceRequest(
                        "Clinic", "HOSPITAL", "OPENSTREETMAP", null, "node", null, 18.56, 73.78
                ))
        );

        verify(nearbyPlaceRepository, never()).save(any());
    }

    @Test
    void createNearbyPlace_duplicateExternalIdentity_throwsConflict() {
        DataSource osmSource = mock(DataSource.class);
        when(osmSource.getId()).thenReturn(1L);
        when(dataSourceService.requireActiveSourceByCode("OPENSTREETMAP")).thenReturn(osmSource);
        when(nearbyPlaceRepository.existsByDataSourceIdAndExternalFeatureTypeIgnoreCaseAndExternalId(
                1L, "node", "123456"
        )).thenReturn(true);

        assertThrows(
                ConflictException.class,
                () -> nearbyPlaceService.createNearbyPlace(new CreateNearbyPlaceRequest(
                        "Jupiter Hospital", "HOSPITAL", "OPENSTREETMAP", null, "node", "123456", 18.56, 73.78
                ))
        );

        verify(nearbyPlaceRepository, never()).save(any());
    }

    @Test
    void searchNearbyPlaces_defaultsRadiusAndNormalizesCategory() {
        when(nearbyPlaceSearchRepository.findVerifiedNearbyPlaces(
                eq(18.5590), eq(73.7868), eq(3.0), eq("HOSPITAL"), any(Pageable.class)
        )).thenReturn(Page.empty());

        nearbyPlaceService.searchNearbyPlaces(18.5590, 73.7868, null, " hospital ", 0, 20);

        verify(nearbyPlaceSearchRepository).findVerifiedNearbyPlaces(
                eq(18.5590), eq(73.7868), eq(3.0), eq("HOSPITAL"), any(Pageable.class)
        );
    }

    @Test
    void searchNearbyPlaces_invalidRadius_throwsBusinessValidation() {
        assertThrows(
                BusinessValidationException.class,
                () -> nearbyPlaceService.searchNearbyPlaces(18.5590, 73.7868, 30.0, null, 0, 20)
        );

        verifyNoInteractions(nearbyPlaceSearchRepository);
    }

    @Test
    void getNearbyPlaceById_pendingPlace_hiddenFromAnonymousAndVisibleToModerator() {
        DataSource source = mock(DataSource.class);
        when(source.getSourceCode()).thenReturn("ADMIN_ENTRY");
        when(source.getSourceName()).thenReturn("Admin Entry");

        NearbyPlace pending = new NearbyPlace(null, source, null, null, "Bus Stop", "BUS_STOP");
        ReflectionTestUtils.setField(pending, "id", 15L);
        when(nearbyPlaceRepository.findDetailedById(15L)).thenReturn(Optional.of(pending));

        assertThrows(
                ResourceNotFoundException.class,
                () -> nearbyPlaceService.getNearbyPlaceById(15L, null)
        );

        AuthenticatedUser moderator = new AuthenticatedUser(
                7L, "mod@societyscope.dev", "hash", UserRole.MODERATOR, AccountStatus.ACTIVE
        );
        when(nearbyPlaceRepository.findCoordinatesById(15L)).thenReturn(Optional.empty());

        NearbyPlaceDto visible = nearbyPlaceService.getNearbyPlaceById(15L, moderator);
        assertEquals(15L, visible.id());
        assertEquals(PlaceVerificationStatus.PENDING, visible.verificationStatus());
    }
}
