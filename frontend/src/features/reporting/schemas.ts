import { z } from "zod";

export const analyticsOverviewSchema = z.object({
  weightedPipelineValue: z.number(),
  unweightedPipelineValue: z.number(),
  unscheduledWeightedPipelineValue: z.number(),
  avgWonDealSize: z.number(),
  avgSalesCycleDays: z.number(),
  winRatePercent: z.number(),
  openDealsCount: z.number(),
  wonDealsCount: z.number(),
  lostDealsCount: z.number(),
  contractedValue: z.number(),
  collectedRevenue: z.number(),
  pendingMilestoneRevenue: z.number(),
});

export const monthlyForecastItemSchema = z.object({
  month: z.string(),
  label: z.string(),
  weightedPipeline: z.number(),
  committedMilestones: z.number(),
  collectedMilestones: z.number(),
  totalExpected: z.number(),
});

export const stageBreakdownItemSchema = z.object({
  stageId: z.string(),
  stageName: z.string(),
  probability: z.number(),
  dealCount: z.number(),
  totalValue: z.number(),
  weightedValue: z.number(),
});

export const lossReasonItemSchema = z.object({
  reason: z.string(),
  count: z.number(),
  lostValue: z.number(),
  percent: z.number(),
});

export const salesRepPerformanceItemSchema = z.object({
  ownerId: z.string(),
  ownerName: z.string(),
  openDealsCount: z.number(),
  wonDealsCount: z.number(),
  lostDealsCount: z.number(),
  wonValue: z.number(),
  weightedPipelineValue: z.number(),
  winRatePercent: z.number(),
});

export const advancedAnalyticsSchema = z.object({
  forecastMonths: z.number(),
  overview: analyticsOverviewSchema,
  monthlyForecast: z.array(monthlyForecastItemSchema),
  stageBreakdown: z.array(stageBreakdownItemSchema),
  lossReasons: z.array(lossReasonItemSchema),
  salesRepLeaderboard: z.array(salesRepPerformanceItemSchema),
});

export type AdvancedAnalyticsResponse = z.infer<typeof advancedAnalyticsSchema>;
