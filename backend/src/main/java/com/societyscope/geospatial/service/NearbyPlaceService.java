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
import com.societyscope.infrastructure.web.PageResponse;
import com.societyscope.user.entity.UserRole;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
@Transactional(readOnly = true)
public class NearbyPlaceService {

    public static final double DEFAULT_RADIUS_KM = 3.0;
    public static final double MAX_RADIUS_KM = 25.0;
    private static final int MAX_PAGE_SIZE = 50;

    private final NearbyPlaceRepository nearbyPlaceRepository;
    private final NearbyPlaceSearchRepository nearbyPlaceSearchRepository;
    private final GeographyService geographyService;
    private final DataSourceService dataSourceService;
    private final CoordinateValidator coordinateValidator;

    public NearbyPlaceService(
            NearbyPlaceRepository nearbyPlaceRepository,
            NearbyPlaceSearchRepository nearbyPlaceSearchRepository,
            GeographyService geographyService,
            DataSourceService dataSourceService,
            CoordinateValidator coordinateValidator
    ) {
        this.nearbyPlaceRepository = nearbyPlaceRepository;
        this.nearbyPlaceSearchRepository = nearbyPlaceSearchRepository;
        this.geographyService = geographyService;
        this.dataSourceService = dataSourceService;
        this.coordinateValidator = coordinateValidator;
    }

    @Transactional
    public NearbyPlaceDto createNearbyPlace(CreateNearbyPlaceRequest request) {
        coordinateValidator.validateRequired(request.latitude(), request.longitude());

        DataSource dataSource = dataSourceService.requireActiveSourceByCode(
                request.sourceCode().trim()
        );

        Locality locality = request.localityCode() == null || request.localityCode().isBlank()
                ? null
                : geographyService.requireLocalityByCode(request.localityCode().trim());

        String normalizedCategory = request.placeCategory().trim().toUpperCase(Locale.ROOT);
        String externalType = trimToNull(request.externalFeatureType());
        String externalId = trimToNull(request.externalId());

        if (externalType != null && externalId != null
                && nearbyPlaceRepository.existsByDataSourceIdAndExternalFeatureTypeIgnoreCaseAndExternalId(
                        dataSource.getId(), externalType, externalId)) {
            throw new ConflictException(
                    "A nearby place with this external source identity already exists."
            );
        }

        NearbyPlace place = new NearbyPlace(
                locality,
                dataSource,
                externalType,
                externalId,
                request.placeName(),
                normalizedCategory
        );

        NearbyPlace saved = nearbyPlaceRepository.save(place);
        int updated = nearbyPlaceRepository.updateLocation(
                saved.getId(),
                request.longitude(),
                request.latitude()
        );
        if (updated != 1) {
            throw new IllegalStateException("Failed to persist nearby place location.");
        }

        NearbyPlace detailed = requireDetailedPlace(saved.getId());
        return toDto(detailed, null);
    }

    public PageResponse<NearbyPlaceDto> searchNearbyPlaces(
            Double latitude,
            Double longitude,
            Double radiusKm,
            String category,
            int page,
            int size
    ) {
        coordinateValidator.validateRequired(latitude, longitude);

        double effectiveRadius = radiusKm != null ? radiusKm : DEFAULT_RADIUS_KM;
        if (!Double.isFinite(effectiveRadius) || effectiveRadius <= 0.0 || effectiveRadius > MAX_RADIUS_KM) {
            throw new BusinessValidationException(
                    "radiusKm must be greater than 0 and at most " + MAX_RADIUS_KM + " km."
            );
        }

        Pageable pageable = buildQueuePageable(page, size);
        String normalizedCategory =
                category == null || category.isBlank()
                        ? null
                        : category.trim().toUpperCase(Locale.ROOT);

        return PageResponse.from(
                nearbyPlaceSearchRepository.findVerifiedNearbyPlaces(
                        latitude,
                        longitude,
                        effectiveRadius,
                        normalizedCategory,
                        pageable
                )
        );
    }

    public NearbyPlaceDto getNearbyPlaceById(Long id, AuthenticatedUser viewer) {
        NearbyPlace place = requireDetailedPlace(id);

        boolean isVerified = place.getVerificationStatus() == PlaceVerificationStatus.VERIFIED;
        boolean isModeratorOrAdmin = viewer != null
                && (viewer.role() == UserRole.MODERATOR || viewer.role() == UserRole.ADMIN);

        if (!isVerified && !isModeratorOrAdmin) {
            throw new ResourceNotFoundException("Nearby place not found with id: " + id);
        }

        return toDto(place, null);
    }

    public PageResponse<NearbyPlaceDto> listByStatus(
            PlaceVerificationStatus status,
            int page,
            int size
    ) {
        if (status == null) {
            throw new BusinessValidationException("Verification status is required.");
        }

        Pageable pageable = buildQueuePageable(page, size);

        return PageResponse.from(
                nearbyPlaceRepository.findByVerificationStatus(status, pageable)
                        .map(place -> toDto(place, null))
        );
    }

    @Transactional
    public PlaceVerificationTransitionResult verifyNearbyPlaceForModeration(Long placeId) {
        NearbyPlace place = requireDetailedPlace(placeId);
        PlaceVerificationStatus oldStatus = place.getVerificationStatus();

        place.verify();
        nearbyPlaceRepository.save(place);

        NearbyPlace detailed = requireDetailedPlace(placeId);
        return new PlaceVerificationTransitionResult(
                toDto(detailed, null),
                oldStatus,
                detailed.getVerificationStatus()
        );
    }

    @Transactional
    public PlaceVerificationTransitionResult rejectNearbyPlaceForModeration(Long placeId) {
        NearbyPlace place = requireDetailedPlace(placeId);
        PlaceVerificationStatus oldStatus = place.getVerificationStatus();

        place.reject();
        nearbyPlaceRepository.save(place);

        NearbyPlace detailed = requireDetailedPlace(placeId);
        return new PlaceVerificationTransitionResult(
                toDto(detailed, null),
                oldStatus,
                detailed.getVerificationStatus()
        );
    }

    private NearbyPlace requireDetailedPlace(Long id) {
        if (id == null) {
            throw new BusinessValidationException("Nearby place ID is required.");
        }
        return nearbyPlaceRepository.findDetailedById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Nearby place not found with id: " + id
                ));
    }

    private Pageable buildQueuePageable(int page, int size) {
        if (page < 0) {
            throw new BusinessValidationException("Page number cannot be negative.");
        }
        int pageSize = Math.max(1, Math.min(size, MAX_PAGE_SIZE));
        return PageRequest.of(page, pageSize, Sort.by(Sort.Direction.ASC, "createdAt"));
    }

    private NearbyPlaceDto toDto(NearbyPlace place, Double distanceKm) {
        var coordinates = nearbyPlaceRepository.findCoordinatesById(place.getId());
        Locality locality = place.getLocality();
        DataSource ds = place.getDataSource();

        return new NearbyPlaceDto(
                place.getId(),
                place.getPlaceName(),
                place.getPlaceCategory(),
                place.getVerificationStatus(),
                locality != null ? locality.getLocalityCode() : null,
                locality != null ? locality.getLocalityName() : null,
                ds.getSourceCode(),
                ds.getSourceName(),
                ds.getLicenceName(),
                ds.getAttributionText(),
                coordinates.map(GeoPointProjection::getLatitude).orElse(null),
                coordinates.map(GeoPointProjection::getLongitude).orElse(null),
                distanceKm,
                place.getCreatedAt()
        );
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    public record PlaceVerificationTransitionResult(
            NearbyPlaceDto place,
            PlaceVerificationStatus oldStatus,
            PlaceVerificationStatus newStatus
    ) {
    }
}
