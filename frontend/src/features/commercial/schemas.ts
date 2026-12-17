import { z } from "zod";

export const estimationItemSchema = z.object({
  id: z.string().uuid(),
  roleName: z.string(),
  seniority: z.string(),
  manDays: z.number(),
  unitRate: z.number(),
  lineTotal: z.number(),
  position: z.number(),
});

export const estimationSchema = z.object({
  id: z.string().uuid(),
  opportunityId: z.string().uuid(),
  title: z.string(),
  currency: z.string(),
  totalManDays: z.number(),
  totalCost: z.number(),
  notes: z.string().nullable(),
  createdBy: z.string().uuid(),
  createdAt: z.string(),
  items: z.array(estimationItemSchema),
});
export type ResourceEstimation = z.infer<typeof estimationSchema>;

export const quotationStatusSchema = z.enum(["DRAFT", "SENT", "APPROVED", "REJECTED"]);
export type QuotationStatus = z.infer<typeof quotationStatusSchema>;

export const quotationItemSchema = z.object({
  id: z.string().uuid(),
  description: z.string(),
  quantity: z.number(),
  unitPrice: z.number(),
  lineTotal: z.number(),
  position: z.number(),
});

export const quotationSchema = z.object({
  id: z.string().uuid(),
  opportunityId: z.string().uuid(),
  estimationId: z.string().uuid().nullable(),
  versionNumber: z.number(),
  title: z.string(),
  status: quotationStatusSchema,
  currency: z.string(),
  subtotal: z.number(),
  discountPct: z.number(),
  totalAmount: z.number(),
  validUntil: z.string().nullable(),
  notes: z.string().nullable(),
  createdBy: z.string().uuid(),
  approvedBy: z.string().uuid().nullable(),
  approvedAt: z.string().nullable(),
  createdAt: z.string(),
  items: z.array(quotationItemSchema),
});
export type Quotation = z.infer<typeof quotationSchema>;

export const contractStatusSchema = z.enum(["DRAFT", "ACTIVE", "COMPLETED", "TERMINATED"]);
export type ContractStatus = z.infer<typeof contractStatusSchema>;

export const milestoneStatusSchema = z.enum(["PLANNED", "INVOICED", "PAID"]);
export type MilestoneStatus = z.infer<typeof milestoneStatusSchema>;

export const milestoneSchema = z.object({
  id: z.string().uuid(),
  title: z.string(),
  amount: z.number(),
  dueDate: z.string().nullable(),
  status: milestoneStatusSchema,
  paidAt: z.string().nullable(),
  position: z.number(),
});

export const contractSchema = z.object({
  id: z.string().uuid(),
  opportunityId: z.string().uuid(),
  opportunityTitle: z.string(),
  accountName: z.string(),
  quotationId: z.string().uuid().nullable(),
  contractNumber: z.string(),
  title: z.string(),
  status: contractStatusSchema,
  currency: z.string(),
  contractValue: z.number(),
  signedAt: z.string().nullable(),
  startDate: z.string().nullable(),
  endDate: z.string().nullable(),
  createdAt: z.string(),
  milestones: z.array(milestoneSchema),
});
export type Contract = z.infer<typeof contractSchema>;
