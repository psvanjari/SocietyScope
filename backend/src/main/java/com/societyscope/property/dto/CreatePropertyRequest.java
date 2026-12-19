package com.societyscope.property.dto;

import com.societyscope.property.entity.*;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.util.Set;

public record CreatePropertyRequest(

        @NotBlank
        String localityCode,

        Long societyId,

        @NotBlank
        @Size(max = 200)
        String propertyTitle,

        @NotNull
        PropertyType propertyType,

        @NotNull
        RoomConfiguration roomConfiguration,

        @Min(1)
        @Max(20)
        Short bhk,

        @NotNull
        CarpetAreaStatus carpetAreaStatus,

        @DecimalMin(value = "0.0", inclusive = false)
        @Digits(integer = 8, fraction = 2)
        BigDecimal carpetAreaSqft,

        @NotNull
        @DecimalMin(value = "0.0", inclusive = false)
        @Digits(integer = 10, fraction = 2)
        BigDecimal monthlyRentInr,

        FurnishingStatus furnishingStatus,

        TenantPreference tenantPreference,

        @Size(max = 2000)
        String description,

        Set<String> amenityCodes

) {
}