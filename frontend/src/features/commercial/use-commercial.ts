"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { z } from "zod";
import { apiFetch } from "@/lib/api-client";
import {
  contractSchema,
  estimationSchema,
  milestoneSchema,
  quotationSchema,
  type ContractStatus,
  type MilestoneStatus,
  type QuotationStatus,
} from "./schemas";

const CONTRACTS_KEY = ["contracts"] as const;

export function useEstimations(opportunityId: string | null) {
  return useQuery({
    queryKey: ["estimations", opportunityId],
    enabled: Boolean(opportunityId),
    queryFn: async () => {
      const data = await apiFetch<unknown>(`/api/v1/opportunities/${opportunityId}/estimations`);
      return z.array(estimationSchema).parse(data);
    },
  });
}

export function useCreateEstimation() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (input: {
      opportunityId: string;
      title: string;
      currency?: string;
      items: { roleName: string; seniority: string; manDays: number; unitRate: number }[];
    }) => {
      const data = await apiFetch<unknown>(`/api/v1/opportunities/${input.opportunityId}/estimations`, {
        method: "POST",
        body: JSON.stringify({
          title: input.title,
          currency: input.currency ?? "USD",
          items: input.items,
        }),
      });
      return estimationSchema.parse(data);
    },
    onSuccess: (_, v) => {
      queryClient.invalidateQueries({ queryKey: ["estimations", v.opportunityId] });
    },
  });
}

export function useQuotations(opportunityId: string | null) {
  return useQuery({
    queryKey: ["quotations", opportunityId],
    enabled: Boolean(opportunityId),
    queryFn: async () => {
      const data = await apiFetch<unknown>(`/api/v1/opportunities/${opportunityId}/quotations`);
      return z.array(quotationSchema).parse(data);
    },
  });
}

export function useCreateQuotation() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (input: {
      opportunityId: string;
      estimationId?: string | null;
      title: string;
      discountPct?: number;
      currency?: string;
      items?: { description: string; quantity: number; unitPrice: number }[];
    }) => {
      const data = await apiFetch<unknown>(`/api/v1/opportunities/${input.opportunityId}/quotations`, {
        method: "POST",
        body: JSON.stringify({
          estimationId: input.estimationId ?? null,
          title: input.title,
          discountPct: input.discountPct ?? 0,
          currency: input.currency ?? "USD",
          items: input.items ?? null,
        }),
      });
      return quotationSchema.parse(data);
    },
    onSuccess: (_, v) => {
      queryClient.invalidateQueries({ queryKey: ["quotations", v.opportunityId] });
    },
  });
}

export function useTransitionQuotation() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (input: { quotationId: string; opportunityId: string; status: QuotationStatus }) => {
      const data = await apiFetch<unknown>(`/api/v1/quotations/${input.quotationId}/status`, {
        method: "PATCH",
        body: JSON.stringify({ status: input.status }),
      });
      return quotationSchema.parse(data);
    },
    onSuccess: (_, v) => {
      queryClient.invalidateQueries({ queryKey: ["quotations", v.opportunityId] });
    },
  });
}

export function useContracts(enabled = true) {
  return useQuery({
    queryKey: CONTRACTS_KEY,
    enabled,
    queryFn: async () => {
      const data = await apiFetch<unknown>("/api/v1/contracts");
      return z.array(contractSchema).parse(data);
    },
  });
}

export function useCreateContract() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (input: {
      opportunityId: string;
      quotationId?: string | null;
      contractNumber: string;
      title: string;
      contractValue: number;
      currency?: string;
      milestones?: { title: string; amount: number; dueDate?: string | null }[];
    }) => {
      const data = await apiFetch<unknown>("/api/v1/contracts", {
        method: "POST",
        body: JSON.stringify(input),
      });
      return contractSchema.parse(data);
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: CONTRACTS_KEY });
    },
  });
}

export function useUpdateContractStatus() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (input: { contractId: string; status: ContractStatus }) => {
      const data = await apiFetch<unknown>(`/api/v1/contracts/${input.contractId}/status`, {
        method: "PATCH",
        body: JSON.stringify({ status: input.status }),
      });
      return contractSchema.parse(data);
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: CONTRACTS_KEY });
    },
  });
}

export function useUpdateMilestoneStatus() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (input: { contractId: string; milestoneId: string; status: MilestoneStatus }) => {
      const data = await apiFetch<unknown>(
        `/api/v1/contracts/${input.contractId}/milestones/${input.milestoneId}/status`,
        {
          method: "PATCH",
          body: JSON.stringify({ status: input.status }),
        }
      );
      return milestoneSchema.parse(data);
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: CONTRACTS_KEY });
    },
  });
}
