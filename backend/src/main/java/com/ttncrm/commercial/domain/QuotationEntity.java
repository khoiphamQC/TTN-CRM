package com.ttncrm.commercial.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "quotations")
public class QuotationEntity {

    @Id
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "opportunity_id", nullable = false)
    private UUID opportunityId;

    @Column(name = "estimation_id")
    private UUID estimationId;

    @Column(name = "version_number", nullable = false)
    private int versionNumber;

    @Column(nullable = false)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private QuotationStatus status;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal subtotal;

    @Column(name = "discount_pct", nullable = false, precision = 5, scale = 2)
    private BigDecimal discountPct;

    @Column(name = "total_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal totalAmount;

    @Column(name = "valid_until")
    private LocalDate validUntil;

    @Column
    private String notes;

    @Column(name = "created_by", nullable = false)
    private UUID createdBy;

    @Column(name = "approved_by")
    private UUID approvedBy;

    @Column(name = "approved_at")
    private Instant approvedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected QuotationEntity() {}

    public QuotationEntity(
            UUID id,
            UUID tenantId,
            UUID opportunityId,
            UUID estimationId,
            int versionNumber,
            String title,
            String currency,
            BigDecimal subtotal,
            BigDecimal discountPct,
            BigDecimal totalAmount,
            LocalDate validUntil,
            String notes,
            UUID createdBy
    ) {
        Instant now = Instant.now();
        this.id = id;
        this.tenantId = tenantId;
        this.opportunityId = opportunityId;
        this.estimationId = estimationId;
        this.versionNumber = versionNumber;
        this.title = title;
        this.status = QuotationStatus.DRAFT;
        this.currency = currency != null ? currency : "USD";
        this.subtotal = subtotal;
        this.discountPct = discountPct != null ? discountPct : BigDecimal.ZERO;
        this.totalAmount = totalAmount;
        this.validUntil = validUntil;
        this.notes = notes;
        this.createdBy = createdBy;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void updateDraft(
            String title,
            String currency,
            BigDecimal subtotal,
            BigDecimal discountPct,
            BigDecimal totalAmount,
            LocalDate validUntil,
            String notes
    ) {
        this.title = title;
        this.currency = currency != null ? currency : "USD";
        this.subtotal = subtotal;
        this.discountPct = discountPct != null ? discountPct : BigDecimal.ZERO;
        this.totalAmount = totalAmount;
        this.validUntil = validUntil;
        this.notes = notes;
        this.updatedAt = Instant.now();
    }

    public void transitionTo(QuotationStatus nextStatus, UUID actorId) {
        this.status = nextStatus;
        if (nextStatus == QuotationStatus.APPROVED) {
            this.approvedBy = actorId;
            this.approvedAt = Instant.now();
        }
        this.updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getOpportunityId() {
        return opportunityId;
    }

    public UUID getEstimationId() {
        return estimationId;
    }

    public int getVersionNumber() {
        return versionNumber;
    }

    public String getTitle() {
        return title;
    }

    public QuotationStatus getStatus() {
        return status;
    }

    public String getCurrency() {
        return currency;
    }

    public BigDecimal getSubtotal() {
        return subtotal;
    }

    public BigDecimal getDiscountPct() {
        return discountPct;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public LocalDate getValidUntil() {
        return validUntil;
    }

    public String getNotes() {
        return notes;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }

    public UUID getApprovedBy() {
        return approvedBy;
    }

    public Instant getApprovedAt() {
        return approvedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
