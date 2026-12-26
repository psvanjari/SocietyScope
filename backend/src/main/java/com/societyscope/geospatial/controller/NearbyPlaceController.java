package com.societyscope.geospatial.controller;

import com.societyscope.geospatial.dto.CreateNearbyPlaceRequest;
import com.societyscope.geospatial.dto.NearbyPlaceDto;
import com.societyscope.geospatial.service.NearbyPlaceService;
import com.societyscope.infrastructure.security.AuthenticatedUser;
import com.societyscope.infrastructure.web.PageResponse;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@RestController
@RequestMapping("/api/v1/nearby-places")
public class NearbyPlaceController {

    private final NearbyPlaceService nearbyPlaceService;

    public NearbyPlaceController(NearbyPlaceService nearbyPlaceService) {
        this.nearbyPlaceService = nearbyPlaceService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('MODERATOR', 'ADMIN')")
    public ResponseEntity<NearbyPlaceDto> createNearbyPlace(
            @Valid @RequestBody CreateNearbyPlaceRequest request
    ) {
        NearbyPlaceDto created = nearbyPlaceService.createNearbyPlace(request);

        URI location = ServletUriComponentsBuilder
                .fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();

        return ResponseEntity
                .created(location)
                .body(created);
    }

    @GetMapping
    public ResponseEntity<PageResponse<NearbyPlaceDto>> searchNearbyPlaces(
            @RequestParam Double latitude,
            @RequestParam Double longitude,
            @RequestParam(required = false) Double radiusKm,
            @RequestParam(required = false) String category,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(
                nearbyPlaceService.searchNearbyPlaces(
                        latitude,
                        longitude,
                        radiusKm,
                        category,
                        page,
                        size
                )
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<NearbyPlaceDto> getNearbyPlaceById(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(
                nearbyPlaceService.getNearbyPlaceById(id, currentUser)
        );
    }
}
