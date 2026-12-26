package com.societyscope.bookmark.entity;

import com.societyscope.infrastructure.persistence.BaseCreatedEntity;
import com.societyscope.society.entity.Society;
import com.societyscope.user.entity.User;

import jakarta.persistence.*;

import java.util.Objects;

@Entity
@Table(name = "saved_societies")
public class SavedSociety extends BaseCreatedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "society_id", nullable = false)
    private Society society;

    @Column(name = "note", length = 500)
    private String note;

    protected SavedSociety() {
    }

    public SavedSociety(User user, Society society, String note) {
        this.user = Objects.requireNonNull(user, "User cannot be null");
        this.society = Objects.requireNonNull(society, "Society cannot be null");
        this.note = note == null || note.isBlank() ? null : note.trim();
    }

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public Society getSociety() {
        return society;
    }

    public String getNote() {
        return note;
    }
}
