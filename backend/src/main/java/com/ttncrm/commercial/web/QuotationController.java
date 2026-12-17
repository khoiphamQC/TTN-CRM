package com.ttncrm.commercial.web;

import com.ttncrm.commercial.application.QuotationService;
import com.ttncrm.commercial.web.CommercialDtos.CreateQuotationRequest;
import com.ttncrm.commercial.web.CommercialDtos.QuotationResponse;
import com.ttncrm.commercial.web.CommercialDtos.TransitionQuotationRequest;
import com.ttncrm.commercial.web.CommercialDtos.UpdateQuotationRequest;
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
import org.springframework.web.bind.annotation.RestController;

@RestController
public class QuotationController {

    private final QuotationService quotationService;

    public QuotationController(QuotationService quotationService) {
        this.quotationService = quotationService;
    }

    @GetMapping("/api/v1/opportunities/{opportunityId}/quotations")
    public List<QuotationResponse> listByOpportunity(@PathVariable UUID opportunityId) {
        return quotationService.listByOpportunity(opportunityId);
    }

    @PostMapping("/api/v1/opportunities/{opportunityId}/quotations")
    public ResponseEntity<QuotationResponse> create(
            @PathVariable UUID opportunityId,
            @Valid @RequestBody CreateQuotationRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(quotationService.create(opportunityId, request));
    }

    @PutMapping("/api/v1/quotations/{quotationId}")
    public QuotationResponse updateDraft(
            @PathVariable UUID quotationId,
            @Valid @RequestBody UpdateQuotationRequest request
    ) {
        return quotationService.updateDraft(quotationId, request);
    }

    @PatchMapping("/api/v1/quotations/{quotationId}/status")
    public QuotationResponse transitionStatus(
            @PathVariable UUID quotationId,
            @Valid @RequestBody TransitionQuotationRequest request
    ) {
        return quotationService.transitionStatus(quotationId, request);
    }
}
