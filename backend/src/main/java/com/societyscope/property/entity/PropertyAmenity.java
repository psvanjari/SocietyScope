package com.societyscope.property.entity;

import com.societyscope.infrastructure.persistence.BaseCreatedEntity;
import jakarta.persistence.*;

@Entity
@Table(
        name = "property_amenities",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uq_property_amenities_pair",
                        columnNames = {"property_id", "amenity_id"}
                )
        }
)
public class PropertyAmenity extends BaseCreatedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "property_id", nullable = false)
    private Property property;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "amenity_id", nullable = false)
    private Amenity amenity;

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_status", length = 30, nullable = false)
    private AmenityVerificationStatus verificationStatus =
            AmenityVerificationStatus.PENDING;

    protected PropertyAmenity() {
    }

    public PropertyAmenity(Property property, Amenity amenity) {
        this.property = property;
        this.amenity = amenity;
        this.verificationStatus = AmenityVerificationStatus.PENDING;
    }

    public Long getId() {
        return id;
    }

    public Property getProperty() {
        return property;
    }

    public Amenity getAmenity() {
        return amenity;
    }

    public AmenityVerificationStatus getVerificationStatus() {
        return verificationStatus;
    }
}