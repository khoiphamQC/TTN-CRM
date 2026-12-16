package com.ttncrm.sales.web;

import com.ttncrm.sales.application.OpportunityService;
import com.ttncrm.sales.web.SalesDtos.AssignPresalesRequest;
import com.ttncrm.sales.web.SalesDtos.ChangeStageRequest;
import com.ttncrm.sales.web.SalesDtos.CreateOpportunityRequest;
import com.ttncrm.sales.web.SalesDtos.OpportunityResponse;
import com.ttncrm.sales.web.SalesDtos.UpdateOpportunityRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/opportunities")
public class OpportunityController {

    private final OpportunityService opportunityService;

    public OpportunityController(OpportunityService opportunityService) {
        this.opportunityService = opportunityService;
    }

    @GetMapping
    public List<OpportunityResponse> list(
            @RequestParam(required = false) UUID stageId,
            @RequestParam(required = false) String q
    ) {
        return opportunityService.listOpportunities(stageId, q);
    }

    @GetMapping("/{opportunityId}")
    public OpportunityResponse get(@PathVariable UUID opportunityId) {
        return opportunityService.getOpportunity(opportunityId);
    }

    @PostMapping
    public ResponseEntity<OpportunityResponse> create(@Valid @RequestBody CreateOpportunityRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(opportunityService.createOpportunity(request));
    }

    @PutMapping("/{opportunityId}")
    public OpportunityResponse update(
            @PathVariable UUID opportunityId,
            @Valid @RequestBody UpdateOpportunityRequest request
    ) {
        return opportunityService.updateOpportunity(opportunityId, request);
    }

    @PatchMapping("/{opportunityId}/stage")
    public OpportunityResponse changeStage(
            @PathVariable UUID opportunityId,
            @Valid @RequestBody ChangeStageRequest request
    ) {
        return opportunityService.changeStage(opportunityId, request);
    }

    @PatchMapping("/{opportunityId}/presales")
    public OpportunityResponse assignPresales(
            @PathVariable UUID opportunityId,
            @Valid @RequestBody AssignPresalesRequest request
    ) {
        return opportunityService.assignPresales(opportunityId, request);
    }
}
