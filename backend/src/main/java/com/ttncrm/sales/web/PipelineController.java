package com.ttncrm.sales.web;

import com.ttncrm.sales.application.OpportunityService;
import com.ttncrm.sales.application.PipelineStageManagementService;
import com.ttncrm.sales.web.SalesDtos.CreatePipelineStageRequest;
import com.ttncrm.sales.web.SalesDtos.PipelineStageResponse;
import com.ttncrm.sales.web.SalesDtos.ReorderPipelineStagesRequest;
import com.ttncrm.sales.web.SalesDtos.UpdatePipelineStageRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/pipeline-stages")
public class PipelineController {

    private final OpportunityService opportunityService;
    private final PipelineStageManagementService stageManagementService;

    public PipelineController(
            OpportunityService opportunityService,
            PipelineStageManagementService stageManagementService
    ) {
        this.opportunityService = opportunityService;
        this.stageManagementService = stageManagementService;
    }

    @GetMapping
    public List<PipelineStageResponse> list() {
        return opportunityService.listStages();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PipelineStageResponse create(@Valid @RequestBody CreatePipelineStageRequest request) {
        return stageManagementService.createStage(request);
    }

    @PatchMapping("/{stageId}")
    public PipelineStageResponse update(
            @PathVariable UUID stageId,
            @Valid @RequestBody UpdatePipelineStageRequest request
    ) {
        return stageManagementService.updateStage(stageId, request);
    }

    @PutMapping("/reorder")
    public List<PipelineStageResponse> reorder(@Valid @RequestBody ReorderPipelineStagesRequest request) {
        return stageManagementService.reorderStages(request);
    }

    @DeleteMapping("/{stageId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID stageId) {
        stageManagementService.deleteStage(stageId);
    }
}
