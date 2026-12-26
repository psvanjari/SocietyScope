package com.societyscope.search.service;

import com.societyscope.geospatial.service.CoordinateValidator;
import com.societyscope.infrastructure.exception.BusinessValidationException;
import com.societyscope.infrastructure.web.PageResponse;
import com.societyscope.property.entity.FurnishingStatus;
import com.societyscope.property.entity.PropertyType;
import com.societyscope.property.entity.RoomConfiguration;
import com.societyscope.property.entity.TenantPreference;
import com.societyscope.search.dto.PropertySearchFilter;
import com.societyscope.search.dto.PropertySearchResultDto;
import com.societyscope.search.repository.PropertySearchRepository;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Set;

@Service
@Transactional(readOnly = true)
public class PropertySearchService {

    public static final double DEFAULT_RADIUS_KM = 5.0;
    public static final double MAX_RADIUS_KM = 50.0;
    private static final int MAX_PAGE_SIZE = 50;

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "distanceKm",
            "monthlyRentInr",
            "bhk",
            "carpetAreaSqft",
            "createdAt",
            "id"
    );

    private final PropertySearchRepository propertySearchRepository;
    private final CoordinateValidator coordinateValidator;

    public PropertySearchService(
            PropertySearchRepository propertySearchRepository,
            CoordinateValidator coordinateValidator
    ) {
        this.propertySearchRepository = propertySearchRepository;
        this.coordinateValidator = coordinateValidator;
    }

    public PageResponse<PropertySearchResultDto> searchProperties(
            String localityCode,
            BigDecimal minRentInr,
            BigDecimal maxRentInr,
            PropertyType propertyType,
            RoomConfiguration roomConfiguration,
            Short bhk,
            FurnishingStatus furnishingStatus,
            TenantPreference tenantPreference,
            Double latitude,
            Double longitude,
            Double radiusKm,
            int page,
            int size,
            String sortBy,
            String sortDir
    ) {
        coordinateValidator.validateOptional(latitude, longitude);
        Double effectiveRadiusKm = resolveRadiusKm(latitude, radiusKm);

        validateRentAndBhk(minRentInr, maxRentInr, bhk);

        boolean hasSpatialCriteria = effectiveRadiusKm != null;
        Pageable pageable = buildPageable(page, size, sortBy, sortDir, hasSpatialCriteria);

        String normalizedLocality =
                localityCode == null || localityCode.isBlank()
                        ? null
                        : localityCode.trim().toUpperCase(Locale.ROOT);

        PropertySearchFilter filter = new PropertySearchFilter(
                normalizedLocality,
                minRentInr,
                maxRentInr,
                propertyType,
                roomConfiguration,
                bhk,
                furnishingStatus,
                tenantPreference,
                latitude,
                longitude,
                effectiveRadiusKm
        );

        return PageResponse.from(
                propertySearchRepository.searchApprovedProperties(filter, pageable)
        );
    }

    private Double resolveRadiusKm(Double latitude, Double radiusKm) {
        if (radiusKm != null && latitude == null) {
            throw new BusinessValidationException(
                    "Both latitude and longitude are required when radiusKm is specified."
            );
        }

        if (radiusKm != null && (!Double.isFinite(radiusKm) || radiusKm <= 0.0 || radiusKm > MAX_RADIUS_KM)) {
            throw new BusinessValidationException(
                    "radiusKm must be greater than 0 and at most " + MAX_RADIUS_KM + " km."
            );
        }

        if (latitude != null) {
            return radiusKm != null ? radiusKm : DEFAULT_RADIUS_KM;
        }

        return null;
    }

    private void validateRentAndBhk(BigDecimal minRentInr, BigDecimal maxRentInr, Short bhk) {
        if (minRentInr != null && minRentInr.signum() <= 0) {
            throw new BusinessValidationException("minRentInr must be greater than zero.");
        }

        if (maxRentInr != null && maxRentInr.signum() <= 0) {
            throw new BusinessValidationException("maxRentInr must be greater than zero.");
        }

        if (minRentInr != null && maxRentInr != null && minRentInr.compareTo(maxRentInr) > 0) {
            throw new BusinessValidationException("minRentInr cannot exceed maxRentInr.");
        }

        if (bhk != null && bhk <= 0) {
            throw new BusinessValidationException("bhk must be greater than zero.");
        }
    }

    private Pageable buildPageable(
            int page,
            int size,
            String sortBy,
            String sortDir,
            boolean hasSpatialCriteria
    ) {
        if (page < 0) {
            throw new BusinessValidationException("Page number cannot be negative.");
        }

        int pageSize = Math.max(1, Math.min(size, MAX_PAGE_SIZE));

        String field = (sortBy == null || sortBy.isBlank())
                ? (hasSpatialCriteria ? "distanceKm" : "createdAt")
                : sortBy.trim();

        if (!ALLOWED_SORT_FIELDS.contains(field)) {
            throw new BusinessValidationException("Invalid sort field: " + field);
        }

        if ("distanceKm".equals(field) && !hasSpatialCriteria) {
            throw new BusinessValidationException(
                    "Sorting by distanceKm requires latitude and longitude."
            );
        }

        Sort.Direction direction;
        if (sortDir == null || sortDir.isBlank()) {
            direction = "distanceKm".equals(field) ? Sort.Direction.ASC : Sort.Direction.DESC;
        } else {
            try {
                direction = Sort.Direction.fromString(sortDir.trim());
            } catch (IllegalArgumentException exception) {
                throw new BusinessValidationException(
                        "Invalid sort direction. Use ASC or DESC."
                );
            }
        }

        return PageRequest.of(page, pageSize, Sort.by(direction, field));
    }
}
