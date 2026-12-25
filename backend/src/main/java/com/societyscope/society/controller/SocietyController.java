
package com.societyscope.society.controller;

import com.societyscope.infrastructure.web.PageResponse;
import com.societyscope.moderation.dto.UpdateCoordinatesRequest;
import com.societyscope.society.dto.CreateSocietyRequest;
import com.societyscope.society.dto.SocietyDto;
import com.societyscope.society.dto.UpdateSocietyRequest;
import com.societyscope.society.service.SocietyService;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@RestController
@RequestMapping("/api/v1/societies")
public class SocietyController {

    private final SocietyService societyService;

    public SocietyController(SocietyService societyService) {
        this.societyService = societyService;
    }

    // CREATE SOCIETY
    @PostMapping
    public ResponseEntity<SocietyDto> createSociety(
            @Valid @RequestBody CreateSocietyRequest request
    ) {

        SocietyDto created =
                societyService.createSociety(request);

        URI location = ServletUriComponentsBuilder
                .fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();

        return ResponseEntity
                .created(location)
                .body(created);
    }

    // LIST SOCIETIES
    @GetMapping
    public ResponseEntity<PageResponse<SocietyDto>> listSocieties(

            @RequestParam(required = false)
            String localityCode,

            @RequestParam(required = false)
            String search,

            @RequestParam(defaultValue = "0")
            int page,

            @RequestParam(defaultValue = "20")
            int size,

            @RequestParam(defaultValue = "societyName")
            String sortBy,

            @RequestParam(defaultValue = "asc")
            String sortDir

    ) {

        PageResponse<SocietyDto> response =
                societyService.listSocieties(
                        localityCode,
                        search,
                        page,
                        size,
                        sortBy,
                        sortDir
                );

        return ResponseEntity.ok(response);
    }

    // GET SOCIETY BY ID
    @GetMapping("/{id}")
    public ResponseEntity<SocietyDto> getSocietyById(
            @PathVariable Long id
    ) {

        SocietyDto response =
                societyService.getSocietyById(id);

        return ResponseEntity.ok(response);
    }

    // UPDATE SOCIETY
    @PatchMapping("/{id}")
    @PreAuthorize("hasAnyRole('MODERATOR', 'ADMIN')")
    public ResponseEntity<SocietyDto> updateSociety(
            @PathVariable Long id,

            @Valid @RequestBody UpdateSocietyRequest request
    ) {

        SocietyDto updated =
                societyService.updateSociety(id, request);

        return ResponseEntity.ok(updated);
    }

    // UPDATE SOCIETY LOCATION
    @PutMapping("/{id}/location")
    @PreAuthorize("hasAnyRole('MODERATOR', 'ADMIN')")
    public ResponseEntity<SocietyDto> updateSocietyLocation(
            @PathVariable Long id,
            @Valid @RequestBody UpdateCoordinatesRequest request
    ) {

        return ResponseEntity.ok(
                societyService.updateSocietyLocation(
                        id,
                        request.latitude(),
                        request.longitude()
                )
        );
    }
}
