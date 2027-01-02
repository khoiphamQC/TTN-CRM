"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { apiFetch } from "@/lib/api-client";
import {
  myPermissionsResponseSchema,
  rbacMatrixResponseSchema,
  type UpdateRbacEntryInput,
} from "./schemas";

const RBAC_MATRIX_KEY = ["rbac", "matrix"] as const;
const MY_PERMISSIONS_KEY = ["rbac", "my-permissions"] as const;

export function useRbacMatrix(enabled = true) {
  return useQuery({
    queryKey: RBAC_MATRIX_KEY,
    enabled,
    queryFn: async () => {
      const data = await apiFetch<unknown>("/api/v1/rbac/matrix");
      return rbacMatrixResponseSchema.parse(data);
    },
  });
}

export function useMyPermissions(enabled = true) {
  return useQuery({
    queryKey: MY_PERMISSIONS_KEY,
    enabled,
    queryFn: async () => {
      const data = await apiFetch<unknown>("/api/v1/rbac/my-permissions");
      return myPermissionsResponseSchema.parse(data);
    },
  });
}

export function useUpdateRbacMatrix() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (entries: UpdateRbacEntryInput[]) => {
      const data = await apiFetch<unknown>("/api/v1/rbac/matrix", {
        method: "PUT",
        body: JSON.stringify({ entries }),
      });
      return rbacMatrixResponseSchema.parse(data);
    },
    onSuccess: (updated) => {
      queryClient.setQueryData(RBAC_MATRIX_KEY, updated);
      void queryClient.invalidateQueries({ queryKey: MY_PERMISSIONS_KEY });
    },
  });
}

export function useResetRbacMatrix() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async () => {
      const data = await apiFetch<unknown>("/api/v1/rbac/matrix/reset", {
        method: "POST",
      });
      return rbacMatrixResponseSchema.parse(data);
    },
    onSuccess: (updated) => {
      queryClient.setQueryData(RBAC_MATRIX_KEY, updated);
      void queryClient.invalidateQueries({ queryKey: MY_PERMISSIONS_KEY });
    },
  });
}
