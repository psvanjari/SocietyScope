package com.societyscope.geospatial.repository;

import com.societyscope.geospatial.dto.NearbyPlaceDto;
import com.societyscope.geospatial.entity.PlaceVerificationStatus;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;

@Repository
public class NearbyPlaceSearchRepository {

    private static final String FROM_CLAUSE = """
            FROM nearby_places np
            JOIN data_sources ds ON ds.id = np.data_source_id
            LEFT JOIN localities l ON l.id = np.locality_id
            """;

    private static final RowMapper<NearbyPlaceDto> ROW_MAPPER = NearbyPlaceSearchRepository::mapRow;

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public NearbyPlaceSearchRepository(NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Page<NearbyPlaceDto> findVerifiedNearbyPlaces(
            double latitude,
            double longitude,
            double radiusKm,
            String category,
            Pageable pageable
    ) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("latitude", latitude)
                .addValue("longitude", longitude)
                .addValue("radiusMeters", radiusKm * 1000.0);

        StringBuilder where = new StringBuilder("""
                WHERE np.verification_status = 'VERIFIED'
                  AND np.location IS NOT NULL
                  AND ST_DWithin(
                      np.location::geography,
                      ST_SetSRID(ST_MakePoint(:longitude, :latitude), 4326)::geography,
                      :radiusMeters
                  )
                """);

        if (category != null) {
            where.append("  AND np.place_category = :category\n");
            params.addValue("category", category);
        }

        String whereClause = where.toString();
        String countSql = "SELECT COUNT(*) " + FROM_CLAUSE + whereClause;
        Long totalCount = jdbcTemplate.queryForObject(countSql, params, Long.class);
        long total = totalCount == null ? 0L : totalCount;

        if (total == 0L || pageable.getOffset() >= total) {
            return new PageImpl<>(List.of(), pageable, total);
        }

        params.addValue("limit", pageable.getPageSize());
        params.addValue("offset", pageable.getOffset());

        String selectSql = """
                SELECT
                    np.id,
                    np.place_name,
                    np.place_category,
                    np.verification_status,
                    l.locality_code,
                    l.locality_name,
                    ds.source_code,
                    ds.source_name,
                    ds.licence_name,
                    ds.attribution_text,
                    ST_Y(np.location) AS latitude,
                    ST_X(np.location) AS longitude,
                    ROUND(
                        (ST_Distance(
                            np.location::geography,
                            ST_SetSRID(ST_MakePoint(:longitude, :latitude), 4326)::geography
                        ) / 1000.0)::numeric,
                        3
                    )::double precision AS distance_km,
                    np.created_at
                """
                + FROM_CLAUSE
                + whereClause
                + "ORDER BY distance_km ASC, np.id DESC\nLIMIT :limit OFFSET :offset";

        List<NearbyPlaceDto> rows = jdbcTemplate.query(selectSql, params, ROW_MAPPER);
        return new PageImpl<>(rows, pageable, total);
    }

    private static NearbyPlaceDto mapRow(ResultSet rs, int rowNum) throws SQLException {
        Double latitude = rs.getObject("latitude") != null ? rs.getDouble("latitude") : null;
        Double longitude = rs.getObject("longitude") != null ? rs.getDouble("longitude") : null;
        Double distanceKm = rs.getObject("distance_km") != null ? rs.getDouble("distance_km") : null;
        Timestamp createdTs = rs.getTimestamp("created_at");

        return new NearbyPlaceDto(
                rs.getLong("id"),
                rs.getString("place_name"),
                rs.getString("place_category"),
                PlaceVerificationStatus.valueOf(rs.getString("verification_status")),
                rs.getString("locality_code"),
                rs.getString("locality_name"),
                rs.getString("source_code"),
                rs.getString("source_name"),
                rs.getString("licence_name"),
                rs.getString("attribution_text"),
                latitude,
                longitude,
                distanceKm,
                createdTs != null ? createdTs.toInstant() : null
        );
    }
}
