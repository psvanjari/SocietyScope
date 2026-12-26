package com.societyscope.search.dto;

import com.societyscope.property.entity.FurnishingStatus;
import com.societyscope.property.entity.PropertyType;
import com.societyscope.property.entity.RoomConfiguration;
import com.societyscope.property.entity.TenantPreference;

import java.math.BigDecimal;

public record PropertySearchFilter(
        String localityCode,
        BigDecimal minRentInr,
        BigDecimal maxRentInr,
        PropertyType propertyType,
        RoomConfiguration roomConfiguration,
        Short bhk,
        FurnishingStatus furnishingStatus,
        TenantPreference tenantPreference,
        Double latitude,
        Double longitude,
        Double radiusKm
) {
    public boolean hasRadiusCriteria() {
        return latitude != null && longitude != null && radiusKm != null;
    }
}
