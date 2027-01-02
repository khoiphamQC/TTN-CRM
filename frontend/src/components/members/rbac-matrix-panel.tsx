"use client";

import { useMemo, useState } from "react";
import { AlertCircle, CheckCircle2, Lock, RotateCcw, Save } from "lucide-react";
import { ApiError } from "@/lib/api-client";
import type { RoleType } from "@/features/members/schemas";
import type { UpdateRbacEntryInput } from "@/features/rbac/schemas";
import {
  useRbacMatrix,
  useResetRbacMatrix,
  useUpdateRbacMatrix,
} from "@/features/rbac/use-rbac";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";

const roleShortLabels: Record<RoleType, string> = {
  ORG_ADMIN: "Org Admin",
  SALES_MANAGER: "Sales Mgr",
  SALES_REP: "Sales Rep",
  PRESALES: "Presales",
  DELIVERY: "Delivery",
};

function cellId(role: RoleType, permissionKey: string): string {
  return `${role}::${permissionKey}`;
}

interface RbacMatrixPanelProps {
  canEdit: boolean;
}

export function RbacMatrixPanel({ canEdit }: RbacMatrixPanelProps) {
  const matrixQuery = useRbacMatrix(true);
  const updateMatrix = useUpdateRbacMatrix();
  const resetMatrix = useResetRbacMatrix();

  const [pendingEdits, setPendingEdits] = useState<Record<string, boolean>>({});
  const [feedback, setFeedback] = useState<{
    type: "success" | "error";
    message: string;
  } | null>(null);

  const serverCellMap = useMemo(() => {
    const map = new Map<string, { allowed: boolean; locked: boolean }>();
    for (const cell of matrixQuery.data?.matrix ?? []) {
      map.set(cellId(cell.role, cell.permissionKey), {
        allowed: cell.allowed,
        locked: cell.locked,
      });
    }
    return map;
  }, [matrixQuery.data]);

  const dirtyEntries = useMemo<UpdateRbacEntryInput[]>(() => {
    const entries: UpdateRbacEntryInput[] = [];
    for (const [key, nextAllowed] of Object.entries(pendingEdits)) {
      const serverState = serverCellMap.get(key);
      if (!serverState || serverState.locked) continue;
      if (serverState.allowed !== nextAllowed) {
        const [role, permissionKey] = key.split("::");
        entries.push({
          role: role as RoleType,
          permissionKey,
          allowed: nextAllowed,
        });
      }
    }
    return entries;
  }, [pendingEdits, serverCellMap]);

  const toggleCell = (role: RoleType, permissionKey: string) => {
    if (!canEdit) return;
    const key = cellId(role, permissionKey);
    const serverState = serverCellMap.get(key);
    if (!serverState || serverState.locked) return;
    setFeedback(null);
    setPendingEdits((prev) => {
      const current = key in prev ? prev[key] : serverState.allowed;
      return { ...prev, [key]: !current };
    });
  };

  const handleSave = () => {
    if (dirtyEntries.length === 0) return;
    setFeedback(null);
    updateMatrix.mutate(dirtyEntries, {
      onSuccess: () => {
        setPendingEdits({});
        setFeedback({
          type: "success",
          message: `Đã lưu ${dirtyEntries.length} thay đổi phân quyền.`,
        });
      },
      onError: (err) => {
        setFeedback({
          type: "error",
          message:
            err instanceof ApiError
              ? err.message
              : "Không thể cập nhật ma trận phân quyền.",
        });
      },
    });
  };

  const handleReset = () => {
    setFeedback(null);
    resetMatrix.mutate(undefined, {
      onSuccess: () => {
        setPendingEdits({});
        setFeedback({
          type: "success",
          message: "Đã khôi phục ma trận phân quyền về mặc định hệ thống.",
        });
      },
      onError: (err) => {
        setFeedback({
          type: "error",
          message:
            err instanceof ApiError
              ? err.message
              : "Không thể khôi phục mặc định.",
        });
      },
    });
  };

  if (matrixQuery.isLoading) {
    return (
      <div className="space-y-3 rounded-xl border border-slate-200 bg-white p-5">
        <Skeleton className="h-8 w-64" />
        <Skeleton className="h-64 w-full" />
      </div>
    );
  }

  if (matrixQuery.isError || !matrixQuery.data) {
    return (
      <div
        role="alert"
        className="flex items-start gap-2 rounded-xl border border-rose-200 bg-rose-50 p-4 text-sm text-rose-700"
      >
        <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
        <span>
          {matrixQuery.error instanceof ApiError
            ? matrixQuery.error.message
            : "Không thể tải ma trận phân quyền."}
        </span>
      </div>
    );
  }

  const { roles, permissions } = matrixQuery.data;

  return (
    <section className="overflow-hidden rounded-xl border border-slate-200 bg-white">
      <div className="flex flex-wrap items-center justify-between gap-3 border-b border-slate-200 px-5 py-4">
        <div>
          <div className="flex items-center gap-2">
            <h2 className="text-sm font-semibold text-slate-900">
              Ma trận phân quyền theo Organization (Custom RBAC)
            </h2>
            {!canEdit && <Badge tone="neutral">Chỉ xem</Badge>}
            {dirtyEntries.length > 0 && (
              <Badge tone="brand">{dirtyEntries.length} thay đổi chưa lưu</Badge>
            )}
          </div>
          <p className="mt-1 text-xs text-slate-500">
            Cột <span className="font-medium text-slate-700">Org Admin</span>{" "}
            được khóa cứng để chống tự gỡ quyền quản trị. Thay đổi được cô lập
            riêng cho Organization hiện tại bằng RLS.
          </p>
        </div>

        {canEdit && (
          <div className="flex items-center gap-2">
            <Button
              variant="secondary"
              onClick={handleReset}
              disabled={resetMatrix.isPending || updateMatrix.isPending}
              className="h-8 px-3 text-xs"
            >
              <RotateCcw className="h-3.5 w-3.5" aria-hidden="true" />
              Mặc định
            </Button>
            <Button
              onClick={handleSave}
              disabled={dirtyEntries.length === 0 || resetMatrix.isPending}
              isLoading={updateMatrix.isPending}
              className="h-8 px-3 text-xs"
            >
              <Save className="h-3.5 w-3.5" aria-hidden="true" />
              Lưu thay đổi
            </Button>
          </div>
        )}
      </div>

      {feedback && (
        <div
          role={feedback.type === "error" ? "alert" : "status"}
          className={`flex items-center gap-2 border-b px-5 py-2.5 text-xs ${
            feedback.type === "error"
              ? "border-rose-200 bg-rose-50 text-rose-700"
              : "border-emerald-200 bg-emerald-50 text-emerald-700"
          }`}
        >
          {feedback.type === "error" ? (
            <AlertCircle className="h-3.5 w-3.5 shrink-0" aria-hidden="true" />
          ) : (
            <CheckCircle2 className="h-3.5 w-3.5 shrink-0" aria-hidden="true" />
          )}
          <span>{feedback.message}</span>
        </div>
      )}

      <div className="overflow-x-auto">
        <table className="w-full text-left text-sm">
          <thead className="bg-slate-50 text-xs font-medium text-slate-600">
            <tr>
              <th className="min-w-[260px] px-5 py-3">Quyền nghiệp vụ</th>
              <th className="px-3 py-3">Nhóm</th>
              {roles.map((role) => (
                <th key={role} className="px-3 py-3 text-center whitespace-nowrap">
                  <span className="inline-flex items-center gap-1">
                    {roleShortLabels[role]}
                    {role === "ORG_ADMIN" && (
                      <Lock
                        className="h-3 w-3 text-slate-400"
                        aria-label="Đã khóa"
                      />
                    )}
                  </span>
                </th>
              ))}
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-200">
            {permissions.map((perm) => (
              <tr key={perm.key} className="hover:bg-slate-50/70">
                <td className="px-5 py-3">
                  <p className="text-sm font-medium text-slate-900">
                    {perm.description}
                  </p>
                  <p className="font-mono text-[11px] text-slate-400">
                    {perm.key}
                  </p>
                </td>
                <td className="px-3 py-3 whitespace-nowrap">
                  <Badge tone="neutral">{perm.category}</Badge>
                </td>
                {roles.map((role) => {
                  const key = cellId(role, perm.key);
                  const serverState = serverCellMap.get(key) ?? {
                    allowed: false,
                    locked: role === "ORG_ADMIN",
                  };
                  const checked =
                    key in pendingEdits
                      ? pendingEdits[key]
                      : serverState.allowed;
                  const isDirty =
                    key in pendingEdits &&
                    pendingEdits[key] !== serverState.allowed;
                  const disabled = !canEdit || serverState.locked;

                  return (
                    <td key={role} className="px-3 py-3 text-center">
                      <input
                        type="checkbox"
                        checked={checked}
                        disabled={disabled}
                        onChange={() => toggleCell(role, perm.key)}
                        aria-label={`${perm.key} cho ${role}`}
                        className={`h-4 w-4 rounded border-slate-300 text-blue-600 focus:ring-blue-600 ${
                          disabled
                            ? "cursor-not-allowed opacity-60"
                            : "cursor-pointer"
                        } ${isDirty ? "ring-2 ring-blue-400 ring-offset-1" : ""}`}
                      />
                    </td>
                  );
                })}
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </section>
  );
}
