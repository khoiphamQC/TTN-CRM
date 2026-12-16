package com.ttncrm.sales.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "opportunities")
public class OpportunityEntity {

    @Id
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "account_id", nullable = false)
    private UUID accountId;

    @Column(name = "primary_contact_id")
    private UUID primaryContactId;

    @Column(name = "stage_id", nullable = false)
    private UUID stageId;

    @Column(nullable = false)
    private String title;

    @Column(name = "estimated_value", precision = 15, scale = 2)
    private BigDecimal estimatedValue;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(name = "expected_close_date")
    private LocalDate expectedCloseDate;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Column(name = "presales_id")
    private UUID presalesId;

    @Column(name = "lost_reason")
    private String lostReason;

    @Column(name = "closed_at")
    private Instant closedAt;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected OpportunityEntity() {}

    public OpportunityEntity(
            UUID id,
            UUID tenantId,
            UUID accountId,
            UUID primaryContactId,
            UUID stageId,
            String title,
            BigDecimal estimatedValue,
            String currency,
            UUID ownerId
    ) {
        Instant now = Instant.now();
        this.id = id;
        this.tenantId = tenantId;
        this.accountId = accountId;
        this.primaryContactId = primaryContactId;
        this.stageId = stageId;
        this.title = title;
        this.estimatedValue = estimatedValue;
        this.currency = currency != null ? currency : "USD";
        this.ownerId = ownerId;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public UUID getTenantId() {
        return tenantId;
    }

    public UUID getAccountId() {
        return accountId;
    }

    public UUID getStageId() {
        return stageId;
    }

    public String getTitle() {
        return title;
    }

    public BigDecimal getEstimatedValue() {
        return estimatedValue;
    }

    public UUID getPrimaryContactId() {
        return primaryContactId;
    }

    public String getCurrency() {
        return currency;
    }

    public LocalDate getExpectedCloseDate() {
        return expectedCloseDate;
    }

    public UUID getOwnerId() {
        return ownerId;
    }

    public UUID getPresalesId() {
        return presalesId;
    }

    public String getLostReason() {
        return lostReason;
    }

    public Instant getClosedAt() {
        return closedAt;
    }

    public Instant getDeletedAt() {
        return deletedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void updateDetails(
            String title,
            BigDecimal estimatedValue,
            String currency,
            LocalDate expectedCloseDate
    ) {
        if (title != null && !title.isBlank()) {
            this.title = title;
        }
        if (estimatedValue != null) {
            this.estimatedValue = estimatedValue;
        }
        if (currency != null && !currency.isBlank()) {
            this.currency = currency;
        }
        this.expectedCloseDate = expectedCloseDate;
        this.updatedAt = Instant.now();
    }

    public void changeStage(UUID nextStageId, boolean closedWon, boolean closedLost, String lostReason) {
        this.stageId = nextStageId;
        if (closedWon || closedLost) {
            this.closedAt = Instant.now();
            this.lostReason = closedLost ? lostReason : null;
        } else {
            this.closedAt = null;
            this.lostReason = null;
        }
        this.updatedAt = Instant.now();
    }

    public void assignPresales(UUID presalesId) {
        this.presalesId = presalesId;
        this.updatedAt = Instant.now();
    }
}
