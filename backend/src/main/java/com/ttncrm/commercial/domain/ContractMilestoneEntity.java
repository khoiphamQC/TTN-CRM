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
@Table(name = "contract_milestones")
public class ContractMilestoneEntity {

    @Id
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "contract_id", nullable = false)
    private UUID contractId;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;

    @Column(name = "due_date")
    private LocalDate dueDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private MilestoneStatus status;

    @Column(name = "paid_at")
    private Instant paidAt;

    @Column(nullable = false)
    private int position;

    protected ContractMilestoneEntity() {}

    public ContractMilestoneEntity(
            UUID id,
            UUID tenantId,
            UUID contractId,
            String title,
            BigDecimal amount,
            LocalDate dueDate,
            int position
    ) {
        this.id = id;
        this.tenantId = tenantId;
        this.contractId = contractId;
        this.title = title;
        this.amount = amount;
        this.dueDate = dueDate;
        this.status = MilestoneStatus.PLANNED;
        this.position = position;
    }

    public void updateStatus(MilestoneStatus nextStatus) {
        this.status = nextStatus;
        if (nextStatus == MilestoneStatus.PAID) {
            this.paidAt = Instant.now();
        } else {
            this.paidAt = null;
        }
    }

    public UUID getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public MilestoneStatus getStatus() {
        return status;
    }

    public Instant getPaidAt() {
        return paidAt;
    }

    public int getPosition() {
        return position;
    }
}
