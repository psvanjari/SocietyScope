package com.societyscope.property.repository;

import com.societyscope.property.entity.ListingStatus;
import com.societyscope.property.entity.Property;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PropertyRepository extends JpaRepository<Property, Long> {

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
}