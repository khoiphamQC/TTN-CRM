package com.ttncrm.reporting.application;

import com.ttncrm.crm.application.LeadService;
import com.ttncrm.crm.domain.LeadStatus;
import com.ttncrm.outsourcing.application.DeliveryHandoverService;
import com.ttncrm.outsourcing.domain.HandoverStatus;
import com.ttncrm.sales.application.OpportunityService;
import com.ttncrm.sales.web.SalesDtos.OpportunityResponse;
import com.ttncrm.shared.exception.ApiException;
import com.ttncrm.shared.tenancy.TenantContext;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DashboardService {

    public record DashboardSummaryResponse(
            long openLeadsCount,
            BigDecimal openPipelineValue,
            long openDealsCount,
            long wonDealsCount,
            BigDecimal wonDealsValue,
            long lostDealsCount,
            int winRatePercent,
            int pipelineStagesCount,
            long activeHandoversCount,
            long acceptedHandoversCount
    ) {}

    private final LeadService leadService;
    private final OpportunityService opportunityService;
    private final DeliveryHandoverService handoverService;

    public DashboardService(
            LeadService leadService,
            OpportunityService opportunityService,
            DeliveryHandoverService handoverService
    ) {
        this.leadService = leadService;
        this.opportunityService = opportunityService;
        this.handoverService = handoverService;
    }

    @Transactional(readOnly = true)
    public DashboardSummaryResponse getSummary() {
        var principal = TenantContext.get()
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentication required"));

        String role = principal.role();
        long openLeadsCount = 0;
        if ("ORG_ADMIN".equals(role) || "SALES_MANAGER".equals(role) || "SALES_REP".equals(role)) {
            openLeadsCount = leadService.listLeads(null, null).stream()
                    .filter(l -> l.status() != LeadStatus.CONVERTED && l.status() != LeadStatus.DISQUALIFIED)
                    .count();
        }

        List<OpportunityResponse> opps = opportunityService.listOpportunities(null, null);
        BigDecimal openPipelineValue = opps.stream()
                .filter(o -> !o.closedWon() && !o.closedLost() && o.estimatedValue() != null)
                .map(OpportunityResponse::estimatedValue)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        long openDealsCount = opps.stream().filter(o -> !o.closedWon() && !o.closedLost()).count();
        long wonDealsCount = opps.stream().filter(OpportunityResponse::closedWon).count();
        BigDecimal wonDealsValue = opps.stream()
                .filter(o -> o.closedWon() && o.estimatedValue() != null)
                .map(OpportunityResponse::estimatedValue)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        long lostDealsCount = opps.stream().filter(OpportunityResponse::closedLost).count();

        long closedTotal = wonDealsCount + lostDealsCount;
        int winRatePercent = closedTotal > 0 ? (int) Math.round((wonDealsCount * 100.0) / closedTotal) : 0;

        int stagesCount = opportunityService.listStages().size();
        var handovers = handoverService.listHandovers();
        long activeHandoversCount = handovers.stream()
                .filter(h -> h.status() == HandoverStatus.PENDING || h.status() == HandoverStatus.IN_REVIEW)
                .count();
        long acceptedHandoversCount = handovers.stream()
                .filter(h -> h.status() == HandoverStatus.ACCEPTED)
                .count();

        return new DashboardSummaryResponse(
                openLeadsCount,
                openPipelineValue,
                openDealsCount,
                wonDealsCount,
                wonDealsValue,
                lostDealsCount,
                winRatePercent,
                stagesCount,
                activeHandoversCount,
                acceptedHandoversCount
        );
    }
}
