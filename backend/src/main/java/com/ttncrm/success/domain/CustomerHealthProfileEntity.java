package com.ttncrm.success.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "customer_health_profiles")
public class CustomerHealthProfileEntity {

    @Id
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "contract_id", nullable = false)
    private UUID contractId;

    @Column(name = "health_score", nullable = false)
    private int healthScore;

    @Enumerated(EnumType.STRING)
    @Column(name = "health_status", nullable = false, length = 24)
    private HealthStatus healthStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "renewal_status", nullable = false, length = 32)
    private RenewalStatus renewalStatus;

    @Column(name = "renewal_target_date")
    private LocalDate renewalTargetDate;

    @Column(name = "last_checkin_at")
    private Instant lastCheckinAt;

    @Column(name = "upsell_opportunity_id")
    private UUID upsellOpportunityId;

    @Column(name = "notes")
    private String notes;

    @Column(name = "updated_by", nullable = false)
    private UUID updatedBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected CustomerHealthProfileEntity() {}

    public CustomerHealthProfileEntity(
            UUID id,
            UUID tenantId,
            UUID contractId,
            int healthScore,
            RenewalStatus renewalStatus,
            LocalDate renewalTargetDate,
            UUID updatedBy
    ) {
        this.id = id;
        this.tenantId = tenantId;
        this.contractId = contractId;
        this.healthScore = healthScore;
        this.healthStatus = HealthStatus.fromScore(healthScore);
        this.renewalStatus = renewalStatus;
        this.renewalTargetDate = renewalTargetDate;
        this.updatedBy = updatedBy;
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void updateHealth(
            int healthScore,
            RenewalStatus renewalStatus,
            LocalDate renewalTargetDate,
            String notes,
            UUID updatedBy
    ) {
        this.healthScore = healthScore;
        this.healthStatus = HealthStatus.fromScore(healthScore);
        this.renewalStatus = renewalStatus;
        this.renewalTargetDate = renewalTargetDate;
        this.notes = notes;
        this.lastCheckinAt = Instant.now();
        this.updatedBy = updatedBy;
        this.updatedAt = Instant.now();
    }

    public void linkUpsellOpportunity(UUID upsellOpportunityId, UUID updatedBy) {
        this.upsellOpportunityId = upsellOpportunityId;
        if (this.renewalStatus == RenewalStatus.MONITORING) {
            this.renewalStatus = RenewalStatus.RENEWAL_PROPOSED;
        }
        this.updatedBy = updatedBy;
        this.updatedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getTenantId() { return tenantId; }
    public UUID getContractId() { return contractId; }
    public int getHealthScore() { return healthScore; }
    public HealthStatus getHealthStatus() { return healthStatus; }
    public RenewalStatus getRenewalStatus() { return renewalStatus; }
    public LocalDate getRenewalTargetDate() { return renewalTargetDate; }
    public Instant getLastCheckinAt() { return lastCheckinAt; }
    public UUID getUpsellOpportunityId() { return upsellOpportunityId; }
    public String getNotes() { return notes; }
    public UUID getUpdatedBy() { return updatedBy; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
