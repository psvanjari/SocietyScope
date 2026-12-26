
package com.societyscope.society.service;

import com.societyscope.geospatial.entity.Locality;
import com.societyscope.geospatial.service.CoordinateValidator;
import com.societyscope.geospatial.service.GeographyService;
import com.societyscope.infrastructure.exception.BusinessValidationException;
import com.societyscope.infrastructure.exception.ConflictException;
import com.societyscope.infrastructure.exception.ResourceNotFoundException;
import com.societyscope.infrastructure.web.PageResponse;
import com.societyscope.society.dto.CreateSocietyRequest;
import com.societyscope.society.dto.SocietyDto;
import com.societyscope.society.dto.UpdateSocietyRequest;
import com.societyscope.society.entity.Society;
import com.societyscope.society.entity.VerificationStatus;
import com.societyscope.society.repository.SocietyRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

@Service
@Transactional(readOnly = true)
public class SocietyService {

    private final SocietyRepository societyRepository;
    private final GeographyService geographyService;
    private final CoordinateValidator coordinateValidator;

    private static final Set<String> ALLOWED_SORT_FIELDS =
            Set.of("societyName", "id", "createdAt");

    public SocietyService(
            SocietyRepository societyRepository,
            GeographyService geographyService,
            CoordinateValidator coordinateValidator
    ) {
        this.societyRepository = societyRepository;
        this.geographyService = geographyService;
        this.coordinateValidator=coordinateValidator;
    }

    // CREATE SOCIETY
    @Transactional
    public SocietyDto createSociety(CreateSocietyRequest request) {

        String localityCode = normalizeRequired(
                request.localityCode(), "localityCode"
        );

        String societyName = normalizeRequired(
                request.societyName(), "societyName"
        );

        Locality locality =
                geographyService.requireLocalityByCode(localityCode);

        boolean alreadyExists =
                societyRepository.existsByLocalityIdAndSocietyNameIgnoreCase(
                        locality.getId(),
                        societyName
                );

        if (alreadyExists) {
            throw new ConflictException(
                    "A society with this name already exists in the selected locality."
            );
        }

        Society society = new Society(
                locality,
                societyName,
                request.coordinateAccuracyM()
        );

        Society savedSociety = societyRepository.save(society);

        return toDto(savedSociety);
    }

    @Transactional(readOnly = true)
    public Society requireSocietyById(Long id) {

        if (id == null) {
            throw new BusinessValidationException(
                    "Society ID cannot be null."
            );
        }

        return societyRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Society not found with id: " + id
                ));
    }

    // LIST SOCIETIES
    public PageResponse<SocietyDto> listSocieties(
            String localityCode,
            String search,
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

        int pageSize = Math.max(1, Math.min(size, 50));

        String normalizedSortBy =
                sortBy == null || sortBy.isBlank()
                        ? "societyName"
                        : sortBy.trim();

        if (!ALLOWED_SORT_FIELDS.contains(normalizedSortBy)) {
            throw new BusinessValidationException(
                    "Unsupported sort field: " + normalizedSortBy
            );
        }

        Sort.Direction direction;

        try {
            direction = Sort.Direction.fromString(
                    sortDir == null || sortDir.isBlank()
                            ? "asc"
                            : sortDir
            );
        } catch (IllegalArgumentException exception) {
            throw new BusinessValidationException(
                    "Invalid sort direction. Use 'asc' or 'desc'."
            );
        }

        Pageable pageable = PageRequest.of(
                page,
                pageSize,
                Sort.by(direction, normalizedSortBy)
        );

        String normalizedLocalityCode =
                normalizeOptional(localityCode);

        String normalizedSearch =
                normalizeOptional(search);

        Page<Society> societyPage;

        if (normalizedLocalityCode != null
                && normalizedSearch != null) {

            societyPage =
                    societyRepository
                            .findByLocalityLocalityCodeIgnoreCaseAndSocietyNameContainingIgnoreCase(
                                    normalizedLocalityCode,
                                    normalizedSearch,
                                    pageable
                            );

        } else if (normalizedLocalityCode != null) {

            societyPage =
                    societyRepository
                            .findByLocalityLocalityCodeIgnoreCase(
                                    normalizedLocalityCode,
                                    pageable
                            );

        } else if (normalizedSearch != null) {

            societyPage =
                    societyRepository
                            .findBySocietyNameContainingIgnoreCase(
                                    normalizedSearch,
                                    pageable
                            );

        } else {

            societyPage = societyRepository.findAll(pageable);
        }

        Page<SocietyDto> dtoPage =
                societyPage.map(this::toDto);

        return PageResponse.from(dtoPage);
    }

    // GET SOCIETY BY ID
    public SocietyDto getSocietyById(Long id) {

        Society society = societyRepository
                .findWithDetailsById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Society not found with id: " + id
                ));

        return toDto(society);
    }

    // UPDATE SOCIETY
    @Transactional
    public SocietyDto updateSociety(
            Long id,
            UpdateSocietyRequest request
    ) {

        Society society = societyRepository
                .findWithDetailsById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Society not found with id: " + id
                ));

        String localityCode = normalizeRequired(
                request.localityCode(), "localityCode"
        );

        String societyName = normalizeRequired(
                request.societyName(), "societyName"
        );

        Locality newLocality =
                geographyService.requireLocalityByCode(localityCode);

        boolean localityChanged =
                !society.getLocality().getId()
                        .equals(newLocality.getId());

        boolean nameChanged =
                !society.getSocietyName()
                        .equalsIgnoreCase(societyName);

        if (localityChanged || nameChanged) {

            boolean alreadyExists =
                    societyRepository
                            .existsByLocalityIdAndSocietyNameIgnoreCase(
                                    newLocality.getId(),
                                    societyName
                            );

            if (alreadyExists) {
                throw new ConflictException(
                        "A society with this name already exists in the selected locality."
                );
            }
        }

        society.updateDetails(
                newLocality,
                societyName,
                request.coordinateAccuracyM()
        );

        // Flush so that @PreUpdate runs before creating the response.
        societyRepository.flush();

        return toDto(society);
    }

    // ENTITY TO DTO MAPPING
    private SocietyDto toDto(Society society) {
        var coordinates = societyRepository.findCoordinatesById(society.getId());

        Locality locality = society.getLocality();

        String jurisdictionCode =
                locality.getAdministrativeJurisdiction() == null
                        ? null
                        : locality.getAdministrativeJurisdiction()
                        .getJurisdictionCode();

        return new SocietyDto(
                society.getId(),
                society.getSocietyName(),
                society.getVerificationStatus(),
                society.getCoordinateAccuracyM(),
                locality.getLocalityCode(),
                locality.getLocalityName(),
                jurisdictionCode,
                locality.getMetropolitanRegion().getRegionCode(),
                society.getCreatedAt(),
                society.getUpdatedAt(),
                coordinates.map(point -> point.getLatitude()).orElse(null),
                coordinates.map(point -> point.getLongitude()).orElse(null)
        );
    }

    // INPUT NORMALIZATION
    private String normalizeRequired(String value, String fieldName) {

        if (value == null || value.isBlank()) {
            throw new BusinessValidationException(
                    fieldName + " cannot be blank."
            );
        }

        return value.trim();
    }

    private String normalizeOptional(String value) {

        if (value == null || value.isBlank()) {
            return null;
        }

        return value.trim();
    }

    public PageResponse<SocietyDto> listSocietiesByStatus(
            VerificationStatus status,
            int page,
            int size,
            String sortBy,
            String sortDir
    ) {
        if (status == null) {
            throw new BusinessValidationException(
                    "Verification status is required."
            );
        }

        if (page < 0) {
            throw new BusinessValidationException(
                    "Page number cannot be negative."
            );
        }

        int pageSize = Math.max(1, Math.min(size, 50));

        String field = sortBy == null || sortBy.isBlank()
                ? "createdAt"
                : sortBy.trim();

        if (!ALLOWED_SORT_FIELDS.contains(field)) {
            throw new BusinessValidationException(
                    "Unsupported sort field: " + field
            );
        }

        Sort.Direction direction;

        try {
            direction = Sort.Direction.fromString(
                    sortDir == null || sortDir.isBlank()
                            ? "desc"
                            : sortDir
            );
        } catch (IllegalArgumentException exception) {
            throw new BusinessValidationException(
                    "Invalid sort direction. Use ASC or DESC."
            );
        }

        Pageable pageable = PageRequest.of(
                page, pageSize, Sort.by(direction, field)
        );

        return PageResponse.from(
                societyRepository.findByVerificationStatus(status, pageable)
                        .map(this::toDto)
        );
    }

    @Transactional
    public SocietyDto updateSocietyLocation(
            Long societyId,
            Double latitude,
            Double longitude
    ) {
        coordinateValidator.validateRequired(latitude, longitude);

        // Confirm that the society exists.
        requireSocietyById(societyId);

        int updated = societyRepository.updateLocation(
                societyId,
                longitude,
                latitude
        );

        if (updated != 1) {
            throw new ResourceNotFoundException(
                    "Society not found with id: " + societyId
            );
        }

        // Native update clears the persistence context. Reload the entity.
        Society updatedSociety = requireSocietyById(societyId);

        return toDto(updatedSociety);
    }

    @Transactional
    public VerificationTransitionResult verifySocietyForModeration(Long societyId) {
        Society society = requireSocietyById(societyId);
        VerificationStatus oldStatus = society.getVerificationStatus();

        society.verify();
        Society savedSociety = societyRepository.save(society);

        return new VerificationTransitionResult(savedSociety, oldStatus);
    }

    @Transactional
    public VerificationTransitionResult rejectSocietyForModeration(Long societyId) {
        Society society = requireSocietyById(societyId);
        VerificationStatus oldStatus = society.getVerificationStatus();

        society.reject();
        Society savedSociety = societyRepository.save(society);

        return new VerificationTransitionResult(savedSociety, oldStatus);
    }

    public record VerificationTransitionResult(
            Society society,
            VerificationStatus oldStatus
    ) {
    }
}
