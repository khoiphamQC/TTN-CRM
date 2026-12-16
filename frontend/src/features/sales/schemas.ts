import { z } from "zod";

export const pipelineStageSchema = z.object({
  id: z.string().uuid(),
  name: z.string(),
  code: z.string(),
  position: z.number(),
  probability: z.number(),
  closedWon: z.boolean(),
  closedLost: z.boolean(),
});

export type PipelineStage = z.infer<typeof pipelineStageSchema>;

export const opportunitySchema = z.object({
  id: z.string().uuid(),
  accountId: z.string().uuid(),
  accountName: z.string(),
  primaryContactId: z.string().uuid().nullable(),
  stageId: z.string().uuid(),
  stageCode: z.string(),
  stageName: z.string(),
  closedWon: z.boolean(),
  closedLost: z.boolean(),
  title: z.string(),
  estimatedValue: z.number().nullable(),
  currency: z.string(),
  expectedCloseDate: z.string().nullable(),
  ownerId: z.string().uuid(),
  ownerName: z.string(),
  presalesId: z.string().uuid().nullable(),
  presalesName: z.string().nullable(),
  lostReason: z.string().nullable(),
  closedAt: z.string().nullable(),
  createdAt: z.string(),
  updatedAt: z.string(),
});

export type Opportunity = z.infer<typeof opportunitySchema>;

export const activityTypeSchema = z.enum(["CALL", "MEETING", "NOTE", "EMAIL"]);
export type ActivityType = z.infer<typeof activityTypeSchema>;

export const activitySchema = z.object({
  id: z.string().uuid(),
  entityType: z.string(),
  entityId: z.string().uuid(),
  activityType: activityTypeSchema,
  subject: z.string(),
  description: z.string().nullable(),
  occurredAt: z.string(),
  createdBy: z.string().uuid(),
  createdByName: z.string(),
  createdAt: z.string(),
});

export type Activity = z.infer<typeof activitySchema>;

export const taskPrioritySchema = z.enum(["LOW", "MEDIUM", "HIGH"]);
export const taskStatusSchema = z.enum(["TODO", "IN_PROGRESS", "DONE"]);
export type TaskStatus = z.infer<typeof taskStatusSchema>;

export const taskSchema = z.object({
  id: z.string().uuid(),
  entityType: z.string().nullable(),
  entityId: z.string().uuid().nullable(),
  title: z.string(),
  description: z.string().nullable(),
  dueAt: z.string().nullable(),
  priority: taskPrioritySchema,
  status: taskStatusSchema,
  assigneeId: z.string().uuid(),
  assigneeName: z.string(),
  createdBy: z.string().uuid(),
  completedAt: z.string().nullable(),
  createdAt: z.string(),
});

export type TaskItem = z.infer<typeof taskSchema>;

export const createOpportunitySchema = z.object({
  accountId: z.string().uuid("Vui lòng chọn Account"),
  title: z.string().trim().min(1, "Vui lòng nhập tên Opportunity").max(255),
  estimatedValue: z.string().optional(),
  currency: z
    .string()
    .trim()
    .regex(/^[A-Za-z]{3}$/, "Mã tiền tệ phải gồm 3 chữ cái (VD: USD, VND)"),
  expectedCloseDate: z.string().optional(),
});

export type CreateOpportunityFormValues = z.infer<typeof createOpportunitySchema>;

export const createActivitySchema = z.object({
  activityType: activityTypeSchema,
  subject: z.string().trim().min(1, "Vui lòng nhập tiêu đề").max(255),
  description: z.string().max(4000).optional(),
});

export type CreateActivityFormValues = z.infer<typeof createActivitySchema>;

export const createTaskSchema = z.object({
  title: z.string().trim().min(1, "Vui lòng nhập tên Task").max(255),
  priority: taskPrioritySchema,
  dueDate: z.string().optional(),
  assigneeId: z.string().optional(),
});

export type CreateTaskFormValues = z.infer<typeof createTaskSchema>;
