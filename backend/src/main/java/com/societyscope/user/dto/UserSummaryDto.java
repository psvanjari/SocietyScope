package com.societyscope.user.dto;

import com.societyscope.user.entity.AccountStatus;
import com.societyscope.user.entity.UserRole;

import java.time.Instant;

public record UserSummaryDto(
        Long id,
        String fullName,
        String email,
        UserRole role,
        AccountStatus accountStatus,
        Instant emailVerifiedAt
) {
}