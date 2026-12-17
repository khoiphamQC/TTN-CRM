package com.ttncrm.outsourcing.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "requirement_briefs")
public class RequirementBriefEntity {

    @Id
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "opportunity_id", nullable = false)
    private UUID opportunityId;

    @Enumerated(EnumType.STRING)
    @Column(name = "project_type", nullable = false, length = 32)
    private ProjectType projectType;

    @Column
    private String summary;

    @Column(name = "scope_description")
    private String scopeDescription;

    @Column(name = "proposed_tech_stack")
    private String proposedTechStack;

    @Column(name = "target_timeline")
    private String targetTimeline;

    @Column(name = "budget_min", precision = 15, scale = 2)
    private BigDecimal budgetMin;

    @Column(name = "budget_max", precision = 15, scale = 2)
    private BigDecimal budgetMax;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(name = "presales_notes")
    private String presalesNotes;

    @Column(name = "updated_by")
    private UUID updatedBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected RequirementBriefEntity() {}

    public RequirementBriefEntity(
            UUID id,
            UUID tenantId,
            UUID opportunityId,
            ProjectType projectType,
            String summary,
            String scopeDescription,
            String proposedTechStack,
            String targetTimeline,
            BigDecimal budgetMin,
            BigDecimal budgetMax,
            String currency,
            String presalesNotes,
            UUID updatedBy
    ) {
        Instant now = Instant.now();
        this.id = id;
        this.tenantId = tenantId;
        this.opportunityId = opportunityId;
        this.projectType = projectType;
        this.summary = summary;
        this.scopeDescription = scopeDescription;
        this.proposedTechStack = proposedTechStack;
        this.targetTimeline = targetTimeline;
        this.budgetMin = budgetMin;
        this.budgetMax = budgetMax;
        this.currency = currency != null ? currency : "USD";
        this.presalesNotes = presalesNotes;
        this.updatedBy = updatedBy;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void update(
            ProjectType projectType,
            String summary,
            String scopeDescription,
            String proposedTechStack,
            String targetTimeline,
            BigDecimal budgetMin,
            BigDecimal budgetMax,
            String currency,
            String presalesNotes,
            UUID updatedBy
    ) {
        this.projectType = projectType;
        this.summary = summary;
        this.scopeDescription = scopeDescription;
        this.proposedTechStack = proposedTechStack;
        this.targetTimeline = targetTimeline;
        this.budgetMin = budgetMin;
        this.budgetMax = budgetMax;
        this.currency = currency != null ? currency : "USD";
        this.presalesNotes = presalesNotes;
        this.updatedBy = updatedBy;
        this.updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getOpportunityId() {
        return opportunityId;
    }

    public ProjectType getProjectType() {
        return projectType;
    }

    public String getSummary() {
        return summary;
    }

    public String getScopeDescription() {
        return scopeDescription;
    }

    public String getProposedTechStack() {
        return proposedTechStack;
    }

    public String getTargetTimeline() {
        return targetTimeline;
    }

    public BigDecimal getBudgetMin() {
        return budgetMin;
    }

    public BigDecimal getBudgetMax() {
        return budgetMax;
    }

    public String getCurrency() {
        return currency;
    }

    public String getPresalesNotes() {
        return presalesNotes;
    }

    public UUID getUpdatedBy() {
        return updatedBy;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
