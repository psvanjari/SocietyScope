
package com.societyscope.property.controller;

import com.societyscope.geospatial.dto.NearbyPlaceDto;
import com.societyscope.geospatial.service.NearbyPlaceService;
import com.societyscope.infrastructure.exception.BusinessValidationException;
import com.societyscope.infrastructure.security.AuthenticatedUser;
import com.societyscope.infrastructure.web.PageResponse;
import com.societyscope.moderation.dto.UpdateCoordinatesRequest;
import com.societyscope.property.dto.AmenityDto;
import com.societyscope.property.dto.CreatePropertyRequest;
import com.societyscope.property.dto.PropertyContactDto;
import com.societyscope.property.dto.PropertyDetailDto;
import com.societyscope.property.dto.PropertySummaryDto;
import com.societyscope.property.dto.UpsertPropertyContactRequest;
import com.societyscope.property.service.PropertyService;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class PropertyController {

    private final PropertyService propertyService;
    private final NearbyPlaceService nearbyPlaceService;

    public PropertyController(
            PropertyService propertyService,
            NearbyPlaceService nearbyPlaceService
    ) {
        this.propertyService = propertyService;
        this.nearbyPlaceService = nearbyPlaceService;
    }

    // GET /api/v1/amenities
    @GetMapping("/amenities")
    public ResponseEntity<List<AmenityDto>> listActiveAmenities() {

        return ResponseEntity.ok(
                propertyService.listActiveAmenities()
        );
    }

    // POST /api/v1/properties
    @PostMapping("/properties")
    public ResponseEntity<PropertyDetailDto> createProperty(
            @Valid @RequestBody CreatePropertyRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {

        if (currentUser == null) {
            throw new AccessDeniedException("Authentication is required");
        }

        PropertyDetailDto createdProperty =
                propertyService.createProperty(request, currentUser.userId());

        URI location = ServletUriComponentsBuilder
                .fromCurrentContextPath()
                .path("/api/v1/properties/{id}")
                .buildAndExpand(createdProperty.id())
                .toUri();

        return ResponseEntity
                .created(location)
                .body(createdProperty);
    }

    // GET /api/v1/properties
    @GetMapping("/properties")
    public ResponseEntity<PageResponse<PropertySummaryDto>> listApprovedProperties(
            @RequestParam(required = false) String localityCode,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDir
    ) {

        return ResponseEntity.ok(
                propertyService.listApprovedProperties(
                        localityCode,
                        page,
                        size,
                        sortBy,
                        sortDir
                )
        );
    }

    // GET /api/v1/properties/mine
    @GetMapping("/properties/mine")
    public ResponseEntity<PageResponse<PropertySummaryDto>> listMyProperties(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDir
    ) {

        if (currentUser == null) {
            throw new AccessDeniedException("Authentication is required");
        }

        return ResponseEntity.ok(
                propertyService.listMyProperties(
                        currentUser.userId(),
                        page,
                        size,
                        sortBy,
                        sortDir
                )
        );
    }

    // GET /api/v1/properties/{id}
    @GetMapping("/properties/{id}")
    public ResponseEntity<PropertyDetailDto> getPropertyById(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {

        return ResponseEntity.ok(
                propertyService.getPropertyById(id, currentUser)
        );
    }

    // GET /api/v1/properties/{id}/nearby-places
    @GetMapping("/properties/{id}/nearby-places")
    public ResponseEntity<PageResponse<NearbyPlaceDto>> listNearbyPlacesForProperty(
            @PathVariable Long id,
            @RequestParam(required = false) Double radiusKm,
            @RequestParam(required = false) String category,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        PropertyDetailDto property = propertyService.getPropertyById(id, currentUser);

        if (property.latitude() == null || property.longitude() == null) {
            throw new BusinessValidationException(
                    "Coordinates are not set for this property."
            );
        }

        return ResponseEntity.ok(
                nearbyPlaceService.searchNearbyPlaces(
                        property.latitude(),
                        property.longitude(),
                        radiusKm,
                        category,
                        page,
                        size
                )
        );
    }

    // PUT /api/v1/properties/{id}/location
    @PutMapping("/properties/{id}/location")
    public ResponseEntity<PropertyDetailDto> updatePropertyLocation(
            @PathVariable Long id,
            @Valid @RequestBody UpdateCoordinatesRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {

        if (currentUser == null) {
            throw new AccessDeniedException("Authentication is required");
        }

        return ResponseEntity.ok(
                propertyService.updatePropertyLocation(
                        id,
                        request.latitude(),
                        request.longitude(),
                        currentUser
                )
        );
    }

    // PUT /api/v1/properties/{id}/contact
    @PutMapping("/properties/{id}/contact")
    public ResponseEntity<PropertyContactDto> upsertPropertyContact(
            @PathVariable Long id,
            @Valid @RequestBody UpsertPropertyContactRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {

        if (currentUser == null) {
            throw new AccessDeniedException("Authentication is required");
        }

        return ResponseEntity.ok(
                propertyService.upsertPropertyContact(id, request, currentUser)
        );
    }

    // GET /api/v1/properties/{id}/contact
    @GetMapping("/properties/{id}/contact")
    public ResponseEntity<PropertyContactDto> getPropertyContact(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {

        if (currentUser == null) {
            throw new AccessDeniedException("Authentication is required");
        }

        return ResponseEntity.ok(
                propertyService.getPropertyContact(id, currentUser)
        );
    }
}
