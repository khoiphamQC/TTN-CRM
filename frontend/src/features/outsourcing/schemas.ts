import { z } from "zod";

export const projectTypeSchema = z.enum([
  "WEB",
  "MOBILE",
  "CLOUD",
  "DATA",
  "AI",
  "DEDICATED_TEAM",
  "OTHER",
]);
export type ProjectType = z.infer<typeof projectTypeSchema>;

export const requirementBriefSchema = z.object({
  id: z.string().uuid(),
  opportunityId: z.string().uuid(),
  projectType: projectTypeSchema,
  summary: z.string().nullable(),
  scopeDescription: z.string().nullable(),
  proposedTechStack: z.string().nullable(),
  targetTimeline: z.string().nullable(),
  budgetMin: z.number().nullable(),
  budgetMax: z.number().nullable(),
  currency: z.string(),
  presalesNotes: z.string().nullable(),
  updatedBy: z.string().uuid().nullable(),
  updatedAt: z.string(),
});
export type RequirementBrief = z.infer<typeof requirementBriefSchema>;

export const upsertBriefFormSchema = z.object({
  projectType: projectTypeSchema,
  summary: z.string().trim().min(1, "Vui lòng nhập tóm tắt yêu cầu").max(5000),
  scopeDescription: z.string().max(10000).optional(),
  proposedTechStack: z.string().max(2000).optional(),
  targetTimeline: z.string().max(255).optional(),
  budgetMin: z.string().optional(),
  budgetMax: z.string().optional(),
  currency: z
    .string()
    .trim()
    .regex(/^[A-Za-z]{3}$/, "Mã tiền tệ phải gồm 3 chữ cái"),
  presalesNotes: z.string().max(5000).optional(),
});
export type UpsertBriefFormValues = z.infer<typeof upsertBriefFormSchema>;

export const handoverStatusSchema = z.enum(["PENDING", "IN_REVIEW", "ACCEPTED", "REJECTED"]);
export type HandoverStatus = z.infer<typeof handoverStatusSchema>;

export const checklistItemSchema = z.object({
  id: z.string().uuid(),
  title: z.string(),
  completed: z.boolean(),
  completedBy: z.string().uuid().nullable(),
  completedAt: z.string().nullable(),
  position: z.number(),
});

export const handoverSchema = z.object({
  id: z.string().uuid(),
  opportunityId: z.string().uuid(),
  opportunityTitle: z.string(),
  accountName: z.string(),
  requirementBriefId: z.string().uuid().nullable(),
  deliveryManagerId: z.string().uuid().nullable(),
  deliveryManagerName: z.string().nullable(),
  handedOverBy: z.string().uuid(),
  handedOverByName: z.string(),
  status: handoverStatusSchema,
  projectSummary: z.string().nullable(),
  keyCommitments: z.string().nullable(),
  risksAndNotes: z.string().nullable(),
  acceptedAt: z.string().nullable(),
  createdAt: z.string(),
  checklist: z.array(checklistItemSchema),
});
export type Handover = z.infer<typeof handoverSchema>;

export const createHandoverFormSchema = z.object({
  opportunityId: z.string().uuid("Vui lòng chọn Opportunity CLOSED_WON"),
  deliveryManagerId: z.string().optional(),
  projectSummary: z.string().max(5000).optional(),
  keyCommitments: z.string().max(5000).optional(),
  risksAndNotes: z.string().max(5000).optional(),
});
export type CreateHandoverFormValues = z.infer<typeof createHandoverFormSchema>;

export const dashboardSummarySchema = z.object({
  openLeadsCount: z.number(),
  openPipelineValue: z.number(),
  openDealsCount: z.number(),
  wonDealsCount: z.number(),
  wonDealsValue: z.number(),
  lostDealsCount: z.number(),
  winRatePercent: z.number(),
  pipelineStagesCount: z.number(),
  activeHandoversCount: z.number(),
  acceptedHandoversCount: z.number(),
});
export type DashboardSummary = z.infer<typeof dashboardSummarySchema>;
