package com.societyscope.moderation.entity;

import com.societyscope.infrastructure.persistence.BaseCreatedEntity;
import com.societyscope.property.entity.Property;
import com.societyscope.society.entity.Society;
import com.societyscope.user.entity.User;

import jakarta.persistence.*;

import java.util.Objects;

@Entity
@Table(name = "moderation_audit_logs")
public class ModerationAuditLog extends BaseCreatedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "actor_user_id", nullable = false)
    private User actorUser;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "property_id")
    private Property property;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "listing_report_id")
    private ListingReport listingReport;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "society_id")
    private Society society;

    @Column(name = "nearby_place_id")
    private Long nearbyPlaceId;

    @Enumerated(EnumType.STRING)
    @Column(name = "action", length = 50, nullable = false)
    private ModerationAction action;

    @Column(name = "reason", columnDefinition = "TEXT")
    private String reason;

    @Column(name = "old_status", length = 30)
    private String oldStatus;

    @Column(name = "new_status", length = 30)
    private String newStatus;

    protected ModerationAuditLog() {
        // Required by JPA
    }

    private ModerationAuditLog(
            User actorUser,
            Property property,
            ListingReport listingReport,
            Society society,
            Long nearbyPlaceId,
            ModerationAction action,
            String reason,
            String oldStatus,
            String newStatus
    ) {
        this.actorUser = Objects.requireNonNull(actorUser);
        this.property = property;
        this.listingReport = listingReport;
        this.society = society;
        this.nearbyPlaceId = nearbyPlaceId;
        this.action = Objects.requireNonNull(action);
        this.reason = reason;
        this.oldStatus = oldStatus;
        this.newStatus = newStatus;
    }

    public static ModerationAuditLog forProperty(
            User actor,
            Property property,
            ModerationAction action,
            String reason,
            String oldStatus,
            String newStatus
    ) {
        return new ModerationAuditLog(
                actor,
                Objects.requireNonNull(property),
                null,
                null,
                null,
                action,
                reason,
                oldStatus,
                newStatus
        );
    }

    public static ModerationAuditLog forListingReport(
            User actor,
            ListingReport report,
            ModerationAction action,
            String reason,
            String oldStatus,
            String newStatus
    ) {
        return new ModerationAuditLog(
                actor,
                null,
                Objects.requireNonNull(report),
                null,
                null,
                action,
                reason,
                oldStatus,
                newStatus
        );
    }

    public static ModerationAuditLog forSociety(
            User actor,
            Society society,
            ModerationAction action,
            String reason,
            String oldStatus,
            String newStatus
    ) {
        return new ModerationAuditLog(
                actor,
                null,
                null,
                Objects.requireNonNull(society),
                null,
                action,
                reason,
                oldStatus,
                newStatus
        );
    }

    public static ModerationAuditLog forNearbyPlace(
            User actor,
            Long nearbyPlaceId,
            ModerationAction action,
            String reason,
            String oldStatus,
            String newStatus
    ) {
        return new ModerationAuditLog(
                actor,
                null,
                null,
                null,
                Objects.requireNonNull(nearbyPlaceId),
                action,
                reason,
                oldStatus,
                newStatus
        );
    }

    public Long getId() {
        return id;
    }

    public User getActorUser() {
        return actorUser;
    }

    public Property getProperty() {
        return property;
    }

    public ListingReport getListingReport() {
        return listingReport;
    }

    public Society getSociety() {
        return society;
    }

    public Long getNearbyPlaceId() {
        return nearbyPlaceId;
    }

    public ModerationAction getAction() {
        return action;
    }

    public String getReason() {
        return reason;
    }

    public String getOldStatus() {
        return oldStatus;
    }

    public String getNewStatus() {
        return newStatus;
    }
}