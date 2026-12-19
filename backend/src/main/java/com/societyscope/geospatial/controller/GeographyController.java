
package com.societyscope.geospatial.controller;

import java.util.List;

import com.societyscope.geospatial.dto.LocalityDto;
import com.societyscope.geospatial.dto.MetropolitanRegionDto;
import com.societyscope.geospatial.service.GeographyService;
import com.societyscope.infrastructure.web.PageResponse;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class GeographyController {

    private final GeographyService geographyService;

    public GeographyController(GeographyService geographyService) {
        this.geographyService = geographyService;
    }

    @GetMapping("/regions")
    public ResponseEntity<List<MetropolitanRegionDto>> listRegions() {

        return ResponseEntity.ok(
                geographyService.listRegions()
        );
    }

    @GetMapping("/localities")
    public ResponseEntity<PageResponse<LocalityDto>> listLocalities(

            @RequestParam(required = false)
            String regionCode,

            @RequestParam(defaultValue = "0")
            int page,

            @RequestParam(defaultValue = "20")
            int size,

            @RequestParam(defaultValue = "localityName")
            String sortBy,

            @RequestParam(defaultValue = "asc")
            String sortDir

    ) {

        return ResponseEntity.ok(
                geographyService.listLocalities(
                        regionCode,
                        page,
                        size,
                        sortBy,
                        sortDir
                )
        );
    }

    @GetMapping("/localities/{localityCode}")
    public ResponseEntity<LocalityDto> getLocalityByCode(
            @PathVariable String localityCode
    ) {

        return ResponseEntity.ok(
                geographyService.getLocalityByCode(localityCode)
        );
    }
}
