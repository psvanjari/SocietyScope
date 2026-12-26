package com.societyscope.analytics.entity;

import com.societyscope.dataimport.entity.DataSource;
import com.societyscope.geospatial.entity.Locality;
import com.societyscope.infrastructure.exception.BusinessValidationException;
import com.societyscope.infrastructure.persistence.BaseCreatedEntity;
import com.societyscope.property.entity.CarpetAreaStatus;
import com.societyscope.property.entity.RoomConfiguration;
import com.societyscope.society.entity.Society;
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
import java.time.Instant;
import java.util.Objects;

@Entity
@Table(name = "price_records")
public class PriceRecord extends BaseCreatedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "locality_id", nullable = false)
    private Locality locality;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "society_id")
    private Society society;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "data_source_id", nullable = false)
    private DataSource dataSource;

    @Column(name = "import_batch_id")
    private Long importBatchId;

    @Enumerated(EnumType.STRING)
    @Column(name = "transaction_type", length = 20, nullable = false)
    private TransactionType transactionType;

    @Column(name = "price_inr", precision = 12, scale = 2, nullable = false)
    private BigDecimal priceInr;

    @Enumerated(EnumType.STRING)
    @Column(name = "area_status", length = 20, nullable = false)
    private CarpetAreaStatus areaStatus;

    @Column(name = "area_sqft", precision = 10, scale = 2)
    private BigDecimal areaSqft;

    @Enumerated(EnumType.STRING)
    @Column(name = "room_configuration", length = 30)
    private RoomConfiguration roomConfiguration;

    @Column(name = "bhk")
    private Short bhk;

    @Column(name = "observed_at", nullable = false)
    private Instant observedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_status", length = 30, nullable = false)
    private PriceVerificationStatus verificationStatus = PriceVerificationStatus.PENDING;

    @Column(name = "is_sample_data", nullable = false)
    private boolean sampleData = false;

    protected PriceRecord() {
    }

    public PriceRecord(
            Locality locality,
            Society society,
            DataSource dataSource,
            TransactionType transactionType,
            BigDecimal priceInr,
            CarpetAreaStatus areaStatus,
            BigDecimal areaSqft,
            RoomConfiguration roomConfiguration,
            Short bhk,
            Instant observedAt
    ) {
        this.locality = Objects.requireNonNull(locality, "locality must not be null");
        this.dataSource = Objects.requireNonNull(dataSource, "dataSource must not be null");
        this.transactionType = Objects.requireNonNull(transactionType, "transactionType must not be null");
        this.observedAt = Objects.requireNonNull(observedAt, "observedAt must not be null");

        if (society != null && !Objects.equals(society.getLocality().getId(), locality.getId())) {
            throw new BusinessValidationException("society must belong to the selected locality");
        }
        this.society = society;

        if (priceInr == null || priceInr.signum() <= 0) {
            throw new BusinessValidationException("priceInr must be greater than zero");
        }
        this.priceInr = priceInr;

        validateArea(areaStatus, areaSqft);
        this.areaStatus = areaStatus;
        this.areaSqft = areaSqft;

        validateRoomConfiguration(roomConfiguration, bhk);
        this.roomConfiguration = roomConfiguration;
        this.bhk = bhk;

        this.verificationStatus = PriceVerificationStatus.PENDING;
        this.sampleData = false;
    }

    private static void validateArea(CarpetAreaStatus areaStatus, BigDecimal areaSqft) {
        if (areaStatus == null) {
            throw new BusinessValidationException("areaStatus is required");
        }
        if (areaStatus == CarpetAreaStatus.KNOWN) {
            if (areaSqft == null || areaSqft.signum() <= 0) {
                throw new BusinessValidationException("areaSqft must be positive when areaStatus is KNOWN");
            }
        } else if (areaSqft != null) {
            throw new BusinessValidationException("areaSqft must be null when areaStatus is UNKNOWN");
        }
    }

    private static void validateRoomConfiguration(RoomConfiguration roomConfiguration, Short bhk) {
        if (roomConfiguration == RoomConfiguration.BHK) {
            if (bhk == null || bhk <= 0) {
                throw new BusinessValidationException("bhk must be positive when roomConfiguration is BHK");
            }
        } else if (bhk != null) {
            throw new BusinessValidationException(
                    "bhk must be null unless roomConfiguration is BHK"
            );
        }
    }

    public void verify() {
        ensureModerable("verified");
        this.verificationStatus = PriceVerificationStatus.VERIFIED;
    }

    public void reject() {
        ensureModerable("rejected");
        this.verificationStatus = PriceVerificationStatus.REJECTED;
    }

    private void ensureModerable(String targetAction) {
        if (verificationStatus != PriceVerificationStatus.PENDING
                && verificationStatus != PriceVerificationStatus.UNVERIFIED) {
            throw new BusinessValidationException(
                    "Only PENDING or UNVERIFIED price records can be " + targetAction
            );
        }
    }

    public Long getId() {
        return id;
    }

    public Locality getLocality() {
        return locality;
    }

    public Society getSociety() {
        return society;
    }

    public DataSource getDataSource() {
        return dataSource;
    }

    public Long getImportBatchId() {
        return importBatchId;
    }

    public TransactionType getTransactionType() {
        return transactionType;
    }

    public BigDecimal getPriceInr() {
        return priceInr;
    }

    public CarpetAreaStatus getAreaStatus() {
        return areaStatus;
    }

    public BigDecimal getAreaSqft() {
        return areaSqft;
    }

    public RoomConfiguration getRoomConfiguration() {
        return roomConfiguration;
    }

    public Short getBhk() {
        return bhk;
    }

    public Instant getObservedAt() {
        return observedAt;
    }

    public PriceVerificationStatus getVerificationStatus() {
        return verificationStatus;
    }

    public boolean isSampleData() {
        return sampleData;
    }
}
