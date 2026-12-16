package com.ttncrm.crm.web;

import com.ttncrm.crm.application.LeadService;
import com.ttncrm.crm.domain.LeadStatus;
import com.ttncrm.crm.web.CrmDtos.ConvertLeadRequest;
import com.ttncrm.crm.web.CrmDtos.ConvertLeadResponse;
import com.ttncrm.crm.web.CrmDtos.CreateLeadRequest;
import com.ttncrm.crm.web.CrmDtos.LeadResponse;
import com.ttncrm.crm.web.CrmDtos.UpdateLeadRequest;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/leads")
public class LeadController {

    private final LeadService leadService;

    public LeadController(LeadService leadService) {
        this.leadService = leadService;
    }

    @GetMapping
    public ResponseEntity<List<LeadResponse>> list(
            @RequestParam(required = false) LeadStatus status,
            @RequestParam(required = false) String q
    ) {
        return ResponseEntity.ok(leadService.listLeads(status, q));
    }

    @PostMapping
    public ResponseEntity<LeadResponse> create(@Valid @RequestBody CreateLeadRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(leadService.createLead(request));
    }

    @GetMapping("/{leadId}")
    public ResponseEntity<LeadResponse> get(@PathVariable UUID leadId) {
        return ResponseEntity.ok(leadService.getLead(leadId));
    }

    @PatchMapping("/{leadId}")
    public ResponseEntity<LeadResponse> update(
            @PathVariable UUID leadId,
            @Valid @RequestBody UpdateLeadRequest request
    ) {
        return ResponseEntity.ok(leadService.updateLead(leadId, request));
    }

    @PostMapping("/{leadId}/convert")
    public ResponseEntity<ConvertLeadResponse> convert(
            @PathVariable UUID leadId,
            @Valid @RequestBody ConvertLeadRequest request
    ) {
        return ResponseEntity.ok(leadService.convertLead(leadId, request));
    }
}
