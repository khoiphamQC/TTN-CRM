package com.ttncrm.outsourcing.web;

import com.ttncrm.outsourcing.application.DeliveryHandoverService;
import com.ttncrm.outsourcing.web.OutsourcingDtos.ChecklistItemResponse;
import com.ttncrm.outsourcing.web.OutsourcingDtos.CreateHandoverRequest;
import com.ttncrm.outsourcing.web.OutsourcingDtos.HandoverResponse;
import com.ttncrm.outsourcing.web.OutsourcingDtos.ToggleChecklistRequest;
import com.ttncrm.outsourcing.web.OutsourcingDtos.TransitionHandoverRequest;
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
@RequestMapping("/api/v1/handovers")
public class DeliveryHandoverController {

    private final DeliveryHandoverService handoverService;

    public DeliveryHandoverController(DeliveryHandoverService handoverService) {
        this.handoverService = handoverService;
    }

    @GetMapping
    public List<HandoverResponse> list() {
        return handoverService.listHandovers();
    }

    @GetMapping("/{handoverId}")
    public HandoverResponse get(@PathVariable UUID handoverId) {
        return handoverService.getHandover(handoverId);
    }

    @PostMapping
    public ResponseEntity<HandoverResponse> create(@Valid @RequestBody CreateHandoverRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(handoverService.createHandover(request));
    }

    @PatchMapping("/{handoverId}/status")
    public HandoverResponse transition(
            @PathVariable UUID handoverId,
            @Valid @RequestBody TransitionHandoverRequest request
    ) {
        return handoverService.transitionStatus(handoverId, request);
    }

    @PatchMapping("/{handoverId}/checklist/{itemId}")
    public ChecklistItemResponse toggleChecklist(
            @PathVariable UUID handoverId,
            @PathVariable UUID itemId,
            @RequestBody ToggleChecklistRequest request
    ) {
        return handoverService.toggleChecklistItem(handoverId, itemId, request.completed());
    }
}
