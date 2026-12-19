
package com.societyscope.infrastructure.exception;

import java.time.Instant;
import java.util.List;

import org.springframework.http.HttpStatus;

public record ApiError(
        Instant timestamp,
        int status,
        String error,
        String message,
        String path,
        List<FieldErrorDetail> fieldErrors
) {

    public ApiError {
        fieldErrors = (fieldErrors == null)
                ? List.of()
                : List.copyOf(fieldErrors);
    }

    public record FieldErrorDetail(
            String field,
            String message
    ) {
    }

    public static ApiError of(
            HttpStatus status,
            String message,
            String path
    ) {
        return new ApiError(
                Instant.now(),
                status.value(),
                status.getReasonPhrase(),
                message,
                path,
                List.of()
        );
    }

    public static ApiError validation(
            String message,
            String path,
            List<FieldErrorDetail> fieldErrors
    ) {
        return new ApiError(
                Instant.now(),
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                message,
                path,
                fieldErrors
        );
    }
}
