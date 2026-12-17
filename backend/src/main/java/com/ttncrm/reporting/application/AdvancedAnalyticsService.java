package com.ttncrm.reporting.application;

import com.ttncrm.commercial.application.ContractService;
import com.ttncrm.commercial.domain.ContractStatus;
import com.ttncrm.commercial.domain.MilestoneStatus;
import com.ttncrm.commercial.web.CommercialDtos.ContractResponse;
import com.ttncrm.commercial.web.CommercialDtos.MilestoneResponse;
import com.ttncrm.sales.application.OpportunityService;
import com.ttncrm.sales.web.SalesDtos.OpportunityResponse;
import com.ttncrm.sales.web.SalesDtos.PipelineStageResponse;
import com.ttncrm.shared.exception.ApiException;
import com.ttncrm.shared.tenancy.TenantContext;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Computes tenant-scoped, role-scoped Advanced Analytics:
 * weighted revenue forecasting, contract milestone cashflow,
 * pipeline stage breakdown, loss reason analysis, and sales rep leaderboard.
 */
@Service
public class AdvancedAnalyticsService {

    public record AnalyticsOverview(
            BigDecimal weightedPipelineValue,
            BigDecimal unweightedPipelineValue,
            BigDecimal unscheduledWeightedPipelineValue,
            BigDecimal avgWonDealSize,
            double avgSalesCycleDays,
            int winRatePercent,
            long openDealsCount,
            long wonDealsCount,
            long lostDealsCount,
            BigDecimal contractedValue,
            BigDecimal collectedRevenue,
            BigDecimal pendingMilestoneRevenue
    ) {}

    public record MonthlyForecastItem(
            String month,
            String label,
            BigDecimal weightedPipeline,
            BigDecimal committedMilestones,
            BigDecimal collectedMilestones,
            BigDecimal totalExpected
    ) {}

    public record StageBreakdownItem(
            UUID stageId,
            String stageName,
            int probability,
            long dealCount,
            BigDecimal totalValue,
            BigDecimal weightedValue
    ) {}

    public record LossReasonItem(
            String reason,
            long count,
            BigDecimal lostValue,
            int percent
    ) {}

    public record SalesRepPerformanceItem(
            UUID ownerId,
            String ownerName,
            long openDealsCount,
            long wonDealsCount,
            long lostDealsCount,
            BigDecimal wonValue,
            BigDecimal weightedPipelineValue,
            int winRatePercent
    ) {}

    public record AdvancedAnalyticsResponse(
            int forecastMonths,
            AnalyticsOverview overview,
            List<MonthlyForecastItem> monthlyForecast,
            List<StageBreakdownItem> stageBreakdown,
            List<LossReasonItem> lossReasons,
            List<SalesRepPerformanceItem> salesRepLeaderboard
    ) {}

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final OpportunityService opportunityService;
    private final ContractService contractService;

    public AdvancedAnalyticsService(
            OpportunityService opportunityService,
            ContractService contractService
    ) {
        this.opportunityService = opportunityService;
        this.contractService = contractService;
    }

    @Transactional(readOnly = true)
    public AdvancedAnalyticsResponse getAnalytics(int months) {
        TenantContext.get()
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentication required"));

        if (months < 3 || months > 12) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_FORECAST_MONTHS",
                    "Forecast horizon must be between 3 and 12 months"
            );
        }

        List<PipelineStageResponse> stages = opportunityService.listStages();
        Map<UUID, PipelineStageResponse> stageMap = stages.stream()
                .collect(Collectors.toMap(PipelineStageResponse::id, s -> s, (a, b) -> a));

        List<OpportunityResponse> opps = opportunityService.listOpportunities(null, null);
        List<ContractResponse> contracts = contractService.listContracts();

        YearMonth startMonth = YearMonth.now(ZoneOffset.UTC);
        YearMonth endMonth = startMonth.plusMonths(months - 1L);

        // 1. Overview & Forecasting buckets
        BigDecimal weightedPipeline = BigDecimal.ZERO;
        BigDecimal unweightedPipeline = BigDecimal.ZERO;
        BigDecimal unscheduledWeighted = BigDecimal.ZERO;

        long openCount = 0;
        long wonCount = 0;
        long lostCount = 0;
        BigDecimal wonSum = BigDecimal.ZERO;
        double cycleDaysTotal = 0.0;
        long cycleCount = 0;

        Map<YearMonth, BigDecimal> forecastWeightedByMonth = new LinkedHashMap<>();
        Map<YearMonth, BigDecimal> forecastCommittedByMonth = new LinkedHashMap<>();
        Map<YearMonth, BigDecimal> forecastCollectedByMonth = new LinkedHashMap<>();
        for (int i = 0; i < months; i++) {
            YearMonth ym = startMonth.plusMonths(i);
            forecastWeightedByMonth.put(ym, BigDecimal.ZERO);
            forecastCommittedByMonth.put(ym, BigDecimal.ZERO);
            forecastCollectedByMonth.put(ym, BigDecimal.ZERO);
        }

        for (OpportunityResponse opp : opps) {
            BigDecimal val = safeAmount(opp.estimatedValue());
            PipelineStageResponse stage = stageMap.get(opp.stageId());
            int probability = stage != null ? stage.probability() : 0;

            if (opp.closedWon()) {
                wonCount++;
                wonSum = wonSum.add(val);
                if (opp.createdAt() != null && opp.closedAt() != null && !opp.closedAt().isBefore(opp.createdAt())) {
                    double days = Duration.between(opp.createdAt(), opp.closedAt()).toHours() / 24.0;
                    cycleDaysTotal += days;
                    cycleCount++;
                }
            } else if (opp.closedLost()) {
                lostCount++;
            } else {
                openCount++;
                unweightedPipeline = unweightedPipeline.add(val);
                BigDecimal weighted = calculateWeighted(val, probability);
                weightedPipeline = weightedPipeline.add(weighted);

                if (opp.expectedCloseDate() != null) {
                    YearMonth closeYm = YearMonth.from(opp.expectedCloseDate());
                    if (!closeYm.isBefore(startMonth) && !closeYm.isAfter(endMonth)) {
                        forecastWeightedByMonth.merge(closeYm, weighted, BigDecimal::add);
                    } else {
                        unscheduledWeighted = unscheduledWeighted.add(weighted);
                    }
                } else {
                    unscheduledWeighted = unscheduledWeighted.add(weighted);
                }
            }
        }

        BigDecimal avgWonDealSize = wonCount > 0
                ? wonSum.divide(BigDecimal.valueOf(wonCount), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;
        double avgSalesCycleDays = cycleCount > 0
                ? Math.round((cycleDaysTotal / cycleCount) * 10.0) / 10.0
                : 0.0;
        long closedTotal = wonCount + lostCount;
        int winRatePercent = closedTotal > 0 ? (int) Math.round((wonCount * 100.0) / closedTotal) : 0;

        // 2. Contract & Milestone Cashflow
        BigDecimal contractedValue = BigDecimal.ZERO;
        BigDecimal collectedRevenue = BigDecimal.ZERO;
        BigDecimal pendingMilestoneRevenue = BigDecimal.ZERO;

        for (ContractResponse contract : contracts) {
            if (contract.status() == ContractStatus.TERMINATED) {
                continue;
            }
            contractedValue = contractedValue.add(safeAmount(contract.contractValue()));

            if (contract.milestones() == null) {
                continue;
            }
            for (MilestoneResponse milestone : contract.milestones()) {
                BigDecimal mAmount = safeAmount(milestone.amount());
                if (milestone.status() == MilestoneStatus.PAID) {
                    collectedRevenue = collectedRevenue.add(mAmount);
                    LocalDate paidDate = milestone.paidAt() != null
                            ? LocalDate.ofInstant(milestone.paidAt(), ZoneOffset.UTC)
                            : milestone.dueDate();
                    if (paidDate != null) {
                        YearMonth ym = YearMonth.from(paidDate);
                        if (forecastCollectedByMonth.containsKey(ym)) {
                            forecastCollectedByMonth.merge(ym, mAmount, BigDecimal::add);
                        }
                    }
                } else if (milestone.status() == MilestoneStatus.PLANNED
                        || milestone.status() == MilestoneStatus.INVOICED) {
                    pendingMilestoneRevenue = pendingMilestoneRevenue.add(mAmount);
                    if (milestone.dueDate() != null) {
                        YearMonth ym = YearMonth.from(milestone.dueDate());
                        if (forecastCommittedByMonth.containsKey(ym)) {
                            forecastCommittedByMonth.merge(ym, mAmount, BigDecimal::add);
                        }
                    }
                }
            }
        }

        List<MonthlyForecastItem> monthlyForecast = new ArrayList<>();
        for (YearMonth ym : forecastWeightedByMonth.keySet()) {
            BigDecimal w = forecastWeightedByMonth.get(ym);
            BigDecimal c = forecastCommittedByMonth.get(ym);
            BigDecimal p = forecastCollectedByMonth.get(ym);
            monthlyForecast.add(new MonthlyForecastItem(
                    ym.toString(),
                    "Th" + ym.getMonthValue() + "/" + ym.getYear(),
                    w,
                    c,
                    p,
                    w.add(c)
            ));
        }

        // 3. Stage Breakdown
        Map<UUID, List<OpportunityResponse>> oppsByStage = opps.stream()
                .collect(Collectors.groupingBy(OpportunityResponse::stageId));

        List<StageBreakdownItem> stageBreakdown = stages.stream()
                .sorted(Comparator.comparingInt(PipelineStageResponse::position))
                .map(stage -> {
                    List<OpportunityResponse> stageOpps = oppsByStage.getOrDefault(stage.id(), List.of());
                    BigDecimal totalVal = stageOpps.stream()
                            .map(o -> safeAmount(o.estimatedValue()))
                            .reduce(BigDecimal.ZERO, BigDecimal::add);
                    BigDecimal weightedVal = calculateWeighted(totalVal, stage.probability());
                    return new StageBreakdownItem(
                            stage.id(),
                            stage.name(),
                            stage.probability(),
                            stageOpps.size(),
                            totalVal,
                            weightedVal
                    );
                })
                .toList();

        // 4. Loss Reason Analysis
        List<OpportunityResponse> lostOpps = opps.stream()
                .filter(OpportunityResponse::closedLost)
                .toList();
        long totalLostCount = lostOpps.size();
        Map<String, List<OpportunityResponse>> lostByReason = lostOpps.stream()
                .collect(Collectors.groupingBy(o -> {
                    String r = o.lostReason();
                    return (r == null || r.isBlank()) ? "Chưa ghi nhận lý do" : r.trim();
                }));

        List<LossReasonItem> lossReasons = lostByReason.entrySet().stream()
                .map(entry -> {
                    long count = entry.getValue().size();
                    BigDecimal lostVal = entry.getValue().stream()
                            .map(o -> safeAmount(o.estimatedValue()))
                            .reduce(BigDecimal.ZERO, BigDecimal::add);
                    int pct = totalLostCount > 0 ? (int) Math.round((count * 100.0) / totalLostCount) : 0;
                    return new LossReasonItem(entry.getKey(), count, lostVal, pct);
                })
                .sorted(Comparator.comparingLong(LossReasonItem::count).reversed()
                        .thenComparing(LossReasonItem::lostValue, Comparator.reverseOrder()))
                .toList();

        // 5. Sales Rep Leaderboard
        Map<UUID, List<OpportunityResponse>> oppsByOwner = opps.stream()
                .filter(o -> o.ownerId() != null)
                .collect(Collectors.groupingBy(OpportunityResponse::ownerId));

        List<SalesRepPerformanceItem> leaderboard = oppsByOwner.entrySet().stream()
                .map(entry -> {
                    UUID ownerId = entry.getKey();
                    List<OpportunityResponse> repOpps = entry.getValue();
                    String ownerName = repOpps.stream()
                            .map(OpportunityResponse::ownerName)
                            .filter(n -> n != null && !n.isBlank())
                            .findFirst()
                            .orElse("Sales Rep");
                    long repOpen = repOpps.stream().filter(o -> !o.closedWon() && !o.closedLost()).count();
                    long repWon = repOpps.stream().filter(OpportunityResponse::closedWon).count();
                    long repLost = repOpps.stream().filter(OpportunityResponse::closedLost).count();
                    BigDecimal repWonVal = repOpps.stream()
                            .filter(OpportunityResponse::closedWon)
                            .map(o -> safeAmount(o.estimatedValue()))
                            .reduce(BigDecimal.ZERO, BigDecimal::add);
                    BigDecimal repWeighted = repOpps.stream()
                            .filter(o -> !o.closedWon() && !o.closedLost())
                            .map(o -> {
                                PipelineStageResponse s = stageMap.get(o.stageId());
                                int prob = s != null ? s.probability() : 0;
                                return calculateWeighted(safeAmount(o.estimatedValue()), prob);
                            })
                            .reduce(BigDecimal.ZERO, BigDecimal::add);
                    long repClosed = repWon + repLost;
                    int repWinRate = repClosed > 0 ? (int) Math.round((repWon * 100.0) / repClosed) : 0;
                    return new SalesRepPerformanceItem(
                            ownerId,
                            ownerName,
                            repOpen,
                            repWon,
                            repLost,
                            repWonVal,
                            repWeighted,
                            repWinRate
                    );
                })
                .sorted(Comparator.comparing(SalesRepPerformanceItem::wonValue, Comparator.reverseOrder())
                        .thenComparing(SalesRepPerformanceItem::weightedPipelineValue, Comparator.reverseOrder()))
                .toList();

        AnalyticsOverview overview = new AnalyticsOverview(
                weightedPipeline,
                unweightedPipeline,
                unscheduledWeighted,
                avgWonDealSize,
                avgSalesCycleDays,
                winRatePercent,
                openCount,
                wonCount,
                lostCount,
                contractedValue,
                collectedRevenue,
                pendingMilestoneRevenue
        );

        return new AdvancedAnalyticsResponse(
                months,
                overview,
                monthlyForecast,
                stageBreakdown,
                lossReasons,
                leaderboard
        );
    }

    private static BigDecimal safeAmount(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }

    private static BigDecimal calculateWeighted(BigDecimal amount, int probability) {
        return amount.multiply(BigDecimal.valueOf(probability))
                .divide(HUNDRED, 2, RoundingMode.HALF_UP);
    }
}
