
package com.societyscope.geospatial.repository;

import java.util.Optional;

import com.societyscope.geospatial.entity.Locality;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LocalityRepository
        extends JpaRepository<Locality, Long> {

    @Override
    @EntityGraph(attributePaths = {
            "metropolitanRegion",
            "administrativeJurisdiction"
    })
    Page<Locality> findAll(Pageable pageable);

    @EntityGraph(attributePaths = {
            "metropolitanRegion",
            "administrativeJurisdiction"
    })
    Page<Locality> findByMetropolitanRegionRegionCodeIgnoreCase(
            String regionCode,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {
            "metropolitanRegion",
            "administrativeJurisdiction"
    })
    Optional<Locality> findByLocalityCodeIgnoreCase(String localityCode);
}
