package com.ttncrm.sales.web;

import com.ttncrm.sales.application.OpportunityService;
import com.ttncrm.sales.web.SalesDtos.PipelineStageResponse;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/pipeline-stages")
public class PipelineController {

    private final OpportunityService opportunityService;

    public PipelineController(OpportunityService opportunityService) {
        this.opportunityService = opportunityService;
    }

    @GetMapping
    public List<PipelineStageResponse> list() {
        return opportunityService.listStages();
    }
}
