package com.ttncrm.outsourcing.web;

import com.ttncrm.outsourcing.application.RequirementBriefService;
import com.ttncrm.outsourcing.web.OutsourcingDtos.RequirementBriefResponse;
import com.ttncrm.outsourcing.web.OutsourcingDtos.UpsertRequirementBriefRequest;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/opportunities/{opportunityId}/brief")
public class RequirementBriefController {

    private final RequirementBriefService briefService;

    public RequirementBriefController(RequirementBriefService briefService) {
        this.briefService = briefService;
    }

    @GetMapping
    public ResponseEntity<RequirementBriefResponse> get(@PathVariable UUID opportunityId) {
        return briefService.getByOpportunity(opportunityId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PutMapping
    public RequirementBriefResponse upsert(
            @PathVariable UUID opportunityId,
            @Valid @RequestBody UpsertRequirementBriefRequest request
    ) {
        return briefService.upsert(opportunityId, request);
    }
}
