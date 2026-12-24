
package com.societyscope.society.entity;

import com.societyscope.geospatial.entity.Locality;
import com.societyscope.infrastructure.exception.BusinessValidationException;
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

import java.math.BigDecimal;

@Entity
@Table(name = "societies")
public class Society extends BaseAuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "locality_id", nullable = false)
    private Locality locality;

    @Column(name = "society_name", length = 200, nullable = false)
    private String societyName;

    @Column(
            name = "coordinate_accuracy_m",
            precision = 10,
            scale = 2
    )
    private BigDecimal coordinateAccuracyM;

    @Enumerated(EnumType.STRING)
    @Column(
            name = "verification_status",
            length = 30,
            nullable = false
    )
    private VerificationStatus verificationStatus;

    protected Society() {
        // Required by JPA
    }

    public Society(
            Locality locality,
            String societyName,
            BigDecimal coordinateAccuracyM
    ) {
        this.locality = locality;
        this.societyName = societyName;
        this.coordinateAccuracyM = coordinateAccuracyM;
        this.verificationStatus = VerificationStatus.PENDING;
    }

    public void updateDetails(
            Locality locality,
            String societyName,
            BigDecimal coordinateAccuracyM
    ) {
        this.locality = locality;
        this.societyName = societyName;
        this.coordinateAccuracyM = coordinateAccuracyM;
    }

    public Long getId() {
        return id;
    }

    public Locality getLocality() {
        return locality;
    }

    public String getSocietyName() {
        return societyName;
    }

    public BigDecimal getCoordinateAccuracyM() {
        return coordinateAccuracyM;
    }

    public VerificationStatus getVerificationStatus() {
        return verificationStatus;
    }


    public void verify() {
        if (verificationStatus != VerificationStatus.PENDING
                && verificationStatus != VerificationStatus.UNVERIFIED
                && verificationStatus != VerificationStatus.REJECTED) {
            throw new BusinessValidationException(
                    "Society cannot be verified from its current status"
            );
        }

        this.verificationStatus = VerificationStatus.VERIFIED;
    }

    public void reject() {
        if (verificationStatus != VerificationStatus.PENDING
                && verificationStatus != VerificationStatus.UNVERIFIED) {
            throw new BusinessValidationException(
                    "Only pending or unverified societies can be rejected"
            );
        }

        this.verificationStatus = VerificationStatus.REJECTED;
    }
}
