package com.societyscope.society.repository;

import com.societyscope.geospatial.repository.GeoPointProjection;
import com.societyscope.society.entity.Society;
import com.societyscope.society.entity.VerificationStatus;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface SocietyRepository
        extends JpaRepository<Society, Long> {

    @Override
    @EntityGraph(attributePaths = {
            "locality",
            "locality.metropolitanRegion",
            "locality.administrativeJurisdiction"
    })
    Page<Society> findAll(Pageable pageable);

    @EntityGraph(attributePaths = {
            "locality",
            "locality.metropolitanRegion",
            "locality.administrativeJurisdiction"
    })
    Optional<Society> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {
            "locality",
            "locality.metropolitanRegion",
            "locality.administrativeJurisdiction"
    })
    Page<Society> findByLocalityLocalityCodeIgnoreCase(
            String localityCode,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {
            "locality",
            "locality.metropolitanRegion",
            "locality.administrativeJurisdiction"
    })
    Page<Society> findBySocietyNameContainingIgnoreCase(
            String societyName,
            Pageable pageable
    );

    boolean existsByLocalityIdAndSocietyNameIgnoreCase(
            Long localityId,
            String societyName
    );

    @EntityGraph(attributePaths = {
            "locality",
            "locality.metropolitanRegion",
            "locality.administrativeJurisdiction"
    })
    Page<Society> findByLocalityLocalityCodeIgnoreCaseAndSocietyNameContainingIgnoreCase(
            String localityCode,
            String societyName,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {
            "locality",
            "locality.metropolitanRegion",
            "locality.administrativeJurisdiction"
    })
    Page<Society> findByVerificationStatus(
            VerificationStatus status,
            Pageable pageable
    );

    @Modifying(
            flushAutomatically = true,
            clearAutomatically = true
    )
    @Query(
            value = """
                    UPDATE societies
                    SET location = ST_SetSRID(
                            ST_MakePoint(:longitude, :latitude),
                            4326
                        ),
                        updated_at = NOW()
                    WHERE id = :societyId
                    """,
            nativeQuery = true
    )
    int updateLocation(
            @Param("societyId") Long societyId,
            @Param("longitude") double longitude,
            @Param("latitude") double latitude
    );

    @Query(
            value = """
                    SELECT
                        ST_Y(location) AS latitude,
                        ST_X(location) AS longitude
                    FROM societies
                    WHERE id = :societyId
                      AND location IS NOT NULL
                    """,
            nativeQuery = true
    )
    Optional<GeoPointProjection> findCoordinatesById(
            @Param("societyId") Long societyId
    );
}