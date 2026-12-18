"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { apiFetch } from "@/lib/api-client";
import {
  customerSuccessItemSchema,
  customerSuccessOverviewSchema,
  type CreateUpsellFormValues,
  type UpdateHealthFormValues,
} from "./schemas";

const CS_KEY = ["customer-success-contracts"] as const;

export function useCustomerSuccessOverview(enabled = true) {
  return useQuery({
    queryKey: CS_KEY,
    enabled,
    queryFn: async () => {
      const data = await apiFetch<unknown>("/api/v1/customer-success/contracts");
      return customerSuccessOverviewSchema.parse(data);
    },
  });
}

export function useUpdateCustomerHealth() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async ({
      contractId,
      payload,
    }: {
      contractId: string;
      payload: UpdateHealthFormValues;
    }) => {
      const data = await apiFetch<unknown>(
        `/api/v1/customer-success/contracts/${contractId}`,
        {
          method: "PUT",
          body: JSON.stringify({
            healthScore: payload.healthScore,
            renewalStatus: payload.renewalStatus,
            renewalTargetDate: payload.renewalTargetDate || null,
            notes: payload.notes || null,
          }),
        }
      );
      return customerSuccessItemSchema.parse(data);
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: CS_KEY });
    },
  });
}

export function useCreateUpsellOpportunity() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async ({
      contractId,
      payload,
    }: {
      contractId: string;
      payload: CreateUpsellFormValues;
    }) => {
      const data = await apiFetch<unknown>(
        `/api/v1/customer-success/contracts/${contractId}/upsell`,
        {
          method: "POST",
          body: JSON.stringify({
            title: payload.title,
            estimatedValue: payload.estimatedValue,
            expectedCloseDate: payload.expectedCloseDate || null,
          }),
        }
      );
      return customerSuccessItemSchema.parse(data);
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: CS_KEY });
      queryClient.invalidateQueries({ queryKey: ["opportunities"] });
    },
  });
}
