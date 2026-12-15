package com.ttncrm.tenancy.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "tenants")
public class TenantEntity {

    @Id
    private UUID id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, unique = true, length = 128)
    private String slug;

    @Column(nullable = false, length = 32)
    private String status;

    @Column(name = "plan_tier", nullable = false, length = 32)
    private String planTier;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected TenantEntity() {}

    public TenantEntity(UUID id, String name, String slug) {
        Instant now = Instant.now();
        this.id = id;
        this.name = name;
        this.slug = slug;
        this.status = "ACTIVE";
        this.planTier = "SHARED_TIER_1";
        this.createdAt = now;
        this.updatedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getSlug() {
        return slug;
    }

    public String getStatus() {
        return status;
    }

    public String getPlanTier() {
        return planTier;
    }
}
