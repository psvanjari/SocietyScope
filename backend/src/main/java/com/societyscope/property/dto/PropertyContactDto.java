package com.societyscope.property.dto;

import com.societyscope.property.entity.PreferredContactMethod;

import java.time.Instant;

public record PropertyContactDto(
        Long propertyId,
        String contactName,
        String phoneNumber,
        String email,
        PreferredContactMethod preferredContactMethod,
        Instant createdAt,
        Instant updatedAt
) {
}
