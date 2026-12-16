package com.ttncrm.crm.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "leads")
public class LeadEntity {

    @Id
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "full_name", nullable = false)
    private String fullName;

    @Column(name = "company_name")
    private String companyName;

    private String email;

    @Column(length = 64)
    private String phone;

    @Column(length = 64)
    private String source;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private LeadStatus status;

    @Column(name = "owner_id")
    private UUID ownerId;

    @Column(name = "converted_account_id")
    private UUID convertedAccountId;

    @Column(name = "converted_contact_id")
    private UUID convertedContactId;

    @Column(name = "converted_opportunity_id")
    private UUID convertedOpportunityId;

    @Column(name = "converted_at")
    private Instant convertedAt;

    @Column(name = "created_by", nullable = false)
    private UUID createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected LeadEntity() {}

    public LeadEntity(
            UUID id,
            UUID tenantId,
            String fullName,
            String companyName,
            String email,
            String phone,
            String source,
            UUID ownerId,
            UUID createdBy
    ) {
        Instant now = Instant.now();
        this.id = id;
        this.tenantId = tenantId;
        this.fullName = fullName;
        this.companyName = companyName;
        this.email = email;
        this.phone = phone;
        this.source = source;
        this.status = LeadStatus.NEW;
        this.ownerId = ownerId;
        this.createdBy = createdBy;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public UUID getTenantId() { return tenantId; }
    public String getFullName() { return fullName; }
    public String getCompanyName() { return companyName; }
    public String getEmail() { return email; }
    public String getPhone() { return phone; }
    public String getSource() { return source; }
    public LeadStatus getStatus() { return status; }
    public UUID getOwnerId() { return ownerId; }
    public UUID getConvertedAccountId() { return convertedAccountId; }
    public UUID getConvertedContactId() { return convertedContactId; }
    public UUID getConvertedOpportunityId() { return convertedOpportunityId; }
    public Instant getConvertedAt() { return convertedAt; }
    public UUID getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void updateDetails(
            String fullName,
            String companyName,
            String email,
            String phone,
            String source,
            LeadStatus status,
            UUID ownerId
    ) {
        if (fullName != null) this.fullName = fullName;
        if (companyName != null) this.companyName = companyName;
        if (email != null) this.email = email;
        if (phone != null) this.phone = phone;
        if (source != null) this.source = source;
        if (status != null) this.status = status;
        if (ownerId != null) this.ownerId = ownerId;
        this.updatedAt = Instant.now();
    }

    public void markConverted(UUID accountId, UUID contactId, UUID opportunityId) {
        Instant now = Instant.now();
        this.status = LeadStatus.CONVERTED;
        this.convertedAccountId = accountId;
        this.convertedContactId = contactId;
        this.convertedOpportunityId = opportunityId;
        this.convertedAt = now;
        this.updatedAt = now;
    }
}
