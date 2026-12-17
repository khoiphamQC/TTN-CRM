package com.ttncrm.commercial.web;

import com.ttncrm.commercial.application.ContractService;
import com.ttncrm.commercial.web.CommercialDtos.ContractResponse;
import com.ttncrm.commercial.web.CommercialDtos.CreateContractRequest;
import com.ttncrm.commercial.web.CommercialDtos.MilestoneResponse;
import com.ttncrm.commercial.web.CommercialDtos.UpdateContractStatusRequest;
import com.ttncrm.commercial.web.CommercialDtos.UpdateMilestoneStatusRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/contracts")
public class ContractController {

    private final ContractService contractService;

    public ContractController(ContractService contractService) {
        this.contractService = contractService;
    }

    @GetMapping
    public List<ContractResponse> list() {
        return contractService.listContracts();
    }

    @PostMapping
    public ResponseEntity<ContractResponse> create(@Valid @RequestBody CreateContractRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(contractService.createContract(request));
    }

    @PatchMapping("/{contractId}/status")
    public ContractResponse updateStatus(
            @PathVariable UUID contractId,
            @Valid @RequestBody UpdateContractStatusRequest request
    ) {
        return contractService.updateStatus(contractId, request);
    }

    @PatchMapping("/{contractId}/milestones/{milestoneId}/status")
    public MilestoneResponse updateMilestoneStatus(
            @PathVariable UUID contractId,
            @PathVariable UUID milestoneId,
            @Valid @RequestBody UpdateMilestoneStatusRequest request
    ) {
        return contractService.updateMilestoneStatus(contractId, milestoneId, request);
    }
}
