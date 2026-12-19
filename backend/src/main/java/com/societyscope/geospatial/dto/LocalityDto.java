
package com.societyscope.geospatial.dto;

public record LocalityDto(
        Long id,
        String localityCode,
        String localityName,
        MetropolitanRegionDto region,
        JurisdictionSummaryDto jurisdiction
) {
}
