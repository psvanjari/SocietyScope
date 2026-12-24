package com.societyscope.property.entity;

import com.societyscope.dataimport.entity.DataSource;
import com.societyscope.geospatial.entity.Locality;
import com.societyscope.infrastructure.exception.BusinessValidationException;
import com.societyscope.society.entity.Society;
import com.societyscope.infrastructure.persistence.BaseAuditableEntity;

import com.societyscope.user.entity.User;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "properties")
public class Property extends BaseAuditableEntity {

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

    @Column(name = "property_title", length = 200, nullable = false)
    private String propertyTitle;

    @Column(name = "listing_reference", length = 100)
    private String listingReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "property_type", length = 30, nullable = false)
    private PropertyType propertyType;

    @Enumerated(EnumType.STRING)
    @Column(name = "room_configuration", length = 30, nullable = false)
    private RoomConfiguration roomConfiguration;

    @Column(name = "bhk")
    private Short bhk;

    @Enumerated(EnumType.STRING)
    @Column(name = "carpet_area_status", length = 20, nullable = false)
    private CarpetAreaStatus carpetAreaStatus;

    @Column(name = "carpet_area_sqft", precision = 10, scale = 2)
    private BigDecimal carpetAreaSqft;

    @Column(name = "monthly_rent_inr", precision = 12, scale = 2)
    private BigDecimal monthlyRentInr;

    @Enumerated(EnumType.STRING)
    @Column(name = "furnishing_status", length = 30)
    private FurnishingStatus furnishingStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "tenant_preference", length = 30)
    private TenantPreference tenantPreference;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "coordinate_accuracy_m", precision = 10, scale = 2)
    private BigDecimal coordinateAccuracyM;

    @Enumerated(EnumType.STRING)
    @Column(name = "listing_status", length = 30, nullable = false)
    private ListingStatus listingStatus = ListingStatus.PENDING_REVIEW;

    @Column(name = "is_sample_data", nullable = false)
    private boolean isSampleData = false;

    @Column(name = "published_at")
    private Instant publishedAt;

    @OneToMany(
            mappedBy = "property",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    private List<PropertyAmenity> propertyAmenities = new ArrayList<>();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "submitted_by_user_id")
    private User submittedByUser;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by_user_id")
    private User reviewedByUser;

    protected Property() {
    }

    public Property(
            Locality locality,
            Society society,
            DataSource dataSource,
            User submittedByUser,
            String propertyTitle,
            PropertyType propertyType,
            RoomConfiguration roomConfiguration,
            Short bhk,
            CarpetAreaStatus carpetAreaStatus,
            BigDecimal carpetAreaSqft,
            BigDecimal monthlyRentInr,
            FurnishingStatus furnishingStatus,
            TenantPreference tenantPreference,
            String description
    ) {
        this.locality = locality;
        this.society = society;
        this.dataSource = dataSource;
        this.submittedByUser = submittedByUser;
        this.propertyTitle = propertyTitle;
        this.propertyType = propertyType;
        this.roomConfiguration = roomConfiguration;
        this.bhk = bhk;
        this.carpetAreaStatus = carpetAreaStatus;
        this.carpetAreaSqft = carpetAreaSqft;
        this.monthlyRentInr = monthlyRentInr;
        this.furnishingStatus = furnishingStatus;
        this.tenantPreference = tenantPreference;
        this.description = description;

        this.listingStatus = ListingStatus.PENDING_REVIEW;
        this.isSampleData = false;
    }

    public void approve(User reviewer, Instant publishedAt) {
        if (listingStatus != ListingStatus.PENDING_REVIEW
                && listingStatus != ListingStatus.REJECTED) {
            throw new BusinessValidationException(
                    "Only pending or rejected properties can be approved"
            );
        }

        if (monthlyRentInr == null) {
            throw new BusinessValidationException(
                    "A property must have a monthly rent before approval"
            );
        }

        this.listingStatus = ListingStatus.APPROVED;
        this.reviewedByUser = java.util.Objects.requireNonNull(reviewer);
        this.publishedAt = java.util.Objects.requireNonNull(publishedAt);
    }

    public void reject(User reviewer) {
        if (listingStatus != ListingStatus.PENDING_REVIEW) {
            throw new BusinessValidationException(
                    "Only pending properties can be rejected"
            );
        }

        this.listingStatus = ListingStatus.REJECTED;
        this.reviewedByUser = java.util.Objects.requireNonNull(reviewer);
        this.publishedAt = null;
    }

    public void archive() {
        if (listingStatus != ListingStatus.APPROVED) {
            throw new BusinessValidationException(
                    "Only approved properties can be archived"
            );
        }

        this.listingStatus = ListingStatus.ARCHIVED;
    }

    public void addAmenity(Amenity amenity) {
        PropertyAmenity propertyAmenity =
                new PropertyAmenity(this, amenity);

        this.propertyAmenities.add(propertyAmenity);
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

    public String getPropertyTitle() {
        return propertyTitle;
    }

    public String getListingReference() {
        return listingReference;
    }

    public PropertyType getPropertyType() {
        return propertyType;
    }

    public RoomConfiguration getRoomConfiguration() {
        return roomConfiguration;
    }

    public Short getBhk() {
        return bhk;
    }

    public CarpetAreaStatus getCarpetAreaStatus() {
        return carpetAreaStatus;
    }

    public BigDecimal getCarpetAreaSqft() {
        return carpetAreaSqft;
    }

    public BigDecimal getMonthlyRentInr() {
        return monthlyRentInr;
    }

    public FurnishingStatus getFurnishingStatus() {
        return furnishingStatus;
    }

    public TenantPreference getTenantPreference() {
        return tenantPreference;
    }

    public String getDescription() {
        return description;
    }

    public BigDecimal getCoordinateAccuracyM() {
        return coordinateAccuracyM;
    }

    public ListingStatus getListingStatus() {
        return listingStatus;
    }

    public boolean isSampleData() {
        return isSampleData;
    }

    public Instant getPublishedAt() {
        return publishedAt;
    }

    public List<PropertyAmenity> getPropertyAmenities() {
        return propertyAmenities;
    }

    public User getSubmittedByUser() {
        return submittedByUser;
    }

    public User getReviewedByUser() {
        return reviewedByUser;
    }
}