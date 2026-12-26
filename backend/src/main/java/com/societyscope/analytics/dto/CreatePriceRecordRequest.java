package com.societyscope.analytics.dto;

import com.societyscope.analytics.entity.TransactionType;
import com.societyscope.property.entity.CarpetAreaStatus;
import com.societyscope.property.entity.RoomConfiguration;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.Instant;

public record CreatePriceRecordRequest(

        @NotBlank(message = "localityCode is required")
        String localityCode,

        Long societyId,

        @NotBlank(message = "sourceCode is required")
        String sourceCode,

        @NotNull(message = "transactionType is required")
        TransactionType transactionType,

        @NotNull(message = "priceInr is required")
        @DecimalMin(value = "0.01", message = "priceInr must be greater than zero")
        BigDecimal priceInr,

        @NotNull(message = "areaStatus is required")
        CarpetAreaStatus areaStatus,

        @DecimalMin(value = "0.01", message = "areaSqft must be greater than zero")
        BigDecimal areaSqft,

        RoomConfiguration roomConfiguration,

        @Positive(message = "bhk must be positive")
        Short bhk,

        @NotNull(message = "observedAt is required")
        Instant observedAt

) {
}
