package com.ttncrm.crm.application;

import com.ttncrm.crm.domain.AccountEntity;
import com.ttncrm.crm.domain.ContactEntity;
import com.ttncrm.crm.persistence.AccountRepository;
import com.ttncrm.crm.persistence.ContactRepository;
import com.ttncrm.crm.web.CrmDtos.AccountDetailResponse;
import com.ttncrm.crm.web.CrmDtos.AccountResponse;
import com.ttncrm.crm.web.CrmDtos.ContactResponse;
import com.ttncrm.crm.web.CrmDtos.CreateAccountRequest;
import com.ttncrm.crm.web.CrmDtos.CreateContactRequest;
import com.ttncrm.shared.exception.ApiException;
import com.ttncrm.shared.tenancy.TenantContext;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {

    private final AccountRepository accountRepository;
    private final ContactRepository contactRepository;

    public AccountService(AccountRepository accountRepository, ContactRepository contactRepository) {
        this.accountRepository = accountRepository;
        this.contactRepository = contactRepository;
    }

    @Transactional(readOnly = true)
    public List<AccountResponse> listAccounts() {
        return accountRepository.findAllByDeletedAtIsNullOrderByCreatedAtDesc().stream()
                .map(AccountService::toAccountResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public AccountDetailResponse getAccountDetail(UUID accountId) {
        UUID tenantId = TenantContext.requireTenantId();
        AccountEntity account = accountRepository.findByIdAndTenantIdAndDeletedAtIsNull(accountId, tenantId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ACCOUNT_NOT_FOUND", "Account not found"));

        var contacts = contactRepository.findAllByAccountIdAndDeletedAtIsNullOrderByPrimaryDescCreatedAtAsc(accountId)
                .stream()
                .map(AccountService::toContactResponse)
                .toList();

        return new AccountDetailResponse(toAccountResponse(account), contacts);
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ORG_ADMIN', 'SALES_MANAGER', 'SALES_REP')")
    public AccountResponse createAccount(CreateAccountRequest request) {
        var principal = TenantContext.get()
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentication required"));
        String name = request.name().trim();

        accountRepository.findByTenantIdAndNameIgnoreCaseAndDeletedAtIsNull(principal.tenantId(), name)
                .ifPresent(existing -> {
                    throw new ApiException(HttpStatus.CONFLICT, "ACCOUNT_EXISTS", "Account with this name already exists");
                });

        AccountEntity saved = accountRepository.save(new AccountEntity(
                UUID.randomUUID(),
                principal.tenantId(),
                name,
                trimOrNull(request.industry()),
                trimOrNull(request.website()),
                trimOrNull(request.country()),
                principal.userId()
        ));
        return toAccountResponse(saved);
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ORG_ADMIN', 'SALES_MANAGER', 'SALES_REP')")
    public ContactResponse addContact(UUID accountId, CreateContactRequest request) {
        UUID tenantId = TenantContext.requireTenantId();
        accountRepository.findByIdAndTenantIdAndDeletedAtIsNull(accountId, tenantId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ACCOUNT_NOT_FOUND", "Account not found"));

        ContactEntity saved = contactRepository.save(new ContactEntity(
                UUID.randomUUID(),
                tenantId,
                accountId,
                request.fullName().trim(),
                trimOrNull(request.email()),
                trimOrNull(request.phone()),
                trimOrNull(request.jobTitle()),
                request.primary()
        ));
        return toContactResponse(saved);
    }

    private static String trimOrNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    @Transactional(readOnly = true)
    public boolean existsActiveAccount(UUID accountId) {
        UUID tenantId = TenantContext.requireTenantId();
        return accountRepository.findByIdAndTenantIdAndDeletedAtIsNull(accountId, tenantId).isPresent();
    }

    @Transactional(readOnly = true)
    public boolean existsActiveContactForAccount(UUID contactId, UUID accountId) {
        return contactRepository.findAllByAccountIdAndDeletedAtIsNullOrderByPrimaryDescCreatedAtAsc(accountId)
                .stream()
                .anyMatch(c -> c.getId().equals(contactId));
    }

    @Transactional(readOnly = true)
    public java.util.Map<UUID, String> getAccountNamesMap() {
        return accountRepository.findAllByDeletedAtIsNullOrderByCreatedAtDesc().stream()
                .collect(java.util.stream.Collectors.toMap(AccountEntity::getId, AccountEntity::getName));
    }

    private static AccountResponse toAccountResponse(AccountEntity a) {
        return new AccountResponse(
                a.getId(),
                a.getName(),
                a.getIndustry(),
                a.getWebsite(),
                a.getCountry(),
                a.getOwnerId(),
                a.getCreatedAt()
        );
    }

    private static ContactResponse toContactResponse(ContactEntity c) {
        return new ContactResponse(
                c.getId(),
                c.getAccountId(),
                c.getFullName(),
                c.getEmail(),
                c.getPhone(),
                c.getJobTitle(),
                c.isPrimary()
        );
    }
}
