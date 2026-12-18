package com.ttncrm.success.web;

import com.ttncrm.success.application.CustomerSuccessService;
import com.ttncrm.success.web.CustomerSuccessDtos.CreateUpsellRequest;
import com.ttncrm.success.web.CustomerSuccessDtos.CustomerSuccessContractItem;
import com.ttncrm.success.web.CustomerSuccessDtos.CustomerSuccessOverviewResponse;
import com.ttncrm.success.web.CustomerSuccessDtos.UpdateHealthRequest;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/customer-success")
public class CustomerSuccessController {

    private final CustomerSuccessService customerSuccessService;

    public CustomerSuccessController(CustomerSuccessService customerSuccessService) {
        this.customerSuccessService = customerSuccessService;
    }

    @GetMapping("/contracts")
    public CustomerSuccessOverviewResponse overview() {
        return customerSuccessService.listOverview();
    }

    @PutMapping("/contracts/{contractId}")
    public CustomerSuccessContractItem updateHealth(
            @PathVariable UUID contractId,
            @Valid @RequestBody UpdateHealthRequest request
    ) {
        return customerSuccessService.updateHealth(contractId, request);
    }

    @PostMapping("/contracts/{contractId}/upsell")
    @ResponseStatus(HttpStatus.CREATED)
    public CustomerSuccessContractItem createUpsell(
            @PathVariable UUID contractId,
            @Valid @RequestBody CreateUpsellRequest request
    ) {
        return customerSuccessService.createUpsellOpportunity(contractId, request);
    }
}
