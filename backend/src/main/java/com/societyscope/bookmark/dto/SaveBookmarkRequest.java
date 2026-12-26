package com.societyscope.bookmark.dto;

import jakarta.validation.constraints.Size;

public record SaveBookmarkRequest(

        @Size(max = 500, message = "note cannot exceed 500 characters")
        String note
) {
}
