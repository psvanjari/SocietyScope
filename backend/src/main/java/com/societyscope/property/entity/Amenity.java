package com.societyscope.property.entity;

import com.societyscope.infrastructure.persistence.BaseAuditableEntity;
import jakarta.persistence.*;

@Entity
@Table(name = "amenities")
public class Amenity extends BaseAuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "amenity_code", length = 50, nullable = false)
    private String amenityCode;

    @Column(name = "amenity_name", length = 100, nullable = false)
    private String amenityName;

    @Column(name = "category", length = 50, nullable = false)
    private String category;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "is_active", nullable = false)
    private boolean isActive;

    protected Amenity() {
    }

    public Long getId() {
        return id;
    }

    public String getAmenityCode() {
        return amenityCode;
    }

    public String getAmenityName() {
        return amenityName;
    }

    public String getCategory() {
        return category;
    }

    public String getDescription() {
        return description;
    }

    public boolean isActive() {
        return isActive;
    }
}