"use client";

import { useRef, useState } from "react";
import { Download, FileText, Paperclip, Trash2, Upload } from "lucide-react";
import { Button } from "@/components/ui/button";
import { ApiError } from "@/lib/api-client";
import type { AttachmentEntityType } from "@/features/attachments/schemas";
import {
  useAttachments,
  useDeleteAttachment,
  useUploadAttachment,
} from "@/features/attachments/use-attachments";

function formatFileSize(bytes: number): string {
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
}

export function AttachmentSection({
  entityType,
  entityId,
  title = "Tài liệu đính kèm",
  compact = false,
}: {
  entityType: AttachmentEntityType;
  entityId: string;
  title?: string;
  compact?: boolean;
}) {
  const inputRef = useRef<HTMLInputElement | null>(null);
  const [error, setError] = useState<string | null>(null);

  const { data: files = [], isLoading } = useAttachments(entityType, entityId);
  const uploadMutation = useUploadAttachment();
  const deleteMutation = useDeleteAttachment();

  const handleFileChange = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    e.target.value = "";
    if (!file) return;

    setError(null);
    try {
      await uploadMutation.mutateAsync({ entityType, entityId, file });
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Không thể tải file lên");
    }
  };

  return (
    <div
      className={
        compact
          ? "mt-2 space-y-2 border-t border-slate-100 pt-2"
          : "space-y-2.5 rounded-lg border border-slate-200 bg-slate-50/60 p-3"
      }
    >
      <div className="flex items-center justify-between gap-2">
        <div className="flex items-center gap-1.5 text-xs font-medium text-slate-700">
          <Paperclip className="h-3.5 w-3.5 text-slate-500" />
          <span>
            {title} ({files.length})
          </span>
        </div>
        <div>
          <input
            ref={inputRef}
            type="file"
            className="hidden"
            accept=".pdf,.doc,.docx,.xls,.xlsx,.ppt,.pptx,.txt,.csv,.png,.jpg,.jpeg,.webp,.zip"
            onChange={handleFileChange}
          />
          <Button
            type="button"
            variant="secondary"
            className="h-7 px-2.5 text-[11px]"
            disabled={uploadMutation.isPending}
            onClick={() => inputRef.current?.click()}
          >
            <Upload className="h-3 w-3" />
            {uploadMutation.isPending ? "Đang tải..." : "Đính kèm file"}
          </Button>
        </div>
      </div>

      {error && <p className="text-xs text-rose-600">{error}</p>}

      {isLoading ? (
        <p className="text-xs text-slate-500">Đang tải danh sách file...</p>
      ) : files.length === 0 ? (
        <p className="text-[11px] text-slate-500">Chưa có tài liệu đính kèm.</p>
      ) : (
        <ul className="space-y-1.5">
          {files.map((f) => (
            <li
              key={f.id}
              className="flex items-center justify-between gap-2 rounded-md border border-slate-200 bg-white px-2.5 py-1.5 text-xs"
            >
              <div className="flex min-w-0 items-center gap-2">
                <FileText className="h-3.5 w-3.5 shrink-0 text-slate-400" />
                <span className="truncate font-medium text-slate-800" title={f.originalFilename}>
                  {f.originalFilename}
                </span>
                <span className="shrink-0 tabular-nums text-[11px] text-slate-400">
                  {formatFileSize(f.fileSize)}
                </span>
              </div>
              <div className="flex shrink-0 items-center gap-1">
                <a
                  href={`/api/v1/attachments/${f.id}/download`}
                  className="inline-flex h-6 w-6 items-center justify-center rounded text-slate-500 hover:bg-slate-100 hover:text-slate-900"
                  title="Tải xuống"
                  aria-label={`Tải ${f.originalFilename}`}
                >
                  <Download className="h-3.5 w-3.5" />
                </a>
                <button
                  type="button"
                  disabled={deleteMutation.isPending}
                  onClick={async () => {
                    setError(null);
                    try {
                      await deleteMutation.mutateAsync({
                        attachmentId: f.id,
                        entityType,
                        entityId,
                      });
                    } catch (err) {
                      setError(err instanceof ApiError ? err.message : "Không thể xóa file");
                    }
                  }}
                  className="inline-flex h-6 w-6 items-center justify-center rounded text-slate-400 hover:bg-rose-50 hover:text-rose-600"
                  title="Xóa file"
                  aria-label={`Xóa ${f.originalFilename}`}
                >
                  <Trash2 className="h-3.5 w-3.5" />
                </button>
              </div>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
