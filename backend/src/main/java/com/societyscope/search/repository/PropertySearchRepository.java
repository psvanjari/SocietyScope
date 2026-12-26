package com.societyscope.search.repository;

import com.societyscope.property.entity.CarpetAreaStatus;
import com.societyscope.property.entity.FurnishingStatus;
import com.societyscope.property.entity.ListingStatus;
import com.societyscope.property.entity.PropertyType;
import com.societyscope.property.entity.RoomConfiguration;
import com.societyscope.property.entity.TenantPreference;
import com.societyscope.search.dto.PropertySearchFilter;
import com.societyscope.search.dto.PropertySearchResultDto;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.Map;

@Repository
public class PropertySearchRepository {

    private static final Map<String, String> SORT_COLUMN_MAP = Map.of(
            "distanceKm", "distance_km",
            "monthlyRentInr", "p.monthly_rent_inr",
            "bhk", "p.bhk",
            "carpetAreaSqft", "p.carpet_area_sqft",
            "createdAt", "p.created_at",
            "id", "p.id"
    );

    private static final String FROM_CLAUSE = """
            FROM properties p
            JOIN localities l ON l.id = p.locality_id
            LEFT JOIN societies s ON s.id = p.society_id
            """;

    private static final RowMapper<PropertySearchResultDto> RESULT_ROW_MAPPER =
            PropertySearchRepository::mapRow;

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public PropertySearchRepository(NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Page<PropertySearchResultDto> searchApprovedProperties(
            PropertySearchFilter filter,
            Pageable pageable
    ) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        String whereClause = buildWhereClause(filter, params);

        String countSql = "SELECT COUNT(*) " + FROM_CLAUSE + whereClause;
        Long totalCount = jdbcTemplate.queryForObject(countSql, params, Long.class);
        long total = totalCount == null ? 0L : totalCount;

        if (total == 0L || pageable.getOffset() >= total) {
            return new PageImpl<>(List.of(), pageable, total);
        }

        String distanceProjection = filter.hasRadiusCriteria()
                ? """
                  ROUND(
                      (ST_Distance(
                          p.location::geography,
                          ST_SetSRID(ST_MakePoint(:longitude, :latitude), 4326)::geography
                      ) / 1000.0)::numeric,
                      3
                  )::double precision AS distance_km
                  """
                : "CAST(NULL AS DOUBLE PRECISION) AS distance_km";

        String orderByClause = buildOrderByClause(pageable.getSort(), filter.hasRadiusCriteria());

        params.addValue("limit", pageable.getPageSize());
        params.addValue("offset", pageable.getOffset());

        String selectSql = """
                SELECT
                    p.id,
                    p.property_title,
                    p.property_type,
                    p.room_configuration,
                    p.bhk,
                    p.monthly_rent_inr,
                    p.carpet_area_status,
                    p.carpet_area_sqft,
                    p.furnishing_status,
                    p.tenant_preference,
                    p.listing_status,
                    l.locality_code,
                    l.locality_name,
                    s.id AS society_id,
                    s.society_name,
                    p.created_at,
                    ST_Y(p.location) AS latitude,
                    ST_X(p.location) AS longitude,
                """
                + distanceProjection + "\n"
                + FROM_CLAUSE
                + whereClause
                + orderByClause
                + "\nLIMIT :limit OFFSET :offset";

        List<PropertySearchResultDto> rows = jdbcTemplate.query(selectSql, params, RESULT_ROW_MAPPER);
        return new PageImpl<>(rows, pageable, total);
    }

    private String buildWhereClause(PropertySearchFilter filter, MapSqlParameterSource params) {
        StringBuilder where = new StringBuilder("""
                WHERE p.listing_status = 'APPROVED'
                  AND p.is_sample_data = FALSE
                """);

        if (filter.localityCode() != null) {
            where.append("  AND l.locality_code = :localityCode\n");
            params.addValue("localityCode", filter.localityCode());
        }

        if (filter.minRentInr() != null) {
            where.append("  AND p.monthly_rent_inr >= :minRentInr\n");
            params.addValue("minRentInr", filter.minRentInr());
        }

        if (filter.maxRentInr() != null) {
            where.append("  AND p.monthly_rent_inr <= :maxRentInr\n");
            params.addValue("maxRentInr", filter.maxRentInr());
        }

        if (filter.propertyType() != null) {
            where.append("  AND p.property_type = :propertyType\n");
            params.addValue("propertyType", filter.propertyType().name());
        }

        if (filter.roomConfiguration() != null) {
            where.append("  AND p.room_configuration = :roomConfiguration\n");
            params.addValue("roomConfiguration", filter.roomConfiguration().name());
        }

        if (filter.bhk() != null) {
            where.append("  AND p.bhk = :bhk\n");
            params.addValue("bhk", filter.bhk());
        }

        if (filter.furnishingStatus() != null) {
            where.append("  AND p.furnishing_status = :furnishingStatus\n");
            params.addValue("furnishingStatus", filter.furnishingStatus().name());
        }

        if (filter.tenantPreference() != null) {
            where.append("  AND p.tenant_preference = :tenantPreference\n");
            params.addValue("tenantPreference", filter.tenantPreference().name());
        }

        if (filter.hasRadiusCriteria()) {
            where.append("""
                      AND p.location IS NOT NULL
                      AND ST_DWithin(
                          p.location::geography,
                          ST_SetSRID(ST_MakePoint(:longitude, :latitude), 4326)::geography,
                          :radiusMeters
                      )
                    """);
            params.addValue("latitude", filter.latitude());
            params.addValue("longitude", filter.longitude());
            params.addValue("radiusMeters", filter.radiusKm() * 1000.0);
        }

        return where.toString();
    }

    private String buildOrderByClause(Sort sort, boolean hasSpatialDistance) {
        Sort.Order primaryOrder = sort.stream().findFirst().orElse(null);

        if (primaryOrder == null) {
            return hasSpatialDistance
                    ? "ORDER BY distance_km ASC, p.id DESC"
                    : "ORDER BY p.created_at DESC, p.id DESC";
        }

        String column = SORT_COLUMN_MAP.get(primaryOrder.getProperty());
        if (column == null || ("distance_km".equals(column) && !hasSpatialDistance)) {
            throw new IllegalArgumentException("Unsupported search sort field: " + primaryOrder.getProperty());
        }

        String direction = primaryOrder.isAscending() ? "ASC" : "DESC";
        if ("p.id".equals(column)) {
            return "ORDER BY p.id " + direction;
        }

        return "ORDER BY " + column + " " + direction + " NULLS LAST, p.id DESC";
    }

    private static PropertySearchResultDto mapRow(ResultSet rs, int rowNum) throws SQLException {
        Short bhk = rs.getObject("bhk") != null ? rs.getShort("bhk") : null;
        Long societyId = rs.getObject("society_id") != null ? rs.getLong("society_id") : null;
        Double latitude = rs.getObject("latitude") != null ? rs.getDouble("latitude") : null;
        Double longitude = rs.getObject("longitude") != null ? rs.getDouble("longitude") : null;
        Double distanceKm = rs.getObject("distance_km") != null ? rs.getDouble("distance_km") : null;

        String furnishingRaw = rs.getString("furnishing_status");
        FurnishingStatus furnishingStatus = furnishingRaw != null ? FurnishingStatus.valueOf(furnishingRaw) : null;

        String tenantPrefRaw = rs.getString("tenant_preference");
        TenantPreference tenantPreference = tenantPrefRaw != null ? TenantPreference.valueOf(tenantPrefRaw) : null;

        Timestamp createdTs = rs.getTimestamp("created_at");

        return new PropertySearchResultDto(
                rs.getLong("id"),
                rs.getString("property_title"),
                PropertyType.valueOf(rs.getString("property_type")),
                RoomConfiguration.valueOf(rs.getString("room_configuration")),
                bhk,
                rs.getBigDecimal("monthly_rent_inr"),
                CarpetAreaStatus.valueOf(rs.getString("carpet_area_status")),
                rs.getBigDecimal("carpet_area_sqft"),
                furnishingStatus,
                tenantPreference,
                ListingStatus.valueOf(rs.getString("listing_status")),
                rs.getString("locality_code"),
                rs.getString("locality_name"),
                societyId,
                rs.getString("society_name"),
                latitude,
                longitude,
                distanceKm,
                createdTs != null ? createdTs.toInstant() : null
        );
    }
}
