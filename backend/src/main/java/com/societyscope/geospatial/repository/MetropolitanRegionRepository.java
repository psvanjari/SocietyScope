
package com.societyscope.geospatial.repository;

import java.util.List;

import com.societyscope.geospatial.entity.MetropolitanRegion;

import org.springframework.data.jpa.repository.JpaRepository;

public interface MetropolitanRegionRepository
        extends JpaRepository<MetropolitanRegion, Long> {

    List<MetropolitanRegion> findAllByOrderByRegionNameAsc();
}
