package com.societyscope.analytics.repository;

import com.societyscope.analytics.dto.PriceAnalyticsSummaryDto;
import com.societyscope.analytics.entity.TransactionType;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;

@Repository
public class PriceAnalyticsRepository {

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public PriceAnalyticsRepository(NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public PriceAnalyticsSummaryDto summarizeByLocality(
            Long localityId,
            String localityCode,
            String localityName,
            TransactionType transactionType,
            Short bhk
    ) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("scopeId", localityId)
                .addValue("transactionType", transactionType.name());

        return executeSummary(
                "LOCALITY",
                localityCode,
                localityName,
                null,
                null,
                "pr.locality_id = :scopeId",
                transactionType,
                bhk,
                params
        );
    }

    public PriceAnalyticsSummaryDto summarizeBySociety(
            Long societyId,
            String societyName,
            String localityCode,
            String localityName,
            TransactionType transactionType,
            Short bhk
    ) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("scopeId", societyId)
                .addValue("transactionType", transactionType.name());

        return executeSummary(
                "SOCIETY",
                localityCode,
                localityName,
                societyId,
                societyName,
                "pr.society_id = :scopeId",
                transactionType,
                bhk,
                params
        );
    }

    private PriceAnalyticsSummaryDto executeSummary(
            String scopeType,
            String localityCode,
            String localityName,
            Long societyId,
            String societyName,
            String scopePredicate,
            TransactionType transactionType,
            Short bhk,
            MapSqlParameterSource params
    ) {
        StringBuilder sql = new StringBuilder("""
                SELECT
                    COUNT(*)::bigint AS record_count,
                    MIN(pr.price_inr) AS min_price_inr,
                    MAX(pr.price_inr) AS max_price_inr,
                    ROUND(AVG(pr.price_inr)::numeric, 2) AS avg_price_inr,
                    ROUND((PERCENTILE_CONT(0.5) WITHIN GROUP (ORDER BY pr.price_inr))::numeric, 2) AS median_price_inr,
                    ROUND(
                        (AVG(pr.price_inr / pr.area_sqft)
                            FILTER (WHERE pr.area_status = 'KNOWN' AND pr.area_sqft > 0))::numeric,
                        2
                    ) AS avg_price_per_sqft_inr,
                    MAX(pr.observed_at) AS latest_observed_at
                FROM price_records pr
                WHERE %s
                  AND pr.transaction_type = :transactionType
                  AND pr.verification_status = 'VERIFIED'
                  AND pr.is_sample_data = FALSE
                """.formatted(scopePredicate));

        if (bhk != null) {
            sql.append(" AND pr.room_configuration = 'BHK' AND pr.bhk = :bhk ");
            params.addValue("bhk", bhk);
        }

        return jdbcTemplate.queryForObject(sql.toString(), params, (rs, rowNum) -> {
            long recordCount = rs.getLong("record_count");
            Timestamp latestTs = rs.getTimestamp("latest_observed_at");
            Instant latestObservedAt = latestTs != null ? latestTs.toInstant() : null;

            return new PriceAnalyticsSummaryDto(
                    scopeType,
                    localityCode,
                    localityName,
                    societyId,
                    societyName,
                    transactionType,
                    bhk,
                    recordCount,
                    rs.getBigDecimal("min_price_inr"),
                    rs.getBigDecimal("max_price_inr"),
                    rs.getBigDecimal("avg_price_inr"),
                    rs.getBigDecimal("median_price_inr"),
                    rs.getBigDecimal("avg_price_per_sqft_inr"),
                    latestObservedAt
            );
        });
    }
}
