package com.ttncrm.sales.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "pipeline_stages")
public class PipelineStageEntity {

    @Id
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(nullable = false, length = 128)
    private String name;

    @Column(nullable = false, length = 64)
    private String code;

    @Column(nullable = false)
    private int position;

    @Column(nullable = false)
    private int probability;

    @Column(name = "is_closed_won", nullable = false)
    private boolean closedWon;

    @Column(name = "is_closed_lost", nullable = false)
    private boolean closedLost;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected PipelineStageEntity() {}

    public PipelineStageEntity(
            UUID id,
            UUID tenantId,
            String name,
            String code,
            int position,
            int probability,
            boolean closedWon,
            boolean closedLost
    ) {
        this.id = id;
        this.tenantId = tenantId;
        this.name = name;
        this.code = code;
        this.position = position;
        this.probability = probability;
        this.closedWon = closedWon;
        this.closedLost = closedLost;
        this.createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getTenantId() {
        return tenantId;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public int getPosition() {
        return position;
    }

    public int getProbability() {
        return probability;
    }

    public boolean isClosedWon() {
        return closedWon;
    }

    public void updateDetails(String name, int probability) {
        this.name = name;
        if (!this.closedWon && !this.closedLost) {
            this.probability = probability;
        }
    }

    public void updatePosition(int position) {
        this.position = position;
    }

    public boolean isClosedLost() {
        return closedLost;
    }
}
