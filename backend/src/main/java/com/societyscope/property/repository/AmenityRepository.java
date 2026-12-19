package com.societyscope.property.repository;

import com.societyscope.property.entity.Amenity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface AmenityRepository extends JpaRepository<Amenity, Long> {

    List<Amenity> findByIsActiveTrueOrderByAmenityNameAsc();

    List<Amenity> findByAmenityCodeInIgnoreCaseAndIsActiveTrue(
            Collection<String> codes
    );
}