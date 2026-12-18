
package com.societyscope.society.repository;

import com.societyscope.society.entity.Society;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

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
}
