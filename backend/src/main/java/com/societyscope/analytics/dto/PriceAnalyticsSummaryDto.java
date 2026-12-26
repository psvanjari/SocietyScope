package com.societyscope.analytics.dto;

import com.societyscope.analytics.entity.TransactionType;

import java.math.BigDecimal;
import java.time.Instant;

public record PriceAnalyticsSummaryDto(
        String scopeType,
        String localityCode,
        String localityName,
        Long societyId,
        String societyName,
        TransactionType transactionType,
        Short bhk,
        long recordCount,
        BigDecimal minPriceInr,
        BigDecimal maxPriceInr,
        BigDecimal avgPriceInr,
        BigDecimal medianPriceInr,
        BigDecimal avgPricePerSqftInr,
        Instant latestObservedAt
) {
}
