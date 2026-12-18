
package com.societyscope.society.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CreateSocietyRequest(

        @NotBlank(message = "localityCode is required")
        @Size(max = 50, message = "localityCode cannot exceed 50 characters")
        String localityCode,

        @NotBlank(message = "societyName is required")
        @Size(max = 200, message = "societyName cannot exceed 200 characters")
        String societyName,

        @DecimalMin(
                value = "0.0",
                inclusive = true,
                message = "coordinateAccuracyM cannot be negative"
        )
        @Digits(
                integer = 8,
                fraction = 2,
                message = "coordinateAccuracyM must have at most 8 integer digits and 2 decimal places"
        )
        BigDecimal coordinateAccuracyM

) {
}
