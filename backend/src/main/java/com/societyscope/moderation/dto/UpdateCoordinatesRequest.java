
package com.societyscope.moderation.dto;

import jakarta.validation.constraints.NotNull;

public record UpdateCoordinatesRequest(

        @NotNull
        Double latitude,

        @NotNull
        Double longitude

) {
}
