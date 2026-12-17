package com.ttncrm.commercial.web;

import com.ttncrm.commercial.application.EstimationService;
import com.ttncrm.commercial.web.CommercialDtos.CreateEstimationRequest;
import com.ttncrm.commercial.web.CommercialDtos.EstimationResponse;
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
@RequestMapping("/api/v1/opportunities/{opportunityId}/estimations")
public class EstimationController {

    private final EstimationService estimationService;

    public EstimationController(EstimationService estimationService) {
        this.estimationService = estimationService;
    }

    @GetMapping
    public List<EstimationResponse> list(@PathVariable UUID opportunityId) {
        return estimationService.listByOpportunity(opportunityId);
    }

    @PostMapping
    public ResponseEntity<EstimationResponse> create(
            @PathVariable UUID opportunityId,
            @Valid @RequestBody CreateEstimationRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(estimationService.create(opportunityId, request));
    }
}
