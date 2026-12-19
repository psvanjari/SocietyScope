
package com.societyscope.geospatial.entity;

import com.societyscope.infrastructure.persistence.BaseAuditableEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "localities")
public class Locality extends BaseAuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "metropolitan_region_id", nullable = false)
    private MetropolitanRegion metropolitanRegion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "administrative_jurisdiction_id")
    private AdministrativeJurisdiction administrativeJurisdiction;

    @Column(name = "locality_code", length = 50, nullable = false)
    private String localityCode;

    @Column(name = "locality_name", length = 150, nullable = false)
    private String localityName;

    protected Locality() {
        // Required by JPA
    }

    public Long getId() {
        return id;
    }

    public MetropolitanRegion getMetropolitanRegion() {
        return metropolitanRegion;
    }

    public AdministrativeJurisdiction getAdministrativeJurisdiction() {
        return administrativeJurisdiction;
    }

    public String getLocalityCode() {
        return localityCode;
    }

    public String getLocalityName() {
        return localityName;
    }
}
