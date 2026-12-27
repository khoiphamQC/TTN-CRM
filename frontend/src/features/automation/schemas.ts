import { z } from "zod";

export const customFieldEntityTypeSchema = z.enum(["LEAD", "OPPORTUNITY"]);
export const customFieldTypeSchema = z.enum(["TEXT", "NUMBER", "DATE", "SELECT"]);

export const customFieldDefinitionSchema = z.object({
  id: z.string(),
  entityType: customFieldEntityTypeSchema,
  fieldKey: z.string(),
  label: z.string(),
  fieldType: customFieldTypeSchema,
  options: z.array(z.string()),
  required: z.boolean(),
  displayOrder: z.number(),
  createdAt: z.string(),
});

export const customFieldValuesSchema = z.object({
  entityType: customFieldEntityTypeSchema,
  entityId: z.string(),
  values: z.record(z.string(), z.unknown()),
});

export const workflowTriggerEventSchema = z.enum([
  "LEAD_CREATED",
  "OPPORTUNITY_WON",
  "OPPORTUNITY_LOST",
]);

export const workflowActionTypeSchema = z.enum([
  "CREATE_TASK",
  "SEND_NOTIFICATION",
  "DISPATCH_WEBHOOK",
]);

export const workflowRuleSchema = z.object({
  id: z.string(),
  name: z.string(),
  triggerEvent: workflowTriggerEventSchema,
  actionType: workflowActionTypeSchema,
  actionConfig: z.record(z.string(), z.unknown()),
  active: z.boolean(),
  createdAt: z.string(),
});

export const workflowExecutionSchema = z.object({
  id: z.string(),
  ruleId: z.string(),
  triggerEvent: z.string(),
  entityType: z.string(),
  entityId: z.string(),
  status: z.string(),
  detail: z.string().nullable(),
  executedAt: z.string(),
});

export const webhookEndpointSchema = z.object({
  id: z.string(),
  name: z.string(),
  targetUrl: z.string(),
  secretPreview: z.string(),
  subscribedEvents: z.array(z.string()),
  active: z.boolean(),
  createdAt: z.string(),
});

export const createdWebhookEndpointSchema = z.object({
  endpoint: webhookEndpointSchema,
  signingSecret: z.string(),
});

export const webhookDeliverySchema = z.object({
  id: z.string(),
  endpointId: z.string(),
  eventType: z.string(),
  signature: z.string(),
  httpStatus: z.number().nullable(),
  status: z.string(),
  responseExcerpt: z.string().nullable(),
  deliveredAt: z.string(),
});

export type CustomFieldEntityType = z.infer<typeof customFieldEntityTypeSchema>;
export type CustomFieldType = z.infer<typeof customFieldTypeSchema>;
export type CustomFieldDefinition = z.infer<typeof customFieldDefinitionSchema>;
export type WorkflowTriggerEvent = z.infer<typeof workflowTriggerEventSchema>;
export type WorkflowActionType = z.infer<typeof workflowActionTypeSchema>;
export type WorkflowRule = z.infer<typeof workflowRuleSchema>;
export type WorkflowExecution = z.infer<typeof workflowExecutionSchema>;
export type WebhookEndpoint = z.infer<typeof webhookEndpointSchema>;
export type CreatedWebhookEndpoint = z.infer<typeof createdWebhookEndpointSchema>;
export type WebhookDelivery = z.infer<typeof webhookDeliverySchema>;
