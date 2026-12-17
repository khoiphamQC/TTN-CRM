package com.ttncrm.outsourcing.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "delivery_handovers")
public class DeliveryHandoverEntity {

    @Id
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "opportunity_id", nullable = false)
    private UUID opportunityId;

    @Column(name = "requirement_brief_id")
    private UUID requirementBriefId;

    @Column(name = "delivery_manager_id")
    private UUID deliveryManagerId;

    @Column(name = "handed_over_by", nullable = false)
    private UUID handedOverBy;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private HandoverStatus status;

    @Column(name = "project_summary")
    private String projectSummary;

    @Column(name = "key_commitments")
    private String keyCommitments;

    @Column(name = "risks_and_notes")
    private String risksAndNotes;

    @Column(name = "accepted_at")
    private Instant acceptedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected DeliveryHandoverEntity() {}

    public DeliveryHandoverEntity(
            UUID id,
            UUID tenantId,
            UUID opportunityId,
            UUID requirementBriefId,
            UUID deliveryManagerId,
            UUID handedOverBy,
            String projectSummary,
            String keyCommitments,
            String risksAndNotes
    ) {
        Instant now = Instant.now();
        this.id = id;
        this.tenantId = tenantId;
        this.opportunityId = opportunityId;
        this.requirementBriefId = requirementBriefId;
        this.deliveryManagerId = deliveryManagerId;
        this.handedOverBy = handedOverBy;
        this.status = HandoverStatus.PENDING;
        this.projectSummary = projectSummary;
        this.keyCommitments = keyCommitments;
        this.risksAndNotes = risksAndNotes;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void transitionTo(HandoverStatus nextStatus, String risksAndNotes) {
        this.status = nextStatus;
        if (risksAndNotes != null && !risksAndNotes.isBlank()) {
            this.risksAndNotes = risksAndNotes;
        }
        if (nextStatus == HandoverStatus.ACCEPTED) {
            this.acceptedAt = Instant.now();
        }
        this.updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getOpportunityId() {
        return opportunityId;
    }

    public UUID getRequirementBriefId() {
        return requirementBriefId;
    }

    public UUID getDeliveryManagerId() {
        return deliveryManagerId;
    }

    public UUID getHandedOverBy() {
        return handedOverBy;
    }

    public HandoverStatus getStatus() {
        return status;
    }

    public String getProjectSummary() {
        return projectSummary;
    }

    public String getKeyCommitments() {
        return keyCommitments;
    }

    public String getRisksAndNotes() {
        return risksAndNotes;
    }

    public Instant getAcceptedAt() {
        return acceptedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
