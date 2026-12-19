
package com.societyscope.geospatial.service;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import com.societyscope.geospatial.dto.JurisdictionSummaryDto;
import com.societyscope.geospatial.dto.LocalityDto;
import com.societyscope.geospatial.dto.MetropolitanRegionDto;
import com.societyscope.geospatial.entity.AdministrativeJurisdiction;
import com.societyscope.geospatial.entity.Locality;
import com.societyscope.geospatial.entity.MetropolitanRegion;
import com.societyscope.geospatial.repository.LocalityRepository;
import com.societyscope.geospatial.repository.MetropolitanRegionRepository;
import com.societyscope.infrastructure.exception.BusinessValidationException;
import com.societyscope.infrastructure.exception.ResourceNotFoundException;
import com.societyscope.infrastructure.web.PageResponse;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class GeographyService {

    private static final int MIN_PAGE_SIZE = 1;
    private static final int MAX_PAGE_SIZE = 50;

    private static final Map<String, String> SORTABLE_FIELDS = Map.of(
            "localityName", "localityName",
            "localityCode", "localityCode",
            "id", "id"
    );

    private final MetropolitanRegionRepository metropolitanRegionRepository;
    private final LocalityRepository localityRepository;

    public GeographyService(
            MetropolitanRegionRepository metropolitanRegionRepository,
            LocalityRepository localityRepository
    ) {
        this.metropolitanRegionRepository = metropolitanRegionRepository;
        this.localityRepository = localityRepository;
    }

    public List<MetropolitanRegionDto> listRegions() {

        return metropolitanRegionRepository
                .findAllByOrderByRegionNameAsc()
                .stream()
                .map(this::toRegionDto)
                .toList();
    }

    public PageResponse<LocalityDto> listLocalities(
            String regionCode,
            int page,
            int size,
            String sortBy,
            String sortDir
    ) {

        if (page < 0) {
            throw new BusinessValidationException(
                    "Page number cannot be negative"
            );
        }

        // Clamp page size to the supported range.
        int validatedSize = Math.max(
                MIN_PAGE_SIZE,
                Math.min(size, MAX_PAGE_SIZE)
        );

        String sortProperty = sortBy == null
                ? null
                : SORTABLE_FIELDS.get(sortBy);

        if (sortProperty == null) {
            throw new BusinessValidationException(
                    "Unsupported sort field: " + sortBy
            );
        }

        Sort.Direction direction;

        try {
            direction = Sort.Direction.fromString(sortDir);
        } catch (IllegalArgumentException ex) {
            throw new BusinessValidationException(
                    "Sort direction must be either 'asc' or 'desc'"
            );
        }

        PageRequest pageable = PageRequest.of(
                page,
                validatedSize,
                Sort.by(direction, sortProperty)
        );

        String normalizedRegionCode =
                (regionCode == null || regionCode.isBlank())
                        ? null
                        : regionCode.trim();

        Page<Locality> localityPage;

        if (normalizedRegionCode == null) {
            localityPage = localityRepository.findAll(pageable);
        } else {
            localityPage = localityRepository
                    .findByMetropolitanRegionRegionCodeIgnoreCase(
                            normalizedRegionCode,
                            pageable
                    );
        }

        Page<LocalityDto> dtoPage =
                localityPage.map(this::toLocalityDto);

        return PageResponse.from(dtoPage);
    }

    public LocalityDto getLocalityByCode(String localityCode) {

        if (localityCode == null || localityCode.isBlank()) {
            throw new BusinessValidationException(
                    "Locality code cannot be empty"
            );
        }

        String normalizedCode = localityCode.trim();

        Locality locality = localityRepository
                .findByLocalityCodeIgnoreCase(normalizedCode)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Locality not found for code: "
                                        + normalizedCode
                        )
                );

        return toLocalityDto(locality);
    }

    private MetropolitanRegionDto toRegionDto(
            MetropolitanRegion region
    ) {
        return new MetropolitanRegionDto(
                region.getId(),
                region.getRegionCode(),
                region.getRegionName(),
                region.getStateName(),
                region.getCountryCode(),
                region.getCountryName()
        );
    }

    private JurisdictionSummaryDto toJurisdictionDto(
            AdministrativeJurisdiction jurisdiction
    ) {
        if (jurisdiction == null) {
            return null;
        }

        return new JurisdictionSummaryDto(
                jurisdiction.getId(),
                jurisdiction.getJurisdictionCode(),
                jurisdiction.getJurisdictionName(),
                jurisdiction.getJurisdictionType()
        );
    }


    public Locality requireLocalityByCode(String localityCode) {

        if (localityCode == null || localityCode.isBlank()) {
            throw new BusinessValidationException(
                    "Locality code cannot be blank"
            );
        }

        String normalizedCode = localityCode.trim();

        return localityRepository
                .findByLocalityCodeIgnoreCase(normalizedCode)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Locality not found for code: " + normalizedCode
                        )
                );
    }


    private LocalityDto toLocalityDto(Locality locality) {

        MetropolitanRegionDto regionDto =
                toRegionDto(locality.getMetropolitanRegion());

        JurisdictionSummaryDto jurisdictionDto =
                toJurisdictionDto(
                        locality.getAdministrativeJurisdiction()
                );

        return new LocalityDto(
                locality.getId(),
                locality.getLocalityCode(),
                locality.getLocalityName(),
                regionDto,
                jurisdictionDto
        );
    }
}
