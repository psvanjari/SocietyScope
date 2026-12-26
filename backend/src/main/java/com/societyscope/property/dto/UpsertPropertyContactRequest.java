package com.societyscope.property.dto;

import com.societyscope.property.entity.PreferredContactMethod;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpsertPropertyContactRequest(

        @NotBlank(message = "contactName is required")
        @Size(max = 150, message = "contactName cannot exceed 150 characters")
        String contactName,

        @Size(max = 20, message = "phoneNumber cannot exceed 20 characters")
        String phoneNumber,

        @Email(message = "Enter a valid email address")
        @Size(max = 254, message = "email cannot exceed 254 characters")
        String email,

        @NotNull(message = "preferredContactMethod is required")
        PreferredContactMethod preferredContactMethod
) {
}
