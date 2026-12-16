package com.ttncrm.crm.web;

import com.ttncrm.crm.application.AccountService;
import com.ttncrm.crm.web.CrmDtos.AccountDetailResponse;
import com.ttncrm.crm.web.CrmDtos.AccountResponse;
import com.ttncrm.crm.web.CrmDtos.ContactResponse;
import com.ttncrm.crm.web.CrmDtos.CreateAccountRequest;
import com.ttncrm.crm.web.CrmDtos.CreateContactRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/accounts")
public class AccountController {

    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @GetMapping
    public ResponseEntity<List<AccountResponse>> list() {
        return ResponseEntity.ok(accountService.listAccounts());
    }

    @PostMapping
    public ResponseEntity<AccountResponse> create(@Valid @RequestBody CreateAccountRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(accountService.createAccount(request));
    }

    @GetMapping("/{accountId}")
    public ResponseEntity<AccountDetailResponse> detail(@PathVariable UUID accountId) {
        return ResponseEntity.ok(accountService.getAccountDetail(accountId));
    }

    @PostMapping("/{accountId}/contacts")
    public ResponseEntity<ContactResponse> addContact(
            @PathVariable UUID accountId,
            @Valid @RequestBody CreateContactRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(accountService.addContact(accountId, request));
    }
}
