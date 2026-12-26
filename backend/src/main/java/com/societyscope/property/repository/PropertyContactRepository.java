package com.societyscope.property.repository;

import com.societyscope.property.entity.PropertyContact;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PropertyContactRepository extends JpaRepository<PropertyContact, Long> {

    @EntityGraph(attributePaths = {"property", "property.submittedByUser"})
    Optional<PropertyContact> findByPropertyId(Long propertyId);
}
