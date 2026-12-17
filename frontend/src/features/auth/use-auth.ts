"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useRouter } from "next/navigation";
import { z } from "zod";
import { apiFetch, ApiError } from "@/lib/api-client";
import {
  authResponseSchema,
  organizationMembershipSchema,
  type AuthResponse,
  type LoginFormValues,
  type OrganizationMembership,
  type SignupFormValues,
} from "./schemas";

const AUTH_QUERY_KEY = ["auth", "me"] as const;

export function useCurrentUser() {
  return useQuery({
    queryKey: AUTH_QUERY_KEY,
    queryFn: async () => {
      const data = await apiFetch<unknown>("/api/v1/auth/me");
      return authResponseSchema.parse(data);
    },
    retry: (failureCount, error) => {
      if (error instanceof ApiError && error.status === 401) {
        return false;
      }
      return failureCount < 1;
    },
  });
}

export function useSignup() {
  const queryClient = useQueryClient();
  const router = useRouter();

  return useMutation({
    mutationFn: async (values: SignupFormValues): Promise<AuthResponse> => {
      const data = await apiFetch<unknown>("/api/v1/auth/signup", {
        method: "POST",
        body: JSON.stringify(values),
      });
      return authResponseSchema.parse(data);
    },
    onSuccess: (data) => {
      queryClient.setQueryData(AUTH_QUERY_KEY, data);
      router.push("/dashboard");
    },
  });
}

export function useLogin() {
  const queryClient = useQueryClient();
  const router = useRouter();

  return useMutation({
    mutationFn: async (values: LoginFormValues): Promise<AuthResponse> => {
      const data = await apiFetch<unknown>("/api/v1/auth/login", {
        method: "POST",
        body: JSON.stringify(values),
      });
      return authResponseSchema.parse(data);
    },
    onSuccess: (data) => {
      queryClient.setQueryData(AUTH_QUERY_KEY, data);
      router.push("/dashboard");
    },
  });
}

export function useLogout() {
  const queryClient = useQueryClient();
  const router = useRouter();

  return useMutation({
    mutationFn: async () => {
      await apiFetch<void>("/api/v1/auth/logout", { method: "POST" });
    },
    onSuccess: () => {
      queryClient.removeQueries({ queryKey: AUTH_QUERY_KEY });
      router.push("/login");
    },
  });
}

export function useOrganizations(enabled = true) {
  return useQuery({
    queryKey: ["auth", "organizations"] as const,
    enabled,
    queryFn: async (): Promise<OrganizationMembership[]> => {
      const data = await apiFetch<unknown>("/api/v1/auth/organizations");
      return z.array(organizationMembershipSchema).parse(data);
    },
  });
}

export function useSwitchTenant() {
  const queryClient = useQueryClient();
  const router = useRouter();

  return useMutation({
    mutationFn: async (tenantId: string): Promise<AuthResponse> => {
      const data = await apiFetch<unknown>("/api/v1/auth/switch-tenant", {
        method: "POST",
        body: JSON.stringify({ tenantId }),
      });
      return authResponseSchema.parse(data);
    },
    onSuccess: (data) => {
      queryClient.clear();
      queryClient.setQueryData(AUTH_QUERY_KEY, data);
      router.push("/dashboard");
      router.refresh();
    },
  });
}
