package com.societyscope.property.dto;

public record AmenityDto(
        Long id,
        String amenityCode,
        String amenityName,
        String category
) {
}