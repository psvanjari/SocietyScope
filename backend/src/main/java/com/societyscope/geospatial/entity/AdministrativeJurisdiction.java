
package com.societyscope.geospatial.entity;

import com.societyscope.infrastructure.persistence.BaseAuditableEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "administrative_jurisdictions")
public class AdministrativeJurisdiction extends BaseAuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "metropolitan_region_id", nullable = false)
    private MetropolitanRegion metropolitanRegion;

    @Column(name = "jurisdiction_code", length = 50, nullable = false)
    private String jurisdictionCode;

    @Column(name = "jurisdiction_name", length = 150, nullable = false)
    private String jurisdictionName;

    @Enumerated(EnumType.STRING)
    @Column(name = "jurisdiction_type", nullable = false, length = 40)
    private JurisdictionType jurisdictionType;

    protected AdministrativeJurisdiction() {
        // Required by JPA
    }

    public Long getId() {
        return id;
    }

    public MetropolitanRegion getMetropolitanRegion() {
        return metropolitanRegion;
    }

    public String getJurisdictionCode() {
        return jurisdictionCode;
    }

    public String getJurisdictionName() {
        return jurisdictionName;
    }

    public JurisdictionType getJurisdictionType() {
        return jurisdictionType;
    }
}
