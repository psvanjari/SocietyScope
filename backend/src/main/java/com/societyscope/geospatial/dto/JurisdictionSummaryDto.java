
package com.societyscope.geospatial.dto;

import com.societyscope.geospatial.entity.JurisdictionType;

public record JurisdictionSummaryDto(
        Long id,
        String jurisdictionCode,
        String jurisdictionName,
        JurisdictionType jurisdictionType
) {
}
