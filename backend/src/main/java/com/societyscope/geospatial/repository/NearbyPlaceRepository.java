package com.societyscope.geospatial.repository;

import com.societyscope.geospatial.entity.NearbyPlace;
import com.societyscope.geospatial.entity.PlaceVerificationStatus;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface NearbyPlaceRepository extends JpaRepository<NearbyPlace, Long> {

    @EntityGraph(attributePaths = {"locality", "dataSource"})
    Optional<NearbyPlace> findDetailedById(Long id);

    @EntityGraph(attributePaths = {"locality", "dataSource"})
    Page<NearbyPlace> findByVerificationStatus(
            PlaceVerificationStatus status,
            Pageable pageable
    );

    boolean existsByDataSourceIdAndExternalFeatureTypeIgnoreCaseAndExternalId(
            Long dataSourceId,
            String externalFeatureType,
            String externalId
    );

    @Modifying(
            flushAutomatically = true,
            clearAutomatically = true
    )
    @Query(
            value = """
                    UPDATE nearby_places
                    SET location = ST_SetSRID(
                            ST_MakePoint(:longitude, :latitude),
                            4326
                        ),
                        updated_at = NOW()
                    WHERE id = :placeId
                    """,
            nativeQuery = true
    )
    int updateLocation(
            @Param("placeId") Long placeId,
            @Param("longitude") double longitude,
            @Param("latitude") double latitude
    );

    @Query(
            value = """
                    SELECT
                        ST_Y(location) AS latitude,
                        ST_X(location) AS longitude
                    FROM nearby_places
                    WHERE id = :placeId
                      AND location IS NOT NULL
                    """,
            nativeQuery = true
    )
    Optional<GeoPointProjection> findCoordinatesById(@Param("placeId") Long placeId);
}
