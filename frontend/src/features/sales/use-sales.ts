"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { z } from "zod";
import { apiFetch } from "@/lib/api-client";
import {
  activitySchema,
  opportunitySchema,
  pipelineStageSchema,
  taskSchema,
  type ActivityType,
  type CreateOpportunityFormValues,
  type TaskStatus,
} from "./schemas";

const STAGES_KEY = ["pipeline-stages"] as const;
const OPPS_KEY = ["opportunities"] as const;

export function usePipelineStages(enabled = true) {
  return useQuery({
    queryKey: STAGES_KEY,
    enabled,
    queryFn: async () => {
      const data = await apiFetch<unknown>("/api/v1/pipeline-stages");
      return z.array(pipelineStageSchema).parse(data);
    },
  });
}

export function useCreatePipelineStage() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (input: { name: string; probability: number }) => {
      const data = await apiFetch<unknown>("/api/v1/pipeline-stages", {
        method: "POST",
        body: JSON.stringify(input),
      });
      return pipelineStageSchema.parse(data);
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: STAGES_KEY });
      queryClient.invalidateQueries({ queryKey: OPPS_KEY });
    },
  });
}

export function useUpdatePipelineStage() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (input: { stageId: string; name: string; probability: number }) => {
      const data = await apiFetch<unknown>(`/api/v1/pipeline-stages/${input.stageId}`, {
        method: "PATCH",
        body: JSON.stringify({ name: input.name, probability: input.probability }),
      });
      return pipelineStageSchema.parse(data);
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: STAGES_KEY });
      queryClient.invalidateQueries({ queryKey: OPPS_KEY });
    },
  });
}

export function useReorderPipelineStages() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (stageIds: string[]) => {
      const data = await apiFetch<unknown>("/api/v1/pipeline-stages/reorder", {
        method: "PUT",
        body: JSON.stringify({ stageIds }),
      });
      return z.array(pipelineStageSchema).parse(data);
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: STAGES_KEY });
      queryClient.invalidateQueries({ queryKey: OPPS_KEY });
    },
  });
}

export function useDeletePipelineStage() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (stageId: string) => {
      await apiFetch<void>(`/api/v1/pipeline-stages/${stageId}`, {
        method: "DELETE",
      });
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: STAGES_KEY });
      queryClient.invalidateQueries({ queryKey: OPPS_KEY });
    },
  });
}

export function useOpportunities(q?: string, enabled = true) {
  return useQuery({
    queryKey: [...OPPS_KEY, q ?? ""],
    enabled,
    queryFn: async () => {
      const params = new URLSearchParams();
      if (q && q.trim()) params.set("q", q.trim());
      const qs = params.toString();
      const data = await apiFetch<unknown>(`/api/v1/opportunities${qs ? `?${qs}` : ""}`);
      return z.array(opportunitySchema).parse(data);
    },
  });
}

export function useCreateOpportunity() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (values: CreateOpportunityFormValues) => {
      const parsedValue =
        values.estimatedValue && values.estimatedValue.trim() !== ""
          ? Number(values.estimatedValue)
          : null;
      const data = await apiFetch<unknown>("/api/v1/opportunities", {
        method: "POST",
        body: JSON.stringify({
          accountId: values.accountId,
          title: values.title,
          estimatedValue: parsedValue,
          currency: values.currency || "USD",
          expectedCloseDate: values.expectedCloseDate || null,
        }),
      });
      return opportunitySchema.parse(data);
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: OPPS_KEY });
    },
  });
}

export function useChangeOpportunityStage() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (input: { opportunityId: string; stageId: string; lostReason?: string }) => {
      const data = await apiFetch<unknown>(`/api/v1/opportunities/${input.opportunityId}/stage`, {
        method: "PATCH",
        body: JSON.stringify({
          stageId: input.stageId,
          lostReason: input.lostReason ?? null,
        }),
      });
      return opportunitySchema.parse(data);
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: OPPS_KEY });
    },
  });
}

export function useAssignPresales() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (input: { opportunityId: string; presalesId: string | null }) => {
      const data = await apiFetch<unknown>(`/api/v1/opportunities/${input.opportunityId}/presales`, {
        method: "PATCH",
        body: JSON.stringify({ presalesId: input.presalesId }),
      });
      return opportunitySchema.parse(data);
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: OPPS_KEY });
    },
  });
}

export function useActivities(entityType: string, entityId: string | null) {
  return useQuery({
    queryKey: ["activities", entityType, entityId],
    enabled: Boolean(entityId),
    queryFn: async () => {
      const data = await apiFetch<unknown>(
        `/api/v1/activities?entityType=${encodeURIComponent(entityType)}&entityId=${encodeURIComponent(entityId ?? "")}`
      );
      return z.array(activitySchema).parse(data);
    },
  });
}

export function useCreateActivity() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (input: {
      entityType: string;
      entityId: string;
      activityType: ActivityType;
      subject: string;
      description?: string;
    }) => {
      const data = await apiFetch<unknown>("/api/v1/activities", {
        method: "POST",
        body: JSON.stringify(input),
      });
      return activitySchema.parse(data);
    },
    onSuccess: (_, variables) => {
      queryClient.invalidateQueries({ queryKey: ["activities", variables.entityType, variables.entityId] });
    },
  });
}

export function useTasks(entityType: string, entityId: string | null) {
  return useQuery({
    queryKey: ["tasks", entityType, entityId],
    enabled: Boolean(entityId),
    queryFn: async () => {
      const data = await apiFetch<unknown>(
        `/api/v1/tasks?entityType=${encodeURIComponent(entityType)}&entityId=${encodeURIComponent(entityId ?? "")}`
      );
      return z.array(taskSchema).parse(data);
    },
  });
}

export function useCreateTask() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (input: {
      entityType: string;
      entityId: string;
      title: string;
      priority: "LOW" | "MEDIUM" | "HIGH";
      dueAt?: string | null;
      assigneeId?: string | null;
    }) => {
      const data = await apiFetch<unknown>("/api/v1/tasks", {
        method: "POST",
        body: JSON.stringify(input),
      });
      return taskSchema.parse(data);
    },
    onSuccess: (_, variables) => {
      queryClient.invalidateQueries({ queryKey: ["tasks", variables.entityType, variables.entityId] });
    },
  });
}

export function useUpdateTaskStatus() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (input: { taskId: string; status: TaskStatus; entityType: string; entityId: string }) => {
      const data = await apiFetch<unknown>(`/api/v1/tasks/${input.taskId}/status`, {
        method: "PATCH",
        body: JSON.stringify({ status: input.status }),
      });
      return taskSchema.parse(data);
    },
    onSuccess: (_, variables) => {
      queryClient.invalidateQueries({ queryKey: ["tasks", variables.entityType, variables.entityId] });
    },
  });
}

export function useSendCrmEmail() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (input: {
      entityType: "OPPORTUNITY" | "LEAD" | "ACCOUNT";
      entityId: string;
      recipientEmail: string;
      subject: string;
      body: string;
    }) => {
      const data = await apiFetch<unknown>("/api/v1/activities/send-email", {
        method: "POST",
        body: JSON.stringify(input),
      });
      return activitySchema.parse(data);
    },
    onSuccess: (_, variables) => {
      queryClient.invalidateQueries({
        queryKey: ["activities", variables.entityType, variables.entityId],
      });
    },
  });
}

export function useScheduleMeeting() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (input: {
      entityType: "OPPORTUNITY" | "LEAD" | "ACCOUNT";
      entityId: string;
      subject: string;
      description?: string;
      startAt: string;
      durationMinutes?: number;
      attendeeEmail?: string;
    }) => {
      const data = await apiFetch<unknown>("/api/v1/activities/meetings", {
        method: "POST",
        body: JSON.stringify(input),
      });
      return activitySchema.parse(data);
    },
    onSuccess: (_, variables) => {
      queryClient.invalidateQueries({
        queryKey: ["activities", variables.entityType, variables.entityId],
      });
    },
  });
}
