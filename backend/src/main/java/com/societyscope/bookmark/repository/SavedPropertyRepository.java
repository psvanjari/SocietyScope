package com.societyscope.bookmark.repository;

import com.societyscope.bookmark.entity.SavedProperty;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SavedPropertyRepository extends JpaRepository<SavedProperty, Long> {

    boolean existsByUserIdAndPropertyId(Long userId, Long propertyId);

    Optional<SavedProperty> findByUserIdAndPropertyId(Long userId, Long propertyId);

    @EntityGraph(attributePaths = {"property", "property.locality", "property.society"})
    Page<SavedProperty> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);
}
