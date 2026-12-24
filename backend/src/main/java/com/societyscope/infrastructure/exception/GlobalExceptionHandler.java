
package com.societyscope.infrastructure.exception;

import java.util.List;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log =
            LoggerFactory.getLogger(GlobalExceptionHandler.class);


    // ---------------------------------------------------------
    // 1. Resource not found -> 404
    // ---------------------------------------------------------

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiError> handleResourceNotFound(
            ResourceNotFoundException ex,
            HttpServletRequest request
    ) {

        log.debug(
                "Resource not found on path={}: {}",
                request.getRequestURI(),
                ex.getMessage()
        );

        ApiError error = ApiError.of(
                HttpStatus.NOT_FOUND,
                ex.getMessage(),
                request.getRequestURI()
        );

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(error);
    }


    // ---------------------------------------------------------
    // 2. Conflict -> 409
    // ---------------------------------------------------------

    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<ApiError> handleConflict(
            ConflictException ex,
            HttpServletRequest request
    ) {

        log.warn(
                "Conflict on path={}: {}",
                request.getRequestURI(),
                ex.getMessage()
        );

        ApiError error = ApiError.of(
                HttpStatus.CONFLICT,
                ex.getMessage(),
                request.getRequestURI()
        );

        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(error);
    }


    // ---------------------------------------------------------
    // 3. Business validation -> 400
    // ---------------------------------------------------------

    @ExceptionHandler(BusinessValidationException.class)
    public ResponseEntity<ApiError> handleBusinessValidation(
            BusinessValidationException ex,
            HttpServletRequest request
    ) {

        log.warn(
                "Business validation failed on path={}: {}",
                request.getRequestURI(),
                ex.getMessage()
        );

        ApiError error = ApiError.of(
                HttpStatus.BAD_REQUEST,
                ex.getMessage(),
                request.getRequestURI()
        );

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(error);
    }


    // ---------------------------------------------------------
    // 4. DTO field validation -> 400
    // ---------------------------------------------------------

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex,
            HttpServletRequest request
    ) {

        List<ApiError.FieldErrorDetail> fieldErrors =
                ex.getBindingResult()
                        .getFieldErrors()
                        .stream()
                        .map(fe -> new ApiError.FieldErrorDetail(
                                fe.getField(),
                                fe.getDefaultMessage() != null
                                        ? fe.getDefaultMessage()
                                        : "Invalid value"
                        ))
                        .sorted(
                                java.util.Comparator.comparing(
                                        ApiError.FieldErrorDetail::field
                                )
                        )
                        .toList();

        ApiError error = ApiError.validation(
                "Validation failed for one or more fields",
                request.getRequestURI(),
                fieldErrors
        );

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(error);
    }


    // ---------------------------------------------------------
    // 5. Constraint violations -> 400
    // ---------------------------------------------------------

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiError> handleConstraintViolation(
            ConstraintViolationException ex,
            HttpServletRequest request
    ) {

        List<ApiError.FieldErrorDetail> fieldErrors =
                ex.getConstraintViolations()
                        .stream()
                        .map(cv -> new ApiError.FieldErrorDetail(
                                cv.getPropertyPath().toString(),
                                cv.getMessage()
                        ))
                        .sorted(
                                java.util.Comparator.comparing(
                                        ApiError.FieldErrorDetail::field
                                )
                        )
                        .toList();

        ApiError error = ApiError.validation(
                "Validation failed for one or more fields",
                request.getRequestURI(),
                fieldErrors
        );

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(error);
    }


    // ---------------------------------------------------------
    // 6. Malformed JSON -> 400
    // ---------------------------------------------------------

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleMessageNotReadable(
            HttpMessageNotReadableException ex,
            HttpServletRequest request
    ) {

        ApiError error = ApiError.of(
                HttpStatus.BAD_REQUEST,
                "Malformed JSON request body or invalid field format",
                request.getRequestURI()
        );

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(error);
    }


    // ---------------------------------------------------------
    // 7. Request parameter type mismatch -> 400
    // ---------------------------------------------------------

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiError> handleTypeMismatch(
            MethodArgumentTypeMismatchException ex,
            HttpServletRequest request
    ) {

        String message =
                "Invalid value for parameter '" + ex.getName() + "'";

        ApiError error = ApiError.of(
                HttpStatus.BAD_REQUEST,
                message,
                request.getRequestURI()
        );

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(error);
    }


    // ---------------------------------------------------------
    // 8. Unknown endpoint/resource -> 404
    // ---------------------------------------------------------

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiError> handleNoResourceFound(
            NoResourceFoundException ex,
            HttpServletRequest request
    ) {

        ApiError error = ApiError.of(
                HttpStatus.NOT_FOUND,
                "Endpoint or resource not found",
                request.getRequestURI()
        );

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(error);
    }


    // ---------------------------------------------------------
    // 9. Database integrity violation -> 409
    // ---------------------------------------------------------

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiError> handleDataIntegrityViolation(
            DataIntegrityViolationException ex,
            HttpServletRequest request
    ) {

        Throwable cause = ex.getMostSpecificCause();

        log.warn(
                "Database integrity violation on path={}: {}",
                request.getRequestURI(),
                cause != null ? cause.getMessage() : ex.getMessage()
        );

        ApiError error = ApiError.of(
                HttpStatus.CONFLICT,
                "Operation violates data integrity constraints",
                request.getRequestURI()
        );

        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(error);
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ApiError> handleAuthenticationException(
            AuthenticationException ex,
            HttpServletRequest request
    ) {
        ApiError error = ApiError.of(
                HttpStatus.UNAUTHORIZED,
                "Invalid email or password",
                request.getRequestURI()
        );

        return ResponseEntity
                .status(HttpStatus.UNAUTHORIZED)
                .body(error);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiError> handleAccessDenied(
            AccessDeniedException ex,
            HttpServletRequest request
    ) {
        ApiError error = ApiError.of(
                HttpStatus.FORBIDDEN,
                "You do not have permission to access this resource",
                request.getRequestURI()
        );

        return ResponseEntity
                .status(HttpStatus.FORBIDDEN)
                .body(error);
    }


    // ---------------------------------------------------------
    // 10. Unexpected exception -> 500
    // ---------------------------------------------------------

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleUnexpectedException(
            Exception ex,
            HttpServletRequest request
    ) {

        log.error(
                "Unhandled exception on path={}",
                request.getRequestURI(),
                ex
        );

        ApiError error = ApiError.of(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "An unexpected internal error occurred",
                request.getRequestURI()
        );

        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(error);
    }
}
