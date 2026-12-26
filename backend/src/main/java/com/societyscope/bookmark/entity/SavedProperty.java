package com.societyscope.bookmark.entity;

import com.societyscope.infrastructure.persistence.BaseCreatedEntity;
import com.societyscope.property.entity.Property;
import com.societyscope.user.entity.User;

import jakarta.persistence.*;

import java.util.Objects;

@Entity
@Table(name = "saved_properties")
public class SavedProperty extends BaseCreatedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "property_id", nullable = false)
    private Property property;

    @Column(name = "note", length = 500)
    private String note;

    protected SavedProperty() {
    }

    public SavedProperty(User user, Property property, String note) {
        this.user = Objects.requireNonNull(user, "User cannot be null");
        this.property = Objects.requireNonNull(property, "Property cannot be null");
        this.note = note == null || note.isBlank() ? null : note.trim();
    }

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public Property getProperty() {
        return property;
    }

    public String getNote() {
        return note;
    }
}
