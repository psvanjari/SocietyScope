package com.societyscope.property.service;

import com.societyscope.property.entity.ListingStatus;
import com.societyscope.property.entity.Property;

public record PropertyApprovalResult(
        Property property,
        ListingStatus oldStatus
) {
}