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
@Table(name = "contracts")
public class ContractEntity {

    @Id
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "opportunity_id", nullable = false)
    private UUID opportunityId;

    @Column(name = "quotation_id")
    private UUID quotationId;

    @Column(name = "contract_number", nullable = false, length = 64)
    private String contractNumber;

    @Column(nullable = false)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private ContractStatus status;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(name = "contract_value", nullable = false, precision = 15, scale = 2)
    private BigDecimal contractValue;

    @Column(name = "signed_at")
    private LocalDate signedAt;

    @Column(name = "start_date")
    private LocalDate startDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    @Column(name = "created_by", nullable = false)
    private UUID createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ContractEntity() {}

    public ContractEntity(
            UUID id,
            UUID tenantId,
            UUID opportunityId,
            UUID quotationId,
            String contractNumber,
            String title,
            String currency,
            BigDecimal contractValue,
            LocalDate signedAt,
            LocalDate startDate,
            LocalDate endDate,
            UUID createdBy
    ) {
        Instant now = Instant.now();
        this.id = id;
        this.tenantId = tenantId;
        this.opportunityId = opportunityId;
        this.quotationId = quotationId;
        this.contractNumber = contractNumber;
        this.title = title;
        this.status = ContractStatus.DRAFT;
        this.currency = currency != null ? currency : "USD";
        this.contractValue = contractValue;
        this.signedAt = signedAt;
        this.startDate = startDate;
        this.endDate = endDate;
        this.createdBy = createdBy;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void updateStatus(ContractStatus nextStatus, LocalDate signedAt) {
        this.status = nextStatus;
        if (signedAt != null) {
            this.signedAt = signedAt;
        }
        this.updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getOpportunityId() {
        return opportunityId;
    }

    public UUID getQuotationId() {
        return quotationId;
    }

    public String getContractNumber() {
        return contractNumber;
    }

    public String getTitle() {
        return title;
    }

    public ContractStatus getStatus() {
        return status;
    }

    public String getCurrency() {
        return currency;
    }

    public BigDecimal getContractValue() {
        return contractValue;
    }

    public LocalDate getSignedAt() {
        return signedAt;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
