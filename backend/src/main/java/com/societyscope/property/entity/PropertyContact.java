package com.societyscope.property.entity;

import com.societyscope.infrastructure.exception.BusinessValidationException;
import com.societyscope.infrastructure.persistence.BaseAuditableEntity;

import jakarta.persistence.*;

import java.util.Locale;
import java.util.Objects;

@Entity
@Table(name = "property_contacts")
public class PropertyContact extends BaseAuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "property_id", nullable = false, unique = true)
    private Property property;

    @Column(name = "contact_name", length = 150, nullable = false)
    private String contactName;

    @Column(name = "phone_number", length = 20)
    private String phoneNumber;

    @Column(name = "email", length = 254)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(name = "preferred_contact_method", length = 20, nullable = false)
    private PreferredContactMethod preferredContactMethod;

    protected PropertyContact() {
    }

    public PropertyContact(
            Property property,
            String contactName,
            String phoneNumber,
            String email,
            PreferredContactMethod preferredContactMethod
    ) {
        this.property = Objects.requireNonNull(property, "Property cannot be null");
        updateDetails(contactName, phoneNumber, email, preferredContactMethod);
    }

    public void updateDetails(
            String contactName,
            String phoneNumber,
            String email,
            PreferredContactMethod preferredContactMethod
    ) {
        String normalizedName = trimToNull(contactName);
        if (normalizedName == null) {
            throw new BusinessValidationException("contactName cannot be blank.");
        }

        PreferredContactMethod method = Objects.requireNonNull(
                preferredContactMethod,
                "preferredContactMethod is required."
        );

        String normalizedPhone = trimToNull(phoneNumber);
        String rawEmail = trimToNull(email);
        String normalizedEmail = rawEmail == null ? null : rawEmail.toLowerCase(Locale.ROOT);

        validateContactChannels(method, normalizedPhone, normalizedEmail);

        this.contactName = normalizedName;
        this.phoneNumber = normalizedPhone;
        this.email = normalizedEmail;
        this.preferredContactMethod = method;
    }

    private static void validateContactChannels(
            PreferredContactMethod method,
            String phoneNumber,
            String email
    ) {
        switch (method) {
            case PHONE -> {
                if (phoneNumber == null) {
                    throw new BusinessValidationException(
                            "phoneNumber is required when preferredContactMethod is PHONE."
                    );
                }
            }
            case EMAIL -> {
                if (email == null) {
                    throw new BusinessValidationException(
                            "email is required when preferredContactMethod is EMAIL."
                    );
                }
            }
            case EITHER -> {
                if (phoneNumber == null && email == null) {
                    throw new BusinessValidationException(
                            "At least one of phoneNumber or email must be provided."
                    );
                }
            }
        }
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    public Long getId() {
        return id;
    }

    public Property getProperty() {
        return property;
    }

    public String getContactName() {
        return contactName;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public String getEmail() {
        return email;
    }

    public PreferredContactMethod getPreferredContactMethod() {
        return preferredContactMethod;
    }
}
