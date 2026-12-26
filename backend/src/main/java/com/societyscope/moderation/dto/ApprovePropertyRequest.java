
package com.societyscope.moderation.dto;

import jakarta.validation.constraints.Size;

public record ApprovePropertyRequest(

        Double latitude,

        Double longitude,

        @Size(max = 1000)
        String reason

) {
}
