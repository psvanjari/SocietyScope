
package com.societyscope.dataimport.entity;

import com.societyscope.infrastructure.persistence.BaseAuditableEntity;
import jakarta.persistence.*;

@Entity
@Table(name = "data_sources")
public class DataSource extends BaseAuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(
            name = "source_code",
            length = 50,
            nullable = false,
            unique = true
    )
    private String sourceCode;

    @Column(
            name = "source_name",
            length = 150,
            nullable = false
    )
    private String sourceName;

    @Column(
            name = "source_type",
            length = 40,
            nullable = false
    )
    private String sourceType;

    @Column(name = "is_active", nullable = false)
    private boolean isActive;

    protected DataSource() {
    }

    public Long getId() {
        return id;
    }

    public String getSourceCode() {
        return sourceCode;
    }

    public String getSourceName() {
        return sourceName;
    }

    public String getSourceType() {
        return sourceType;
    }

    public boolean isActive() {
        return isActive;
    }
}
