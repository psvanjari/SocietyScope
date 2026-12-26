package com.societyscope.search.controller;

import com.societyscope.infrastructure.web.PageResponse;
import com.societyscope.property.entity.FurnishingStatus;
import com.societyscope.property.entity.PropertyType;
import com.societyscope.property.entity.RoomConfiguration;
import com.societyscope.property.entity.TenantPreference;
import com.societyscope.search.dto.PropertySearchResultDto;
import com.societyscope.search.service.PropertySearchService;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

@RestController
@RequestMapping("/api/v1/search")
public class PropertySearchController {

    private final PropertySearchService propertySearchService;

    public PropertySearchController(PropertySearchService propertySearchService) {
        this.propertySearchService = propertySearchService;
    }

    @GetMapping("/properties")
    public ResponseEntity<PageResponse<PropertySearchResultDto>> searchProperties(
            @RequestParam(required = false) String localityCode,
            @RequestParam(required = false) BigDecimal minRentInr,
            @RequestParam(required = false) BigDecimal maxRentInr,
            @RequestParam(required = false) PropertyType propertyType,
            @RequestParam(required = false) RoomConfiguration roomConfiguration,
            @RequestParam(required = false) Short bhk,
            @RequestParam(required = false) FurnishingStatus furnishingStatus,
            @RequestParam(required = false) TenantPreference tenantPreference,
            @RequestParam(required = false) Double latitude,
            @RequestParam(required = false) Double longitude,
            @RequestParam(required = false) Double radiusKm,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String sortBy,
            @RequestParam(required = false) String sortDir
    ) {
        return ResponseEntity.ok(
                propertySearchService.searchProperties(
                        localityCode,
                        minRentInr,
                        maxRentInr,
                        propertyType,
                        roomConfiguration,
                        bhk,
                        furnishingStatus,
                        tenantPreference,
                        latitude,
                        longitude,
                        radiusKm,
                        page,
                        size,
                        sortBy,
                        sortDir
                )
        );
    }
}
