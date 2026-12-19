
package com.societyscope.geospatial.dto;

public record MetropolitanRegionDto(
        Long id,
        String regionCode,
        String regionName,
        String stateName,
        String countryCode,
        String countryName
) {
}
