package com.ttncrm.commercial.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "resource_estimations")
public class ResourceEstimationEntity {

    @Id
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "opportunity_id", nullable = false)
    private UUID opportunityId;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(name = "total_man_days", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalManDays;

    @Column(name = "total_cost", nullable = false, precision = 15, scale = 2)
    private BigDecimal totalCost;

    @Column
    private String notes;

    @Column(name = "created_by", nullable = false)
    private UUID createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ResourceEstimationEntity() {}

    public ResourceEstimationEntity(
            UUID id,
            UUID tenantId,
            UUID opportunityId,
            String title,
            String currency,
            BigDecimal totalManDays,
            BigDecimal totalCost,
            String notes,
            UUID createdBy
    ) {
        Instant now = Instant.now();
        this.id = id;
        this.tenantId = tenantId;
        this.opportunityId = opportunityId;
        this.title = title;
        this.currency = currency != null ? currency : "USD";
        this.totalManDays = totalManDays;
        this.totalCost = totalCost;
        this.notes = notes;
        this.createdBy = createdBy;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public UUID getOpportunityId() {
        return opportunityId;
    }

    public String getTitle() {
        return title;
    }

    public String getCurrency() {
        return currency;
    }

    public BigDecimal getTotalManDays() {
        return totalManDays;
    }

    public BigDecimal getTotalCost() {
        return totalCost;
    }

    public String getNotes() {
        return notes;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
