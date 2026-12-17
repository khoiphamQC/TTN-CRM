package com.ttncrm.commercial.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "estimation_items")
public class EstimationItemEntity {

    @Id
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "estimation_id", nullable = false)
    private UUID estimationId;

    @Column(name = "role_name", nullable = false, length = 100)
    private String roleName;

    @Column(nullable = false, length = 32)
    private String seniority;

    @Column(name = "man_days", nullable = false, precision = 10, scale = 2)
    private BigDecimal manDays;

    @Column(name = "unit_rate", nullable = false, precision = 15, scale = 2)
    private BigDecimal unitRate;

    @Column(name = "line_total", nullable = false, precision = 15, scale = 2)
    private BigDecimal lineTotal;

    @Column(nullable = false)
    private int position;

    protected EstimationItemEntity() {}

    public EstimationItemEntity(
            UUID id,
            UUID tenantId,
            UUID estimationId,
            String roleName,
            String seniority,
            BigDecimal manDays,
            BigDecimal unitRate,
            BigDecimal lineTotal,
            int position
    ) {
        this.id = id;
        this.tenantId = tenantId;
        this.estimationId = estimationId;
        this.roleName = roleName;
        this.seniority = seniority != null ? seniority : "SENIOR";
        this.manDays = manDays;
        this.unitRate = unitRate;
        this.lineTotal = lineTotal;
        this.position = position;
    }

    public UUID getId() {
        return id;
    }

    public String getRoleName() {
        return roleName;
    }

    public String getSeniority() {
        return seniority;
    }

    public BigDecimal getManDays() {
        return manDays;
    }

    public BigDecimal getUnitRate() {
        return unitRate;
    }

    public BigDecimal getLineTotal() {
        return lineTotal;
    }

    public int getPosition() {
        return position;
    }
}
