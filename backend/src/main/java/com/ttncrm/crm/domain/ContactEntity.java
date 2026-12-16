package com.ttncrm.crm.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "contacts")
public class ContactEntity {

    @Id
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "account_id", nullable = false)
    private UUID accountId;

    @Column(name = "full_name", nullable = false)
    private String fullName;

    private String email;

    @Column(length = 64)
    private String phone;

    @Column(name = "job_title", length = 128)
    private String jobTitle;

    @Column(name = "is_primary", nullable = false)
    private boolean primary;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ContactEntity() {}

    public ContactEntity(
            UUID id,
            UUID tenantId,
            UUID accountId,
            String fullName,
            String email,
            String phone,
            String jobTitle,
            boolean primary
    ) {
        Instant now = Instant.now();
        this.id = id;
        this.tenantId = tenantId;
        this.accountId = accountId;
        this.fullName = fullName;
        this.email = email;
        this.phone = phone;
        this.jobTitle = jobTitle;
        this.primary = primary;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public UUID getAccountId() { return accountId; }
    public String getFullName() { return fullName; }
    public String getEmail() { return email; }
    public String getPhone() { return phone; }
    public String getJobTitle() { return jobTitle; }
    public boolean isPrimary() { return primary; }
}
