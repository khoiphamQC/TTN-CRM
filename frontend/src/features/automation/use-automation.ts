"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { z } from "zod";
import { apiFetch } from "@/lib/api-client";
import {
  createdWebhookEndpointSchema,
  customFieldDefinitionSchema,
  customFieldValuesSchema,
  webhookDeliverySchema,
  webhookEndpointSchema,
  workflowExecutionSchema,
  workflowRuleSchema,
  type CustomFieldEntityType,
  type CustomFieldType,
  type WorkflowActionType,
  type WorkflowTriggerEvent,
} from "./schemas";

export function useCustomFieldDefinitions(entityType?: CustomFieldEntityType, enabled = true) {
  return useQuery({
    queryKey: ["custom-fields", entityType ?? "ALL"],
    enabled,
    queryFn: async () => {
      const qs = entityType ? `?entityType=${entityType}` : "";
      const data = await apiFetch<unknown>(`/api/v1/custom-fields${qs}`);
      return z.array(customFieldDefinitionSchema).parse(data);
    },
  });
}

export function useCreateCustomField() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (payload: {
      entityType: CustomFieldEntityType;
      fieldKey: string;
      label: string;
      fieldType: CustomFieldType;
      options: string[];
      required: boolean;
      displayOrder: number;
    }) => {
      const data = await apiFetch<unknown>("/api/v1/custom-fields", {
        method: "POST",
        body: JSON.stringify(payload),
      });
      return customFieldDefinitionSchema.parse(data);
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["custom-fields"] });
    },
  });
}

export function useDeleteCustomField() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (definitionId: string) => {
      await apiFetch<void>(`/api/v1/custom-fields/${definitionId}`, {
        method: "DELETE",
      });
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["custom-fields"] });
    },
  });
}

export function useCustomFieldValues(
  entityType: CustomFieldEntityType,
  entityId: string | null,
  enabled = true
) {
  return useQuery({
    queryKey: ["custom-field-values", entityType, entityId],
    enabled: Boolean(entityId) && enabled,
    queryFn: async () => {
      const data = await apiFetch<unknown>(
        `/api/v1/custom-fields/values/${entityType}/${entityId}`
      );
      return customFieldValuesSchema.parse(data);
    },
  });
}

export function useUpsertCustomFieldValues() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async ({
      entityType,
      entityId,
      values,
    }: {
      entityType: CustomFieldEntityType;
      entityId: string;
      values: Record<string, unknown>;
    }) => {
      const data = await apiFetch<unknown>(
        `/api/v1/custom-fields/values/${entityType}/${entityId}`,
        {
          method: "PUT",
          body: JSON.stringify({ values }),
        }
      );
      return customFieldValuesSchema.parse(data);
    },
    onSuccess: (_, vars) => {
      queryClient.invalidateQueries({
        queryKey: ["custom-field-values", vars.entityType, vars.entityId],
      });
    },
  });
}

export function useWorkflowRules(enabled = true) {
  return useQuery({
    queryKey: ["workflow-rules"],
    enabled,
    queryFn: async () => {
      const data = await apiFetch<unknown>("/api/v1/workflows/rules");
      return z.array(workflowRuleSchema).parse(data);
    },
  });
}

export function useWorkflowExecutions(enabled = true) {
  return useQuery({
    queryKey: ["workflow-executions"],
    enabled,
    queryFn: async () => {
      const data = await apiFetch<unknown>("/api/v1/workflows/executions");
      return z.array(workflowExecutionSchema).parse(data);
    },
  });
}

export function useCreateWorkflowRule() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (payload: {
      name: string;
      triggerEvent: WorkflowTriggerEvent;
      actionType: WorkflowActionType;
      actionConfig: Record<string, unknown>;
    }) => {
      const data = await apiFetch<unknown>("/api/v1/workflows/rules", {
        method: "POST",
        body: JSON.stringify(payload),
      });
      return workflowRuleSchema.parse(data);
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["workflow-rules"] });
    },
  });
}

export function useToggleWorkflowRule() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async ({ ruleId, active }: { ruleId: string; active: boolean }) => {
      const data = await apiFetch<unknown>(`/api/v1/workflows/rules/${ruleId}`, {
        method: "PATCH",
        body: JSON.stringify({ active }),
      });
      return workflowRuleSchema.parse(data);
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["workflow-rules"] });
    },
  });
}

export function useDeleteWorkflowRule() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (ruleId: string) => {
      await apiFetch<void>(`/api/v1/workflows/rules/${ruleId}`, {
        method: "DELETE",
      });
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["workflow-rules"] });
    },
  });
}

export function useWebhookEndpoints(enabled = true) {
  return useQuery({
    queryKey: ["webhook-endpoints"],
    enabled,
    queryFn: async () => {
      const data = await apiFetch<unknown>("/api/v1/webhooks/endpoints");
      return z.array(webhookEndpointSchema).parse(data);
    },
  });
}

export function useWebhookDeliveries(enabled = true) {
  return useQuery({
    queryKey: ["webhook-deliveries"],
    enabled,
    queryFn: async () => {
      const data = await apiFetch<unknown>("/api/v1/webhooks/deliveries");
      return z.array(webhookDeliverySchema).parse(data);
    },
  });
}

export function useCreateWebhookEndpoint() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (payload: {
      name: string;
      targetUrl: string;
      subscribedEvents: string[];
    }) => {
      const data = await apiFetch<unknown>("/api/v1/webhooks/endpoints", {
        method: "POST",
        body: JSON.stringify(payload),
      });
      return createdWebhookEndpointSchema.parse(data);
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["webhook-endpoints"] });
    },
  });
}

export function useToggleWebhookEndpoint() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async ({ endpointId, active }: { endpointId: string; active: boolean }) => {
      const data = await apiFetch<unknown>(`/api/v1/webhooks/endpoints/${endpointId}`, {
        method: "PATCH",
        body: JSON.stringify({ active }),
      });
      return webhookEndpointSchema.parse(data);
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["webhook-endpoints"] });
    },
  });
}

export function useDeleteWebhookEndpoint() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (endpointId: string) => {
      await apiFetch<void>(`/api/v1/webhooks/endpoints/${endpointId}`, {
        method: "DELETE",
      });
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["webhook-endpoints"] });
    },
  });
}

export function useTestWebhookEndpoint() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (endpointId: string) => {
      const data = await apiFetch<unknown>(`/api/v1/webhooks/endpoints/${endpointId}/test`, {
        method: "POST",
      });
      return webhookDeliverySchema.parse(data);
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["webhook-deliveries"] });
    },
  });
}
