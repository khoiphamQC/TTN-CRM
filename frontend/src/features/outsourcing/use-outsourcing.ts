"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { z } from "zod";
import { apiFetch } from "@/lib/api-client";
import {
  checklistItemSchema,
  dashboardSummarySchema,
  handoverSchema,
  requirementBriefSchema,
  type CreateHandoverFormValues,
  type HandoverStatus,
  type UpsertBriefFormValues,
} from "./schemas";

const HANDOVERS_KEY = ["handovers"] as const;
const DASHBOARD_KEY = ["dashboard-summary"] as const;

export function useDashboardSummary(enabled = true) {
  return useQuery({
    queryKey: DASHBOARD_KEY,
    enabled,
    queryFn: async () => {
      const data = await apiFetch<unknown>("/api/v1/dashboard/summary");
      return dashboardSummarySchema.parse(data);
    },
  });
}

export function useRequirementBrief(opportunityId: string | null) {
  return useQuery({
    queryKey: ["requirement-brief", opportunityId],
    enabled: Boolean(opportunityId),
    queryFn: async () => {
      const res = await fetch(`/api/v1/opportunities/${opportunityId}/brief`, {
        credentials: "include",
        headers: { "Content-Type": "application/json" },
      });
      if (res.status === 204) return null;
      if (!res.ok) {
        throw new Error(`Request failed (${res.status})`);
      }
      const data: unknown = await res.json();
      return requirementBriefSchema.parse(data);
    },
  });
}

export function useUpsertRequirementBrief() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (input: { opportunityId: string; values: UpsertBriefFormValues }) => {
      const min =
        input.values.budgetMin && input.values.budgetMin.trim() !== ""
          ? Number(input.values.budgetMin)
          : null;
      const max =
        input.values.budgetMax && input.values.budgetMax.trim() !== ""
          ? Number(input.values.budgetMax)
          : null;
      const data = await apiFetch<unknown>(`/api/v1/opportunities/${input.opportunityId}/brief`, {
        method: "PUT",
        body: JSON.stringify({
          projectType: input.values.projectType,
          summary: input.values.summary,
          scopeDescription: input.values.scopeDescription || null,
          proposedTechStack: input.values.proposedTechStack || null,
          targetTimeline: input.values.targetTimeline || null,
          budgetMin: min,
          budgetMax: max,
          currency: input.values.currency.toUpperCase(),
          presalesNotes: input.values.presalesNotes || null,
        }),
      });
      return requirementBriefSchema.parse(data);
    },
    onSuccess: (_, variables) => {
      queryClient.invalidateQueries({ queryKey: ["requirement-brief", variables.opportunityId] });
    },
  });
}

export function useHandovers(enabled = true) {
  return useQuery({
    queryKey: HANDOVERS_KEY,
    enabled,
    queryFn: async () => {
      const data = await apiFetch<unknown>("/api/v1/handovers");
      return z.array(handoverSchema).parse(data);
    },
  });
}

export function useCreateHandover() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (values: CreateHandoverFormValues) => {
      const data = await apiFetch<unknown>("/api/v1/handovers", {
        method: "POST",
        body: JSON.stringify({
          opportunityId: values.opportunityId,
          deliveryManagerId: values.deliveryManagerId || null,
          projectSummary: values.projectSummary || null,
          keyCommitments: values.keyCommitments || null,
          risksAndNotes: values.risksAndNotes || null,
        }),
      });
      return handoverSchema.parse(data);
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: HANDOVERS_KEY });
      queryClient.invalidateQueries({ queryKey: DASHBOARD_KEY });
    },
  });
}

export function useTransitionHandover() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (input: { handoverId: string; status: HandoverStatus; risksAndNotes?: string }) => {
      const data = await apiFetch<unknown>(`/api/v1/handovers/${input.handoverId}/status`, {
        method: "PATCH",
        body: JSON.stringify({
          status: input.status,
          risksAndNotes: input.risksAndNotes ?? null,
        }),
      });
      return handoverSchema.parse(data);
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: HANDOVERS_KEY });
      queryClient.invalidateQueries({ queryKey: DASHBOARD_KEY });
    },
  });
}

export function useToggleChecklistItem() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (input: { handoverId: string; itemId: string; completed: boolean }) => {
      const data = await apiFetch<unknown>(
        `/api/v1/handovers/${input.handoverId}/checklist/${input.itemId}`,
        {
          method: "PATCH",
          body: JSON.stringify({ completed: input.completed }),
        }
      );
      return checklistItemSchema.parse(data);
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: HANDOVERS_KEY });
    },
  });
}
