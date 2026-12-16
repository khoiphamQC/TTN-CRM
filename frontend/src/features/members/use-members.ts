"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useRouter } from "next/navigation";
import { z } from "zod";
import { apiFetch } from "@/lib/api-client";
import { authResponseSchema } from "@/features/auth/schemas";
import {
  createdInvitationSchema,
  invitationPreviewSchema,
  memberSchema,
  pendingInvitationSchema,
  type CreateInvitationFormValues,
  type RoleType,
} from "./schemas";

const MEMBERS_KEY = ["members"] as const;
const INVITATIONS_KEY = ["invitations"] as const;

export function useMembers(enabled = true) {
  return useQuery({
    queryKey: MEMBERS_KEY,
    enabled,
    queryFn: async () => {
      const data = await apiFetch<unknown>("/api/v1/members");
      return z.array(memberSchema).parse(data);
    },
  });
}

export function useUpdateMember() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (input: {
      membershipId: string;
      role?: RoleType;
      status?: "ACTIVE" | "INACTIVE";
    }) => {
      await apiFetch<void>(`/api/v1/members/${input.membershipId}`, {
        method: "PATCH",
        body: JSON.stringify({
          role: input.role,
          status: input.status,
        }),
      });
    },
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: MEMBERS_KEY });
    },
  });
}

export function usePendingInvitations(enabled = true) {
  return useQuery({
    queryKey: INVITATIONS_KEY,
    enabled,
    queryFn: async () => {
      const data = await apiFetch<unknown>("/api/v1/invitations");
      return z.array(pendingInvitationSchema).parse(data);
    },
  });
}

export function useCreateInvitation() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (values: CreateInvitationFormValues) => {
      const data = await apiFetch<unknown>("/api/v1/invitations", {
        method: "POST",
        body: JSON.stringify(values),
      });
      return createdInvitationSchema.parse(data);
    },
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: INVITATIONS_KEY });
    },
  });
}

export function useRevokeInvitation() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (invitationId: string) => {
      await apiFetch<void>(`/api/v1/invitations/${invitationId}`, {
        method: "DELETE",
      });
    },
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: INVITATIONS_KEY });
    },
  });
}

export function useInvitationPreview(token: string) {
  return useQuery({
    queryKey: ["invitation-preview", token],
    enabled: Boolean(token),
    retry: false,
    queryFn: async () => {
      const params = new URLSearchParams({ token });
      const data = await apiFetch<unknown>(
        `/api/v1/invitations/preview?${params.toString()}`
      );
      return invitationPreviewSchema.parse(data);
    },
  });
}

export function useAcceptInvitation() {
  const queryClient = useQueryClient();
  const router = useRouter();
  return useMutation({
    mutationFn: async (input: {
      token: string;
      fullName?: string;
      password: string;
    }) => {
      const data = await apiFetch<unknown>("/api/v1/invitations/accept", {
        method: "POST",
        body: JSON.stringify(input),
      });
      return authResponseSchema.parse(data);
    },
    onSuccess: (data) => {
      queryClient.setQueryData(["auth", "me"], data);
      router.push("/dashboard");
    },
  });
}
