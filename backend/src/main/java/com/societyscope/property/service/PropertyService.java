
package com.societyscope.property.service;

import com.societyscope.dataimport.service.DataSourceService;
import com.societyscope.geospatial.service.GeographyService;
import com.societyscope.property.dto.*;
import com.societyscope.property.entity.*;
import com.societyscope.property.repository.AmenityRepository;
import com.societyscope.property.repository.PropertyRepository;
import com.societyscope.society.service.SocietyService;
import com.societyscope.infrastructure.web.PageResponse;

// Use the actual exception package in your project.
import com.societyscope.infrastructure.exception.BusinessValidationException;
import com.societyscope.infrastructure.exception.ResourceNotFoundException;
import com.societyscope.infrastructure.security.AuthenticatedUser;

import com.societyscope.user.entity.UserRole;
import com.societyscope.user.service.UserLookupService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class PropertyService {



    private static final int MAX_PAGE_SIZE = 50;

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "id",
            "createdAt",
            "monthlyRentInr",
            "bhk",
            "carpetAreaSqft"
    );

    private final PropertyRepository propertyRepository;
    private final AmenityRepository amenityRepository;
    private final GeographyService geographyService;
    private final SocietyService societyService;
    private final DataSourceService dataSourceService;
    private final UserLookupService userLookupService;

    public PropertyService(
            PropertyRepository propertyRepository,
            AmenityRepository amenityRepository,
            GeographyService geographyService,
            SocietyService societyService,
            DataSourceService dataSourceService,
            UserLookupService userLookupService
    ) {
        this.propertyRepository = propertyRepository;
        this.amenityRepository = amenityRepository;
        this.geographyService = geographyService;
        this.societyService = societyService;
        this.dataSourceService = dataSourceService;
        this.userLookupService = userLookupService;
    }

    // 1. List active amenities
    public List<AmenityDto> listActiveAmenities() {

        return amenityRepository
                .findByIsActiveTrueOrderByAmenityNameAsc()
                .stream()
                .map(amenity -> new AmenityDto(
                        amenity.getId(),
                        amenity.getAmenityCode(),
                        amenity.getAmenityName(),
                        amenity.getCategory()
                ))
                .toList();
    }

    // 2. Create a property submission
    @Transactional
    public PropertyDetailDto createProperty(CreatePropertyRequest request, Long submitterUserId) {

        validateRoomConfiguration(request);
        validateCarpetArea(request);

        // Resolve locality
        var locality = geographyService.requireLocalityByCode(
                request.localityCode().trim()
        );

        // Resolve optional society
        var society = request.societyId() == null
                ? null
                : societyService.requireSocietyById(request.societyId());

        // Society must belong to the selected locality
        if (society != null &&
                !Objects.equals(
                        society.getLocality().getId(),
                        locality.getId()
                )) {
            throw new BusinessValidationException(
                    "Selected society does not belong to the selected locality."
            );
        }

        // Every user-submitted property uses this data source
        var dataSource =
                dataSourceService.requireActiveSourceByCode("USER_SUBMISSION");

        var submitter = userLookupService.requireActiveUserById(submitterUserId);

        // Resolve and validate amenities
        List<Amenity> amenities =
                resolveAmenities(request.amenityCodes());

        // Create property
        Property property = new Property(
                locality,
                society,
                dataSource,
                submitter,
                request.propertyTitle().trim(),
                request.propertyType(),
                request.roomConfiguration(),
                request.bhk(),
                request.carpetAreaStatus(),
                request.carpetAreaSqft(),
                request.monthlyRentInr(),
                request.furnishingStatus(),
                request.tenantPreference(),
                trimToNull(request.description())
        );

        // Attach amenities
        amenities.forEach(property::addAmenity);

        // Save property and its amenity relationships
        Property savedProperty = propertyRepository.save(property);

        // Fetch with required relationships for DTO mapping
        Property detailedProperty = propertyRepository
                .findDetailedById(savedProperty.getId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Created property could not be retrieved."
                ));

        return toDetailDto(detailedProperty);
    }

    // 3. Validate BHK and room configuration
    private void validateRoomConfiguration(CreatePropertyRequest request) {

        if (request.roomConfiguration() == RoomConfiguration.BHK) {

            if (request.bhk() == null) {
                throw new BusinessValidationException(
                        "BHK value is required when room configuration is BHK."
                );
            }

        } else if (request.bhk() != null) {

            throw new BusinessValidationException(
                    "BHK value must be null for non-BHK room configurations."
            );
        }
    }

    // 4. Validate carpet area
    private void validateCarpetArea(CreatePropertyRequest request) {

        if (request.carpetAreaStatus() == CarpetAreaStatus.KNOWN) {

            if (request.carpetAreaSqft() == null ||
                    request.carpetAreaSqft().signum() <= 0) {

                throw new BusinessValidationException(
                        "Carpet area must be greater than zero when its status is KNOWN."
                );
            }

        } else if (request.carpetAreaStatus() == CarpetAreaStatus.UNKNOWN) {

            if (request.carpetAreaSqft() != null) {
                throw new BusinessValidationException(
                        "Carpet area must be null when its status is UNKNOWN."
                );
            }
        }
    }

    // 5. Resolve amenity codes
    private List<Amenity> resolveAmenities(Set<String> amenityCodes) {

        if (amenityCodes == null || amenityCodes.isEmpty()) {
            return List.of();
        }

        Set<String> normalizedCodes = new LinkedHashSet<>();

        for (String code : amenityCodes) {

            if (code == null || code.isBlank()) {
                throw new BusinessValidationException(
                        "Amenity codes cannot contain blank values."
                );
            }

            normalizedCodes.add(code.trim().toLowerCase(Locale.ROOT));
        }

        List<Amenity> amenities =
                amenityRepository.findByAmenityCodeInIgnoreCaseAndIsActiveTrue(
                        normalizedCodes
                );

        Set<String> foundCodes = amenities.stream()
                .map(amenity -> amenity.getAmenityCode()
                        .trim()
                        .toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());

        if (!foundCodes.equals(normalizedCodes)) {

            Set<String> invalidCodes = new LinkedHashSet<>(normalizedCodes);
            invalidCodes.removeAll(foundCodes);

            throw new BusinessValidationException(
                    "Unknown or inactive amenity codes: " + invalidCodes
            );
        }

        return amenities;
    }

    // 6. List approved properties
    public PageResponse<PropertySummaryDto> listApprovedProperties(
            String localityCode,
            int page,
            int size,
            String sortBy,
            String sortDir
    ) {

        Pageable pageable = buildPageable(page, size, sortBy, sortDir);

        Page<Property> propertyPage;

        if (localityCode == null || localityCode.isBlank()) {

            propertyPage =
                    propertyRepository.findByListingStatusAndIsSampleDataFalse(
                            ListingStatus.APPROVED,
                            pageable
                    );

        } else {

            propertyPage =
                    propertyRepository
                            .findByListingStatusAndIsSampleDataFalseAndLocalityLocalityCodeIgnoreCase(
                                    ListingStatus.APPROVED,
                                    localityCode.trim(),
                                    pageable
                            );
        }

        Page<PropertySummaryDto> dtoPage =
                propertyPage.map(this::toSummaryDto);

        return PageResponse.from(dtoPage);
    }

    // 7. Get property details by ID with visibility enforcement
    public PropertyDetailDto getPropertyById(
            Long id,
            AuthenticatedUser viewer
    ) {

        Property property = propertyRepository
                .findDetailedById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Property not found with id: " + id
                ));

        if (!canViewProperty(property, viewer)) {
            throw new ResourceNotFoundException(
                    "Property not found with id: " + id
            );
        }

        return toDetailDto(property);
    }

    private boolean canViewProperty(
            Property property,
            AuthenticatedUser viewer
    ) {

        if (property.getListingStatus() == ListingStatus.APPROVED
                && !property.isSampleData()) {
            return true;
        }

        if (viewer == null) {
            return false;
        }

        boolean isModeratorOrAdmin =
                viewer.role() == UserRole.MODERATOR
                        || viewer.role() == UserRole.ADMIN;

        boolean isSubmitter = property.getSubmittedByUser() != null
                && Objects.equals(
                        property.getSubmittedByUser().getId(),
                        viewer.userId()
                );

        return isModeratorOrAdmin || isSubmitter;
    }

    // 8. Convert Property entity into summary DTO
    private PropertySummaryDto toSummaryDto(Property property) {

        return new PropertySummaryDto(
                property.getId(),
                property.getPropertyTitle(),
                property.getPropertyType(),
                property.getRoomConfiguration(),
                property.getBhk(),
                property.getMonthlyRentInr(),
                property.getCarpetAreaStatus(),
                property.getCarpetAreaSqft(),
                property.getFurnishingStatus(),
                property.getListingStatus(),
                property.getLocality().getLocalityCode(),
                property.getLocality().getLocalityName(),
                property.getSociety() != null
                        ? property.getSociety().getId()
                        : null,
                property.getSociety() != null
                        ? property.getSociety().getSocietyName()
                        : null,
                property.getCreatedAt()
        );
    }

    // 9. Convert Property entity into detail DTO
    private PropertyDetailDto toDetailDto(Property property) {

        PropertySummaryDto summary = toSummaryDto(property);

        List<PropertyAmenityDto> amenities =
                property.getPropertyAmenities()
                        .stream()
                        .map(propertyAmenity -> new PropertyAmenityDto(
                                propertyAmenity.getAmenity().getAmenityCode(),
                                propertyAmenity.getAmenity().getAmenityName(),
                                propertyAmenity.getVerificationStatus()
                        ))
                        .toList();

        return new PropertyDetailDto(
                summary.id(),
                summary.propertyTitle(),
                summary.propertyType(),
                summary.roomConfiguration(),
                summary.bhk(),
                summary.monthlyRentInr(),
                summary.carpetAreaStatus(),
                summary.carpetAreaSqft(),
                summary.furnishingStatus(),
                summary.listingStatus(),
                summary.localityCode(),
                summary.localityName(),
                summary.societyId(),
                summary.societyName(),
                summary.createdAt(),
                property.getTenantPreference(),
                property.getDescription(),
                property.getDataSource().getSourceCode(),
                property.isSampleData(),
                amenities,
                property.getUpdatedAt()
        );
    }

    private Pageable buildPageable(
            int page,
            int size,
            String sortBy,
            String sortDir
    ) {
        if (page < 0) {
            throw new BusinessValidationException(
                    "Page number cannot be negative."
            );
        }

        int pageSize = Math.max(1, Math.min(size, MAX_PAGE_SIZE));

        String field = (sortBy == null || sortBy.isBlank())
                ? "createdAt"
                : sortBy.trim();

        if (!ALLOWED_SORT_FIELDS.contains(field)) {
            throw new BusinessValidationException(
                    "Invalid sort field: " + field
            );
        }

        Sort.Direction direction;

        try {
            direction = (sortDir == null || sortDir.isBlank())
                    ? Sort.Direction.DESC
                    : Sort.Direction.fromString(sortDir);
        } catch (IllegalArgumentException exception) {
            throw new BusinessValidationException(
                    "Invalid sort direction. Use ASC or DESC."
            );
        }

        return PageRequest.of(
                page,
                pageSize,
                Sort.by(direction, field)
        );
    }

    public PageResponse<PropertySummaryDto> listMyProperties(
            Long ownerUserId,
            int page,
            int size,
            String sortBy,
            String sortDir
    ) {
        if (ownerUserId == null) {
            throw new BusinessValidationException("User ID is required.");
        }

        Pageable pageable = buildPageable(page, size, sortBy, sortDir);

        Page<PropertySummaryDto> dtoPage =
                propertyRepository.findBySubmittedByUserId(ownerUserId, pageable)
                        .map(this::toSummaryDto);

        return PageResponse.from(dtoPage);
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank()
                ? null
                : value.trim();
    }
}
