package com.societyscope.user.entity;

import com.societyscope.infrastructure.persistence.BaseAuditableEntity;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.Locale;
import java.util.Objects;

@Entity
@Table(name = "users")
public class User extends BaseAuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "full_name", length = 150)
    private String fullName;

    @Column(name = "email_normalized", length = 254, nullable = false, unique = true)
    private String emailNormalized;

    @Column(name = "password_hash", length = 255)
    private String passwordHash;

    @Column(name = "phone_number", length = 20)
    private String phoneNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", length = 20, nullable = false)
    private UserRole role = UserRole.USER;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_status", length = 20, nullable = false)
    private AccountStatus accountStatus = AccountStatus.ACTIVE;

    @Column(name = "email_verified_at")
    private Instant emailVerifiedAt;

    @Column(name = "anonymized_at")
    private Instant anonymizedAt;

    protected User() {
    }

    public User(
            String fullName,
            String emailNormalized,
            String passwordHash,
            UserRole role) {

        this.fullName = fullName;
        this.emailNormalized = normalizeEmail(emailNormalized);
        this.passwordHash = passwordHash;
        this.role = Objects.requireNonNull(role, "User role cannot be null");
        this.accountStatus = AccountStatus.ACTIVE;
    }

    private static String normalizeEmail(String email) {
        Objects.requireNonNull(email, "Email cannot be null");

        String normalized = email.trim().toLowerCase(Locale.ROOT);

        if (normalized.isBlank()) {
            throw new IllegalArgumentException("Email cannot be blank");
        }

        return normalized;
    }

    public void deactivate() {
        ensureNotAnonymized();
        this.accountStatus = AccountStatus.DEACTIVATED;
    }

    public void suspend() {
        ensureNotAnonymized();
        this.accountStatus = AccountStatus.SUSPENDED;
    }

    public void anonymize(String anonymizedEmail) {
        ensureNotAnonymized();

        this.fullName = null;
        this.phoneNumber = null;
        this.passwordHash = null;

        this.emailNormalized = normalizeEmail(anonymizedEmail);
        this.accountStatus = AccountStatus.ANONYMIZED;
        this.anonymizedAt = Instant.now();
    }

    private void ensureNotAnonymized() {
        if (this.accountStatus == AccountStatus.ANONYMIZED) {
            throw new IllegalStateException(
                    "An anonymized account cannot be modified"
            );
        }
    }

    public Long getId() {
        return id;
    }

    public String getFullName() {
        return fullName;
    }

    public String getEmailNormalized() {
        return emailNormalized;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public UserRole getRole() {
        return role;
    }

    public AccountStatus getAccountStatus() {
        return accountStatus;
    }

    public Instant getEmailVerifiedAt() {
        return emailVerifiedAt;
    }

    public Instant getAnonymizedAt() {
        return anonymizedAt;
    }
}