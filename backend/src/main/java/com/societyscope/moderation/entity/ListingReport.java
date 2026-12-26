package com.societyscope.moderation.entity;

import com.societyscope.infrastructure.exception.BusinessValidationException;
import com.societyscope.infrastructure.persistence.BaseAuditableEntity;
import com.societyscope.property.entity.Property;
import com.societyscope.user.entity.User;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.Objects;

@Entity
@Table(name = "listing_reports")
public class ListingReport extends BaseAuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "property_id", nullable = false)
    private Property property;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reporter_user_id", nullable = false)
    private User reporterUser;

    @Enumerated(EnumType.STRING)
    @Column(name = "report_reason", length = 50, nullable = false)
    private ReportReason reportReason;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "report_status", length = 30, nullable = false)
    private ReportStatus reportStatus = ReportStatus.OPEN;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by_user_id")
    private User reviewedByUser;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    protected ListingReport() {
    }

    public ListingReport(
            Property property,
            User reporterUser,
            ReportReason reportReason,
            String description
    ) {
        this.property = Objects.requireNonNull(property);
        this.reporterUser = Objects.requireNonNull(reporterUser);
        this.reportReason = Objects.requireNonNull(reportReason);
        this.description = description;
        this.reportStatus = ReportStatus.OPEN;
    }

    public void markUnderReview(User reviewer) {
        if (reportStatus != ReportStatus.OPEN) {
            throw new BusinessValidationException(
                    "Only open reports can be moved under review"
            );
        }

        this.reportStatus = ReportStatus.UNDER_REVIEW;
        this.reviewedByUser = Objects.requireNonNull(reviewer);
    }

    public void resolve(User reviewer) {
        transitionTo(ReportStatus.RESOLVED, reviewer);
    }

    public void reject(User reviewer) {
        transitionTo(ReportStatus.REJECTED, reviewer);
    }

    public void close(User reviewer) {
        transitionTo(ReportStatus.CLOSED, reviewer);
    }

    private void transitionTo(
            ReportStatus targetStatus,
            User reviewer
    ) {
        if (reportStatus != ReportStatus.OPEN
                && reportStatus != ReportStatus.UNDER_REVIEW) {
            throw new BusinessValidationException(
                    "Only open or under-review reports can be resolved, rejected, or closed"
            );
        }

        this.reportStatus = targetStatus;
        this.reviewedByUser = Objects.requireNonNull(reviewer);
        this.reviewedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Property getProperty() {
        return property;
    }

    public User getReporterUser() {
        return reporterUser;
    }

    public ReportReason getReportReason() {
        return reportReason;
    }

    public String getDescription() {
        return description;
    }

    public ReportStatus getReportStatus() {
        return reportStatus;
    }

    public User getReviewedByUser() {
        return reviewedByUser;
    }

    public Instant getReviewedAt() {
        return reviewedAt;
    }
}