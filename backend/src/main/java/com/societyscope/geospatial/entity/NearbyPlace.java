package com.societyscope.geospatial.entity;

import com.societyscope.dataimport.entity.DataSource;
import com.societyscope.infrastructure.exception.BusinessValidationException;
import com.societyscope.infrastructure.persistence.BaseAuditableEntity;

import jakarta.persistence.*;

import java.util.Objects;

@Entity
@Table(name = "nearby_places")
public class NearbyPlace extends BaseAuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "locality_id")
    private Locality locality;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "data_source_id", nullable = false)
    private DataSource dataSource;

    @Column(name = "external_feature_type", length = 50)
    private String externalFeatureType;

    @Column(name = "external_id", length = 255)
    private String externalId;

    @Column(name = "place_name", length = 200, nullable = false)
    private String placeName;

    @Column(name = "place_category", length = 50, nullable = false)
    private String placeCategory;

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_status", length = 30, nullable = false)
    private PlaceVerificationStatus verificationStatus = PlaceVerificationStatus.PENDING;

    protected NearbyPlace() {
    }

    public NearbyPlace(
            Locality locality,
            DataSource dataSource,
            String externalFeatureType,
            String externalId,
            String placeName,
            String placeCategory
    ) {
        String normalizedType = trimToNull(externalFeatureType);
        String normalizedExternalId = trimToNull(externalId);

        if ((normalizedType == null) != (normalizedExternalId == null)) {
            throw new BusinessValidationException(
                    "externalFeatureType and externalId must either both be supplied or both be blank."
            );
        }

        this.locality = locality;
        this.dataSource = Objects.requireNonNull(dataSource, "DataSource cannot be null");
        this.externalFeatureType = normalizedType;
        this.externalId = normalizedExternalId;
        this.placeName = Objects.requireNonNull(trimToNull(placeName), "placeName cannot be blank");
        this.placeCategory = Objects.requireNonNull(trimToNull(placeCategory), "placeCategory cannot be blank");
        this.verificationStatus = PlaceVerificationStatus.PENDING;
    }

    public void verify() {
        if (verificationStatus != PlaceVerificationStatus.PENDING
                && verificationStatus != PlaceVerificationStatus.UNVERIFIED
                && verificationStatus != PlaceVerificationStatus.REJECTED) {
            throw new BusinessValidationException(
                    "Nearby place cannot be verified from its current status."
            );
        }
        this.verificationStatus = PlaceVerificationStatus.VERIFIED;
    }

    public void reject() {
        if (verificationStatus != PlaceVerificationStatus.PENDING
                && verificationStatus != PlaceVerificationStatus.UNVERIFIED) {
            throw new BusinessValidationException(
                    "Only pending or unverified nearby places can be rejected."
            );
        }
        this.verificationStatus = PlaceVerificationStatus.REJECTED;
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    public Long getId() {
        return id;
    }

    public Locality getLocality() {
        return locality;
    }

    public DataSource getDataSource() {
        return dataSource;
    }

    public String getExternalFeatureType() {
        return externalFeatureType;
    }

    public String getExternalId() {
        return externalId;
    }

    public String getPlaceName() {
        return placeName;
    }

    public String getPlaceCategory() {
        return placeCategory;
    }

    public PlaceVerificationStatus getVerificationStatus() {
        return verificationStatus;
    }
}
