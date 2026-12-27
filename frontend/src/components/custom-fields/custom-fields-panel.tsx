"use client";

import { useState } from "react";
import { SlidersHorizontal } from "lucide-react";
import type { CustomFieldEntityType } from "@/features/automation/schemas";
import {
  useCustomFieldDefinitions,
  useCustomFieldValues,
  useUpsertCustomFieldValues,
} from "@/features/automation/use-automation";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";

export function CustomFieldsPanel({
  entityType,
  entityId,
  readOnly = false,
}: {
  entityType: CustomFieldEntityType;
  entityId: string;
  readOnly?: boolean;
}) {
  const { data: defs = [], isLoading: defsLoading } = useCustomFieldDefinitions(entityType, true);
  const { data: valueRes } = useCustomFieldValues(entityType, entityId, defs.length > 0);
  const upsertValues = useUpsertCustomFieldValues();

  const [editsByEntity, setEditsByEntity] = useState<Record<string, Record<string, string>>>({});
  const [feedback, setFeedback] = useState<{
    entityKey: string;
    type: "ok" | "err";
    message: string;
  } | null>(null);

  if (defsLoading || defs.length === 0) {
    return null;
  }

  const entityKey = `${entityType}:${entityId}`;
  const currentEdits = editsByEntity[entityKey] ?? {};

  const getDisplayValue = (fieldKey: string) => {
    if (Object.prototype.hasOwnProperty.call(currentEdits, fieldKey)) {
      return currentEdits[fieldKey];
    }
    const raw = valueRes?.values?.[fieldKey];
    return raw !== undefined && raw !== null ? String(raw) : "";
  };

  const setFieldValue = (fieldKey: string, value: string) => {
    setEditsByEntity((prev) => ({
      ...prev,
      [entityKey]: {
        ...(prev[entityKey] ?? {}),
        [fieldKey]: value,
      },
    }));
  };

  const handleSave = async () => {
    setFeedback(null);
    const payload: Record<string, unknown> = {};
    for (const def of defs) {
      const raw = getDisplayValue(def.fieldKey).trim();
      if (!raw) continue;
      payload[def.fieldKey] = def.fieldType === "NUMBER" ? Number(raw) : raw;
    }

    try {
      await upsertValues.mutateAsync({ entityType, entityId, values: payload });
      setEditsByEntity((prev) => {
        const next = { ...prev };
        delete next[entityKey];
        return next;
      });
      setFeedback({ entityKey, type: "ok", message: "Đã lưu Custom Fields." });
    } catch (err) {
      setFeedback({
        entityKey,
        type: "err",
        message: err instanceof Error ? err.message : "Không thể lưu Custom Fields",
      });
    }
  };

  const activeFeedback = feedback?.entityKey === entityKey ? feedback : null;

  return (
    <div className="mt-4 rounded-xl border border-slate-200 bg-slate-50/60 p-3.5">
      <div className="mb-3 flex items-center justify-between">
        <h3 className="flex items-center gap-1.5 text-xs font-semibold text-slate-800">
          <SlidersHorizontal className="h-3.5 w-3.5 text-blue-600" aria-hidden="true" />
          Custom Fields
        </h3>
        {!readOnly && (
          <Button
            type="button"
            variant="secondary"
            className="h-7 px-2.5 text-xs"
            isLoading={upsertValues.isPending}
            onClick={handleSave}
          >
            Lưu Custom Fields
          </Button>
        )}
      </div>

      {activeFeedback && (
        <div
          className={
            activeFeedback.type === "ok"
              ? "mb-2.5 rounded-md border border-emerald-200 bg-emerald-50 px-2.5 py-1.5 text-xs text-emerald-700"
              : "mb-2.5 rounded-md border border-rose-200 bg-rose-50 px-2.5 py-1.5 text-xs text-rose-700"
          }
        >
          {activeFeedback.message}
        </div>
      )}

      <div className="grid gap-2.5 sm:grid-cols-2">
        {defs.map((def) => {
          const val = getDisplayValue(def.fieldKey);
          return (
            <div key={def.id}>
              <label className="mb-1 block text-[11px] font-medium text-slate-600">
                {def.label}
                {def.required ? <span className="ml-0.5 text-rose-600">*</span> : null}
              </label>
              {def.fieldType === "SELECT" ? (
                <select
                  value={val}
                  disabled={readOnly}
                  onChange={(e) => setFieldValue(def.fieldKey, e.target.value)}
                  className="h-9 w-full rounded-lg border border-slate-300 bg-white px-2.5 text-xs text-slate-900 disabled:bg-slate-100"
                >
                  <option value="">-- Chọn --</option>
                  {def.options.map((opt) => (
                    <option key={opt} value={opt}>
                      {opt}
                    </option>
                  ))}
                </select>
              ) : (
                <Input
                  type={
                    def.fieldType === "NUMBER"
                      ? "number"
                      : def.fieldType === "DATE"
                        ? "date"
                        : "text"
                  }
                  value={val}
                  disabled={readOnly}
                  onChange={(e) => setFieldValue(def.fieldKey, e.target.value)}
                  className="h-9 text-xs"
                />
              )}
            </div>
          );
        })}
      </div>
    </div>
  );
}
