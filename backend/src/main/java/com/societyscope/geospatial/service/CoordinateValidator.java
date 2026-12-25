
package com.societyscope.geospatial.service;

import com.societyscope.infrastructure.exception.BusinessValidationException;
import org.springframework.stereotype.Component;

@Component
public class CoordinateValidator {

    /**
     * Validates optional coordinates.
     * Both values may be null, but only one coordinate cannot be supplied.
     */
    public void validateOptional(Double latitude, Double longitude) {

        if (latitude == null && longitude == null) {
            return;
        }

        if (latitude == null || longitude == null) {
            throw new BusinessValidationException(
                    "Latitude and longitude must either both be provided or both be null."
            );
        }

        validateRequired(latitude, longitude);
    }

    /**
     * Validates required WGS84 coordinates.
     */
    public void validateRequired(Double latitude, Double longitude) {

        if (latitude == null || longitude == null) {
            throw new BusinessValidationException(
                    "Both latitude and longitude are required."
            );
        }

        if (!Double.isFinite(latitude) || !Double.isFinite(longitude)) {
            throw new BusinessValidationException(
                    "Latitude and longitude must be finite numbers."
            );
        }

        if (latitude < -90.0 || latitude > 90.0) {
            throw new BusinessValidationException(
                    "Latitude must be between -90 and 90 degrees."
            );
        }

        if (longitude < -180.0 || longitude > 180.0) {
            throw new BusinessValidationException(
                    "Longitude must be between -180 and 180 degrees."
            );
        }
    }
}
