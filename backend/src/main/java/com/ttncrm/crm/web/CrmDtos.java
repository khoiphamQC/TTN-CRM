package com.ttncrm.crm.web;

import com.ttncrm.crm.domain.LeadStatus;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class CrmDtos {

    private CrmDtos() {}

    public record CreateLeadRequest(
            @NotBlank @Size(max = 255) String fullName,
            @Size(max = 255) String companyName,
            @Email @Size(max = 255) String email,
            @Size(max = 64) String phone,
            @Size(max = 64) String source,
            UUID ownerId
    ) {}

    public record UpdateLeadRequest(
            @Size(min = 1, max = 255) String fullName,
            @Size(max = 255) String companyName,
            @Email @Size(max = 255) String email,
            @Size(max = 64) String phone,
            @Size(max = 64) String source,
            LeadStatus status,
            UUID ownerId
    ) {}

    public record ConvertLeadRequest(
            UUID existingAccountId,
            @Size(max = 255) String accountName,
            @NotBlank @Size(max = 255) String contactFullName,
            @Email @Size(max = 255) String contactEmail,
            @Size(max = 64) String contactPhone,
            @Size(max = 128) String contactJobTitle,
            @NotBlank @Size(max = 255) String opportunityTitle,
            @DecimalMin("0.00") BigDecimal estimatedValue,
            @Size(min = 3, max = 3) String currency
    ) {}

    public record LeadResponse(
            UUID id,
            String fullName,
            String companyName,
            String email,
            String phone,
            String source,
            LeadStatus status,
            UUID ownerId,
            UUID convertedAccountId,
            UUID convertedContactId,
            UUID convertedOpportunityId,
            Instant convertedAt,
            Instant createdAt,
            Instant updatedAt
    ) {}

    public record ConvertLeadResponse(
            UUID leadId,
            UUID accountId,
            UUID contactId,
            UUID opportunityId
    ) {}

    public record CreateAccountRequest(
            @NotBlank @Size(max = 255) String name,
            @Size(max = 128) String industry,
            @Size(max = 255) String website,
            @Size(max = 100) String country
    ) {}

    public record CreateContactRequest(
            @NotBlank @Size(max = 255) String fullName,
            @Email @Size(max = 255) String email,
            @Size(max = 64) String phone,
            @Size(max = 128) String jobTitle,
            boolean primary
    ) {}

    public record ContactResponse(
            UUID id,
            UUID accountId,
            String fullName,
            String email,
            String phone,
            String jobTitle,
            boolean primary
    ) {}

    public record AccountResponse(
            UUID id,
            String name,
            String industry,
            String website,
            String country,
            UUID ownerId,
            Instant createdAt
    ) {}

    public record AccountDetailResponse(
            AccountResponse account,
            List<ContactResponse> contacts
    ) {}
}
