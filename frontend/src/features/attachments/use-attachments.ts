"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { apiFetch } from "@/lib/api-client";
import type { AttachmentEntityType, FileAttachment } from "./schemas";

const key = (entityType: AttachmentEntityType, entityId?: string | null) =>
  ["attachments", entityType, entityId] as const;

export function useAttachments(entityType: AttachmentEntityType, entityId?: string | null) {
  return useQuery({
    queryKey: key(entityType, entityId),
    enabled: Boolean(entityId),
    queryFn: () =>
      apiFetch<FileAttachment[]>(
        `/api/v1/attachments?entityType=${encodeURIComponent(entityType)}&entityId=${encodeURIComponent(entityId!)}`
      ),
  });
}

export function useUploadAttachment() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({
      entityType,
      entityId,
      file,
    }: {
      entityType: AttachmentEntityType;
      entityId: string;
      file: File;
    }) => {
      const formData = new FormData();
      formData.append("file", file);
      return apiFetch<FileAttachment>(
        `/api/v1/attachments?entityType=${encodeURIComponent(entityType)}&entityId=${encodeURIComponent(entityId)}`,
        {
          method: "POST",
          body: formData,
        }
      );
    },
    onSuccess: (_data, variables) => {
      qc.invalidateQueries({ queryKey: key(variables.entityType, variables.entityId) });
    },
  });
}

export function useDeleteAttachment() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({
      attachmentId,
    }: {
      attachmentId: string;
      entityType: AttachmentEntityType;
      entityId: string;
    }) =>
      apiFetch<void>(`/api/v1/attachments/${attachmentId}`, {
        method: "DELETE",
      }),
    onSuccess: (_data, variables) => {
      qc.invalidateQueries({ queryKey: key(variables.entityType, variables.entityId) });
    },
  });
}
