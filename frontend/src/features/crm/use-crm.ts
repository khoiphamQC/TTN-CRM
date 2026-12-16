"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { z } from "zod";
import { apiFetch } from "@/lib/api-client";
import {
  accountDetailSchema,
  accountSchema,
  contactSchema,
  leadSchema,
  type ConvertLeadFormValues,
  type CreateAccountFormValues,
  type CreateContactFormValues,
  type CreateLeadFormValues,
  type LeadStatusType,
} from "./schemas";

const LEADS_KEY = ["leads"] as const;
const ACCOUNTS_KEY = ["accounts"] as const;

export function useLeads(status?: LeadStatusType | "ALL", q?: string, enabled = true) {
  return useQuery({
    queryKey: [...LEADS_KEY, status ?? "ALL", q ?? ""],
    enabled,
    queryFn: async () => {
      const params = new URLSearchParams();
      if (status && status !== "ALL") params.set("status", status);
      if (q && q.trim()) params.set("q", q.trim());
      const qs = params.toString();
      const data = await apiFetch<unknown>(`/api/v1/leads${qs ? `?${qs}` : ""}`);
      return z.array(leadSchema).parse(data);
    },
  });
}

export function useCreateLead() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (values: CreateLeadFormValues) => {
      const data = await apiFetch<unknown>("/api/v1/leads", {
        method: "POST",
        body: JSON.stringify({
          ...values,
          email: values.email || undefined,
        }),
      });
      return leadSchema.parse(data);
    },
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: LEADS_KEY });
    },
  });
}

export function useUpdateLeadStatus() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (input: { leadId: string; status: LeadStatusType }) => {
      const data = await apiFetch<unknown>(`/api/v1/leads/${input.leadId}`, {
        method: "PATCH",
        body: JSON.stringify({ status: input.status }),
      });
      return leadSchema.parse(data);
    },
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: LEADS_KEY });
    },
  });
}

export function useConvertLead() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (input: { leadId: string; values: ConvertLeadFormValues }) => {
      const parsedVal = input.values.estimatedValue?.trim();
      return apiFetch<{
        leadId: string;
        accountId: string;
        contactId: string;
        opportunityId: string;
      }>(`/api/v1/leads/${input.leadId}/convert`, {
        method: "POST",
        body: JSON.stringify({
          existingAccountId: input.values.existingAccountId || undefined,
          accountName: input.values.accountName || undefined,
          contactFullName: input.values.contactFullName,
          contactEmail: input.values.contactEmail || undefined,
          contactPhone: input.values.contactPhone || undefined,
          contactJobTitle: input.values.contactJobTitle || undefined,
          opportunityTitle: input.values.opportunityTitle,
          estimatedValue: parsedVal ? Number(parsedVal) : undefined,
          currency: "USD",
        }),
      });
    },
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: LEADS_KEY });
      void queryClient.invalidateQueries({ queryKey: ACCOUNTS_KEY });
    },
  });
}

export function useAccounts(enabled = true) {
  return useQuery({
    queryKey: ACCOUNTS_KEY,
    enabled,
    queryFn: async () => {
      const data = await apiFetch<unknown>("/api/v1/accounts");
      return z.array(accountSchema).parse(data);
    },
  });
}

export function useAccountDetail(accountId: string | null) {
  return useQuery({
    queryKey: [...ACCOUNTS_KEY, accountId],
    enabled: Boolean(accountId),
    queryFn: async () => {
      const data = await apiFetch<unknown>(`/api/v1/accounts/${accountId}`);
      return accountDetailSchema.parse(data);
    },
  });
}

export function useCreateAccount() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (values: CreateAccountFormValues) => {
      const data = await apiFetch<unknown>("/api/v1/accounts", {
        method: "POST",
        body: JSON.stringify(values),
      });
      return accountSchema.parse(data);
    },
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ACCOUNTS_KEY });
    },
  });
}

export function useAddContact() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (input: { accountId: string; values: CreateContactFormValues }) => {
      const data = await apiFetch<unknown>(
        `/api/v1/accounts/${input.accountId}/contacts`,
        {
          method: "POST",
          body: JSON.stringify({
            ...input.values,
            email: input.values.email || undefined,
            primary: false,
          }),
        }
      );
      return contactSchema.parse(data);
    },
    onSuccess: (_res, vars) => {
      void queryClient.invalidateQueries({
        queryKey: [...ACCOUNTS_KEY, vars.accountId],
      });
    },
  });
}
