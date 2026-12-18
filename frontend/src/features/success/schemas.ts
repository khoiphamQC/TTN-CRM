import { z } from "zod";

export const healthStatusSchema = z.enum(["HEALTHY", "AT_RISK", "CRITICAL"]);
export const renewalStatusSchema = z.enum([
  "MONITORING",
  "RENEWAL_PROPOSED",
  "RENEWED",
  "CHURNED",
]);

export const customerSuccessSummarySchema = z.object({
  totalTracked: z.number(),
  healthyCount: z.number(),
  atRiskCount: z.number(),
  criticalCount: z.number(),
  expiringSoonCount: z.number(),
  renewedCount: z.number(),
});

export const customerSuccessItemSchema = z.object({
  contractId: z.string(),
  contractNumber: z.string(),
  contractTitle: z.string(),
  contractStatus: z.string(),
  accountName: z.string(),
  opportunityId: z.string(),
  currency: z.string(),
  contractValue: z.number(),
  endDate: z.string().nullable(),
  healthScore: z.number(),
  healthStatus: healthStatusSchema,
  renewalStatus: renewalStatusSchema,
  renewalTargetDate: z.string().nullable(),
  daysUntilRenewal: z.number().nullable(),
  renewalAlert: z.boolean(),
  lastCheckinAt: z.string().nullable(),
  upsellOpportunityId: z.string().nullable(),
  notes: z.string().nullable(),
});

export const customerSuccessOverviewSchema = z.object({
  summary: customerSuccessSummarySchema,
  items: z.array(customerSuccessItemSchema),
});

export const updateHealthSchema = z.object({
  healthScore: z.number().int().min(0).max(100),
  renewalStatus: renewalStatusSchema,
  renewalTargetDate: z.string().optional(),
  notes: z.string().max(4000).optional(),
});

export const createUpsellSchema = z.object({
  title: z.string().trim().min(1, "Vui lòng nhập tên cơ hội Upsell").max(255),
  estimatedValue: z.number().min(0, "Giá trị không âm"),
  expectedCloseDate: z.string().optional(),
});

export type CustomerSuccessItem = z.infer<typeof customerSuccessItemSchema>;
export type CustomerSuccessOverview = z.infer<typeof customerSuccessOverviewSchema>;
export type UpdateHealthFormValues = z.infer<typeof updateHealthSchema>;
export type CreateUpsellFormValues = z.infer<typeof createUpsellSchema>;
