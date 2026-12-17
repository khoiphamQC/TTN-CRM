package com.ttncrm.outsourcing.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "handover_checklist_items")
public class HandoverChecklistItemEntity {

    @Id
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "handover_id", nullable = false)
    private UUID handoverId;

    @Column(nullable = false)
    private String title;

    @Column(name = "is_completed", nullable = false)
    private boolean completed;

    @Column(name = "completed_by")
    private UUID completedBy;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(nullable = false)
    private int position;

    protected HandoverChecklistItemEntity() {}

    public HandoverChecklistItemEntity(
            UUID id,
            UUID tenantId,
            UUID handoverId,
            String title,
            int position
    ) {
        this.id = id;
        this.tenantId = tenantId;
        this.handoverId = handoverId;
        this.title = title;
        this.completed = false;
        this.position = position;
    }

    public void setCompleted(boolean completed, UUID actorId) {
        this.completed = completed;
        if (completed) {
            this.completedBy = actorId;
            this.completedAt = Instant.now();
        } else {
            this.completedBy = null;
            this.completedAt = null;
        }
    }

    public UUID getId() {
        return id;
    }

    public UUID getHandoverId() {
        return handoverId;
    }

    public String getTitle() {
        return title;
    }

    public boolean isCompleted() {
        return completed;
    }

    public UUID getCompletedBy() {
        return completedBy;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public int getPosition() {
        return position;
    }
}
