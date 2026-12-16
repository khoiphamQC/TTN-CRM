package com.ttncrm.crm.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "accounts")
public class AccountEntity {

    @Id
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(nullable = false)
    private String name;

    @Column(length = 128)
    private String industry;

    private String website;

    @Column(length = 100)
    private String country;

    @Column(name = "company_size", length = 64)
    private String companySize;

    @Column(name = "owner_id")
    private UUID ownerId;

    private String notes;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected AccountEntity() {}

    public AccountEntity(
            UUID id,
            UUID tenantId,
            String name,
            String industry,
            String website,
            String country,
            UUID ownerId
    ) {
        Instant now = Instant.now();
        this.id = id;
        this.tenantId = tenantId;
        this.name = name;
        this.industry = industry;
        this.website = website;
        this.country = country;
        this.ownerId = ownerId;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public UUID getTenantId() { return tenantId; }
    public String getName() { return name; }
    public String getIndustry() { return industry; }
    public String getWebsite() { return website; }
    public String getCountry() { return country; }
    public String getCompanySize() { return companySize; }
    public UUID getOwnerId() { return ownerId; }
    public String getNotes() { return notes; }
    public Instant getCreatedAt() { return createdAt; }
}
