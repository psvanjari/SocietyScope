
package com.societyscope.infrastructure.persistence;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;

@MappedSuperclass
public abstract class BaseAuditableEntity
        extends BaseCreatedEntity {

    @Column(
            name = "updated_at",
            nullable = false
    )
    private Instant updatedAt;


    @PrePersist
    protected void onAuditCreate() {

        if (updatedAt == null) {
            updatedAt = Instant.now();
        }
    }


    @PreUpdate
    protected void onAuditUpdate() {

        updatedAt = Instant.now();
    }


    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
