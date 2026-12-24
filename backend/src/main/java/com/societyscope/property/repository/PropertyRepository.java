package com.societyscope.property.repository;

import com.societyscope.geospatial.repository.GeoPointProjection;
import com.societyscope.property.entity.ListingStatus;
import com.societyscope.property.entity.Property;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface PropertyRepository
        extends JpaRepository<Property, Long> {

    @EntityGraph(attributePaths = {
            "locality",
            "locality.metropolitanRegion",
            "society"
    })
    Page<Property> findByListingStatusAndIsSampleDataFalse(
            ListingStatus status,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {
            "locality",
            "locality.metropolitanRegion",
            "society"
    })
    Page<Property> findByListingStatusAndIsSampleDataFalseAndLocalityLocalityCodeIgnoreCase(
            ListingStatus status,
            String localityCode,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {
            "locality",
            "locality.metropolitanRegion",
            "locality.administrativeJurisdiction",
            "society",
            "dataSource",
            "propertyAmenities",
            "propertyAmenities.amenity",
            "submittedByUser"
    })
    Optional<Property> findDetailedById(Long id);

    @EntityGraph(attributePaths = {
            "locality",
            "locality.metropolitanRegion",
            "society"
    })
    Page<Property> findBySubmittedByUserId(
            Long submittedByUserId,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {
            "locality",
            "locality.metropolitanRegion",
            "society"
    })
    Page<Property> findByListingStatus(
            ListingStatus status,
            Pageable pageable
    );

    @Modifying(
            flushAutomatically = true,
            clearAutomatically = true
    )
    @Query(
            value = """
                    UPDATE properties
                    SET location = ST_SetSRID(
                            ST_MakePoint(:longitude, :latitude),
                            4326
                        ),
                        updated_at = NOW()
                    WHERE id = :propertyId
                    """,
            nativeQuery = true
    )
    int updateLocation(
            @Param("propertyId") Long propertyId,
            @Param("longitude") double longitude,
            @Param("latitude") double latitude
    );

    @Query(
            value = """
                    SELECT
                        ST_Y(location) AS latitude,
                        ST_X(location) AS longitude
                    FROM properties
                    WHERE id = :propertyId
                      AND location IS NOT NULL
                    """,
            nativeQuery = true
    )
    Optional<GeoPointProjection> findCoordinatesById(
            @Param("propertyId") Long propertyId
    );
}