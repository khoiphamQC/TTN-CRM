"use client";

import { useState } from "react";
import { ArrowDown, ArrowUp, Lock, Plus, Trash2, X } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { ApiError } from "@/lib/api-client";
import type { PipelineStage } from "@/features/sales/schemas";
import {
  useCreatePipelineStage,
  useDeletePipelineStage,
  useReorderPipelineStages,
  useUpdatePipelineStage,
} from "@/features/sales/use-sales";

export function ManageStagesModal({
  stages,
  onClose,
}: {
  stages: PipelineStage[];
  onClose: () => void;
}) {
  const createStage = useCreatePipelineStage();
  const updateStage = useUpdatePipelineStage();
  const reorderStages = useReorderPipelineStages();
  const deleteStage = useDeletePipelineStage();

  const [newName, setNewName] = useState("");
  const [newProb, setNewProb] = useState("40");
  const [editingId, setEditingId] = useState<string | null>(null);
  const [editName, setEditName] = useState("");
  const [editProb, setEditProb] = useState("50");
  const [error, setError] = useState<string | null>(null);

  const busy =
    createStage.isPending ||
    updateStage.isPending ||
    reorderStages.isPending ||
    deleteStage.isPending;

  const handleCreate = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!newName.trim()) return;
    setError(null);
    try {
      await createStage.mutateAsync({
        name: newName.trim(),
        probability: Math.max(0, Math.min(100, Number(newProb) || 0)),
      });
      setNewName("");
      setNewProb("40");
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Không thể tạo stage mới");
    }
  };

  const handleSaveEdit = async (stage: PipelineStage) => {
    if (!editName.trim()) return;
    setError(null);
    try {
      await updateStage.mutateAsync({
        stageId: stage.id,
        name: editName.trim(),
        probability: stage.closedWon
          ? 100
          : stage.closedLost
            ? 0
            : Math.max(0, Math.min(100, Number(editProb) || 0)),
      });
      setEditingId(null);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Không thể cập nhật stage");
    }
  };

  const handleMove = async (index: number, delta: -1 | 1) => {
    const target = index + delta;
    if (target < 0 || target >= stages.length) return;
    setError(null);
    const nextOrder = [...stages];
    const [moved] = nextOrder.splice(index, 1);
    nextOrder.splice(target, 0, moved);
    try {
      await reorderStages.mutateAsync(nextOrder.map((s) => s.id));
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Không thể sắp xếp lại stage");
    }
  };

  const handleDelete = async (stage: PipelineStage) => {
    setError(null);
    try {
      await deleteStage.mutateAsync(stage.id);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Không thể xóa stage");
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4">
      <div className="w-full max-w-xl rounded-xl border border-slate-200 bg-white p-5 shadow-xl">
        <div className="flex items-center justify-between gap-2">
          <div>
            <h2 className="text-base font-semibold text-slate-900">
              Cấu hình Pipeline Stages
            </h2>
            <p className="text-xs text-slate-500">
              Tùy chỉnh các giai đoạn bán hàng, xác suất chốt (%) và thứ tự hiển thị trên Kanban.
            </p>
          </div>
          <button type="button" onClick={onClose} aria-label="Đóng">
            <X className="h-4 w-4 text-slate-500" />
          </button>
        </div>

        {error && (
          <div className="mt-3 rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-xs text-rose-700">
            {error}
          </div>
        )}

        <div className="mt-4 max-h-72 space-y-2 overflow-y-auto pr-1">
          {stages.map((stage, idx) => {
            const isSystem = stage.closedWon || stage.closedLost;
            const isEditing = editingId === stage.id;
            return (
              <div
                key={stage.id}
                className="flex items-center justify-between gap-2 rounded-lg border border-slate-200 bg-slate-50/70 px-3 py-2 text-xs"
              >
                {isEditing ? (
                  <div className="flex flex-1 items-center gap-2">
                    <Input
                      value={editName}
                      onChange={(e) => setEditName(e.target.value)}
                      className="h-8 text-xs"
                    />
                    {!isSystem && (
                      <Input
                        type="number"
                        min="0"
                        max="100"
                        value={editProb}
                        onChange={(e) => setEditProb(e.target.value)}
                        className="h-8 w-20 text-xs"
                      />
                    )}
                    <Button
                      type="button"
                      className="h-8 px-2.5 text-xs"
                      disabled={busy}
                      onClick={() => handleSaveEdit(stage)}
                    >
                      Lưu
                    </Button>
                    <Button
                      type="button"
                      variant="ghost"
                      className="h-8 px-2 text-xs"
                      onClick={() => setEditingId(null)}
                    >
                      Hủy
                    </Button>
                  </div>
                ) : (
                  <>
                    <div className="min-w-0 flex-1">
                      <div className="flex items-center gap-1.5">
                        <span className="font-medium text-slate-900">{stage.name}</span>
                        {isSystem && (
                          <span className="inline-flex items-center gap-0.5 rounded bg-slate-200 px-1.5 py-0.5 text-[10px] font-medium text-slate-600">
                            <Lock className="h-2.5 w-2.5" />
                            Hệ thống
                          </span>
                        )}
                      </div>
                      <p className="tabular-nums text-[11px] text-slate-500">
                        Vị trí #{stage.position} · Xác suất {stage.probability}%
                      </p>
                    </div>
                    <div className="flex shrink-0 items-center gap-1">
                      <button
                        type="button"
                        disabled={busy || idx === 0}
                        onClick={() => handleMove(idx, -1)}
                        className="rounded p-1 text-slate-500 hover:bg-slate-200 disabled:opacity-30"
                        title="Di chuyển lên"
                        aria-label={`Đưa ${stage.name} lên`}
                      >
                        <ArrowUp className="h-3.5 w-3.5" />
                      </button>
                      <button
                        type="button"
                        disabled={busy || idx === stages.length - 1}
                        onClick={() => handleMove(idx, 1)}
                        className="rounded p-1 text-slate-500 hover:bg-slate-200 disabled:opacity-30"
                        title="Di chuyển xuống"
                        aria-label={`Đưa ${stage.name} xuống`}
                      >
                        <ArrowDown className="h-3.5 w-3.5" />
                      </button>
                      <Button
                        type="button"
                        variant="ghost"
                        className="h-7 px-2 text-[11px]"
                        disabled={busy}
                        onClick={() => {
                          setEditingId(stage.id);
                          setEditName(stage.name);
                          setEditProb(String(stage.probability));
                        }}
                      >
                        Sửa
                      </Button>
                      <button
                        type="button"
                        disabled={busy || isSystem}
                        onClick={() => handleDelete(stage)}
                        className="rounded p-1 text-slate-400 hover:bg-rose-50 hover:text-rose-600 disabled:opacity-30"
                        title={isSystem ? "Stage hệ thống không thể xóa" : "Xóa stage"}
                        aria-label={`Xóa ${stage.name}`}
                      >
                        <Trash2 className="h-3.5 w-3.5" />
                      </button>
                    </div>
                  </>
                )}
              </div>
            );
          })}
        </div>

        <form
          onSubmit={handleCreate}
          className="mt-4 flex flex-wrap items-end gap-2 border-t border-slate-200 pt-4"
        >
          <div className="flex-1 min-w-[180px]">
            <label className="text-xs font-medium text-slate-600">Thêm Stage mới</label>
            <Input
              placeholder="VD: Technical Review"
              value={newName}
              onChange={(e) => setNewName(e.target.value)}
              required
            />
          </div>
          <div className="w-24">
            <label className="text-xs font-medium text-slate-600">Xác suất (%)</label>
            <Input
              type="number"
              min="0"
              max="100"
              value={newProb}
              onChange={(e) => setNewProb(e.target.value)}
              required
            />
          </div>
          <Button type="submit" disabled={busy}>
            <Plus className="mr-1 h-4 w-4" />
            Thêm Stage
          </Button>
        </form>
      </div>
    </div>
  );
}
