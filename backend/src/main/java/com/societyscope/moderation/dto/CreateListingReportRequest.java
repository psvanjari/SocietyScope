
package com.societyscope.moderation.dto;

import com.societyscope.moderation.entity.ReportReason;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateListingReportRequest(

        @NotNull
        ReportReason reportReason,

        @Size(max = 2000)
        String description

) {
}
