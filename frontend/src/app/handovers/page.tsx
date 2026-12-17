"use client";

import { useEffect, useMemo, useState } from "react";
import { useRouter } from "next/navigation";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { CheckCircle2, Circle, ClipboardCheck, Plus, X } from "lucide-react";
import { useCurrentUser, useLogout } from "@/features/auth/use-auth";
import { useMembers } from "@/features/members/use-members";
import { useOpportunities } from "@/features/sales/use-sales";
import {
  createHandoverFormSchema,
  type CreateHandoverFormValues,
  type Handover,
  type HandoverStatus,
} from "@/features/outsourcing/schemas";
import {
  useCreateHandover,
  useHandovers,
  useToggleChecklistItem,
  useTransitionHandover,
} from "@/features/outsourcing/use-outsourcing";
import { AppShell } from "@/components/layout/app-shell";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { ApiError } from "@/lib/api-client";

const statusTone: Record<HandoverStatus, "neutral" | "brand" | "success" | "danger"> = {
  PENDING: "neutral",
  IN_REVIEW: "brand",
  ACCEPTED: "success",
  REJECTED: "danger",
};

export default function HandoversPage() {
  const router = useRouter();
  const { data: session, isLoading: sessionLoading, isError: sessionError } = useCurrentUser();
  const logout = useLogout();

  const [statusFilter, setStatusFilter] = useState<HandoverStatus | "ALL">("ALL");
  const [selectedId, setSelectedId] = useState<string | null>(null);
  const [showCreateModal, setShowCreateModal] = useState(false);
  const [rejectTarget, setRejectTarget] = useState<Handover | null>(null);
  const [rejectNotes, setRejectNotes] = useState("");
  const [feedbackError, setFeedbackError] = useState<string | null>(null);

  useEffect(() => {
    if (!sessionLoading && (sessionError || !session)) {
      router.replace("/login");
    }
  }, [sessionLoading, sessionError, session, router]);

  const isAuth = Boolean(session);
  const role = session?.role ?? "";
  const canCreate = role === "ORG_ADMIN" || role === "SALES_MANAGER" || role === "SALES_REP";
  const canTransition = role === "ORG_ADMIN" || role === "SALES_MANAGER" || role === "DELIVERY";

  const { data: handovers = [], isLoading, isError } = useHandovers(isAuth);
  const { data: opportunities = [] } = useOpportunities("", isAuth && canCreate);
  const { data: members = [] } = useMembers(isAuth);

  const deliveryManagers = useMemo(
    () => members.filter((m) => m.status === "ACTIVE" && m.role === "DELIVERY"),
    [members]
  );

  const wonOpportunities = useMemo(() => {
    const existingOppIds = new Set(handovers.map((h) => h.opportunityId));
    return opportunities.filter((o) => o.closedWon && !existingOppIds.has(o.id));
  }, [opportunities, handovers]);

  const filtered = useMemo(
    () => (statusFilter === "ALL" ? handovers : handovers.filter((h) => h.status === statusFilter)),
    [handovers, statusFilter]
  );

  const selected = useMemo(
    () => handovers.find((h) => h.id === selectedId) ?? filtered[0] ?? null,
    [handovers, filtered, selectedId]
  );

  const createHandover = useCreateHandover();
  const transitionHandover = useTransitionHandover();
  const toggleChecklist = useToggleChecklistItem();

  const handleTransition = async (handover: Handover, nextStatus: HandoverStatus, notes?: string) => {
    setFeedbackError(null);
    try {
      await transitionHandover.mutateAsync({
        handoverId: handover.id,
        status: nextStatus,
        risksAndNotes: notes,
      });
    } catch (err) {
      setFeedbackError(err instanceof ApiError ? err.message : "Không thể cập nhật trạng thái Handover");
    }
  };

  if (sessionLoading || !session) {
    return (
      <div className="flex min-h-screen items-center justify-center bg-[#f8fafc] text-sm text-[#64748b]">
        Đang kiểm tra phiên đăng nhập...
      </div>
    );
  }

  return (
    <AppShell
      session={session}
      pageTitle="Delivery Handovers"
      isLoggingOut={logout.isPending}
      onLogout={async () => {
        await logout.mutateAsync();
        router.replace("/login");
      }}
    >
      <div className="space-y-5">
        <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
          <div>
            <h1 className="text-lg font-semibold text-[#0f172a]">Sales-to-Delivery Handovers</h1>
            <p className="text-sm text-[#64748b]">
              Bàn giao dự án từ Sales/Presales sang Delivery sau khi Opportunity đạt Closed Won.
            </p>
          </div>
          {canCreate && (
            <Button onClick={() => setShowCreateModal(true)}>
              <Plus className="h-4 w-4" />
              Tạo Handover
            </Button>
          )}
        </div>

        {/* Status Filter Tabs */}
        <div className="flex flex-wrap gap-1.5">
          {(["ALL", "PENDING", "IN_REVIEW", "ACCEPTED", "REJECTED"] as const).map((tab) => (
            <button
              key={tab}
              type="button"
              onClick={() => setStatusFilter(tab)}
              className={`rounded-lg border px-3 py-1.5 text-xs font-medium transition-colors ${
                statusFilter === tab
                  ? "border-slate-900 bg-slate-900 text-white"
                  : "border-slate-200 bg-white text-slate-600 hover:text-slate-900"
              }`}
            >
              {tab === "ALL" ? `Tất cả (${handovers.length})` : tab}
            </button>
          ))}
        </div>

        {feedbackError && (
          <div className="flex items-center justify-between rounded-lg border border-red-200 bg-red-50 px-3.5 py-2.5 text-sm text-red-700">
            <span>{feedbackError}</span>
            <button type="button" onClick={() => setFeedbackError(null)} aria-label="Đóng thông báo">
              <X className="h-4 w-4" />
            </button>
          </div>
        )}

        {isLoading ? (
          <div className="rounded-xl border border-slate-200 bg-white p-8 text-center text-sm text-slate-500">
            Đang tải danh sách Delivery Handover...
          </div>
        ) : isError ? (
          <div className="rounded-xl border border-red-200 bg-red-50 p-6 text-sm text-red-700">
            Không thể tải danh sách Handover.
          </div>
        ) : filtered.length === 0 ? (
          <div className="rounded-xl border border-dashed border-slate-300 bg-white p-10 text-center">
            <ClipboardCheck className="mx-auto h-8 w-8 text-slate-400" />
            <p className="mt-2 text-sm font-medium text-slate-800">Chưa có Delivery Handover nào</p>
            <p className="mt-1 text-xs text-slate-500">
              Opportunity cần đạt trạng thái Closed Won và có Requirement Brief trước khi tạo Handover.
            </p>
          </div>
        ) : (
          <div className="grid gap-5 lg:grid-cols-12">
            {/* Left List */}
            <div className="space-y-2.5 lg:col-span-5">
              {filtered.map((item) => (
                <button
                  key={item.id}
                  type="button"
                  onClick={() => setSelectedId(item.id)}
                  className={`w-full rounded-xl border bg-white p-4 text-left transition-colors ${
                    selected?.id === item.id
                      ? "border-blue-600 ring-1 ring-blue-600"
                      : "border-slate-200 hover:border-slate-300"
                  }`}
                >
                  <div className="flex items-start justify-between gap-2">
                    <p className="text-sm font-semibold text-slate-900">{item.opportunityTitle}</p>
                    <Badge tone={statusTone[item.status]}>{item.status}</Badge>
                  </div>
                  <p className="mt-1 text-xs text-slate-500">{item.accountName}</p>
                  <div className="mt-2 flex items-center justify-between text-xs text-slate-500">
                    <span>DM: {item.deliveryManagerName ?? "Chưa gán"}</span>
                    <span className="tabular-nums">
                      {item.checklist.filter((c) => c.completed).length}/{item.checklist.length} mục
                    </span>
                  </div>
                </button>
              ))}
            </div>

            {/* Right Detail */}
            {selected && (
              <div className="rounded-xl border border-slate-200 bg-white p-5 lg:col-span-7">
                <div className="flex flex-wrap items-start justify-between gap-3 border-b border-slate-200 pb-4">
                  <div>
                    <div className="flex items-center gap-2">
                      <h2 className="text-base font-semibold text-slate-900">{selected.opportunityTitle}</h2>
                      <Badge tone={statusTone[selected.status]}>{selected.status}</Badge>
                    </div>
                    <p className="mt-1 text-xs text-slate-500">
                      Account: {selected.accountName} · Bàn giao bởi {selected.handedOverByName}
                    </p>
                  </div>

                  {canTransition && selected.status !== "ACCEPTED" && (
                    <div className="flex flex-wrap gap-2">
                      {(selected.status === "PENDING" || selected.status === "REJECTED") && (
                        <Button
                          variant="secondary"
                          disabled={transitionHandover.isPending}
                          onClick={() => handleTransition(selected, "IN_REVIEW")}
                        >
                          Bắt đầu Review
                        </Button>
                      )}
                      {(selected.status === "PENDING" || selected.status === "IN_REVIEW") && (
                        <>
                          <Button
                            disabled={transitionHandover.isPending}
                            onClick={() => handleTransition(selected, "ACCEPTED")}
                          >
                            Chấp nhận (Accept)
                          </Button>
                          <Button
                            variant="danger"
                            disabled={transitionHandover.isPending}
                            onClick={() => {
                              setRejectNotes("");
                              setRejectTarget(selected);
                            }}
                          >
                            Từ chối (Reject)
                          </Button>
                        </>
                      )}
                    </div>
                  )}
                </div>

                <div className="mt-4 space-y-4">
                  <div>
                    <p className="text-xs font-medium text-slate-500">Tóm tắt dự án</p>
                    <p className="mt-1 text-sm text-slate-800">{selected.projectSummary ?? "—"}</p>
                  </div>

                  {selected.keyCommitments && (
                    <div>
                      <p className="text-xs font-medium text-slate-500">Cam kết chính</p>
                      <p className="mt-1 text-sm text-slate-800">{selected.keyCommitments}</p>
                    </div>
                  )}

                  {selected.risksAndNotes && (
                    <div className="rounded-lg border border-amber-200 bg-amber-50 p-3 text-xs text-amber-900">
                      <span className="font-semibold">Rủi ro / Ghi chú:</span> {selected.risksAndNotes}
                    </div>
                  )}

                  <div>
                    <h3 className="text-sm font-semibold text-slate-900">Checklist bàn giao</h3>
                    <div className="mt-2 space-y-2">
                      {selected.checklist.map((item) => (
                        <button
                          key={item.id}
                          type="button"
                          onClick={() =>
                            toggleChecklist.mutate({
                              handoverId: selected.id,
                              itemId: item.id,
                              completed: !item.completed,
                            })
                          }
                          className="flex w-full items-center gap-2.5 rounded-lg border border-slate-200 px-3 py-2 text-left text-sm hover:bg-slate-50"
                        >
                          {item.completed ? (
                            <CheckCircle2 className="h-4 w-4 shrink-0 text-emerald-600" />
                          ) : (
                            <Circle className="h-4 w-4 shrink-0 text-slate-400" />
                          )}
                          <span className={item.completed ? "text-slate-400 line-through" : "text-slate-800"}>
                            {item.title}
                          </span>
                        </button>
                      ))}
                    </div>
                  </div>
                </div>
              </div>
            )}
          </div>
        )}
      </div>

      {/* Create Handover Modal */}
      {showCreateModal && (
        <CreateHandoverModal
          wonOpportunities={wonOpportunities}
          deliveryManagers={deliveryManagers}
          isPending={createHandover.isPending}
          onClose={() => setShowCreateModal(false)}
          onSubmit={async (values) => {
            await createHandover.mutateAsync(values);
            setShowCreateModal(false);
          }}
        />
      )}

      {/* Reject Reason Modal */}
      {rejectTarget && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4">
          <div className="w-full max-w-md rounded-xl border border-slate-200 bg-white p-5 shadow-lg">
            <h2 className="text-base font-semibold text-slate-900">Từ chối Handover (Reject)</h2>
            <p className="mt-1 text-sm text-slate-500">
              Vui lòng nhập lý do từ chối hoặc thiếu sót cần bổ sung cho{" "}
              <span className="font-medium text-slate-900">{rejectTarget.opportunityTitle}</span>.
            </p>
            <textarea
              rows={3}
              value={rejectNotes}
              onChange={(e) => setRejectNotes(e.target.value)}
              placeholder="VD: Thiếu tài liệu API spec hoặc chưa chốt SLA..."
              className="mt-3 w-full rounded-lg border border-slate-200 px-3 py-2 text-sm focus:border-blue-600 focus:outline-none"
            />
            <div className="mt-4 flex justify-end gap-2">
              <Button variant="secondary" onClick={() => setRejectTarget(null)}>
                Hủy
              </Button>
              <Button
                variant="danger"
                disabled={transitionHandover.isPending}
                onClick={async () => {
                  if (!rejectNotes.trim()) {
                    setFeedbackError("Vui lòng nhập lý do từ chối (risks_and_notes)");
                    return;
                  }
                  await handleTransition(rejectTarget, "REJECTED", rejectNotes.trim());
                  setRejectTarget(null);
                }}
              >
                Xác nhận Reject
              </Button>
            </div>
          </div>
        </div>
      )}
    </AppShell>
  );
}

function CreateHandoverModal({
  wonOpportunities,
  deliveryManagers,
  isPending,
  onClose,
  onSubmit,
}: {
  wonOpportunities: { id: string; title: string; accountName: string }[];
  deliveryManagers: { userId: string; fullName: string }[];
  isPending: boolean;
  onClose: () => void;
  onSubmit: (values: CreateHandoverFormValues) => Promise<void>;
}) {
  const [submitError, setSubmitError] = useState<string | null>(null);
  const form = useForm<CreateHandoverFormValues>({
    resolver: zodResolver(createHandoverFormSchema),
    defaultValues: {
      opportunityId: wonOpportunities[0]?.id ?? "",
      deliveryManagerId: deliveryManagers[0]?.userId ?? "",
      projectSummary: "",
      keyCommitments: "",
      risksAndNotes: "",
    },
  });

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4">
      <div className="w-full max-w-md rounded-xl border border-slate-200 bg-white p-5 shadow-lg">
        <div className="flex items-center justify-between">
          <h2 className="text-base font-semibold text-slate-900">Tạo Delivery Handover</h2>
          <button type="button" onClick={onClose} aria-label="Đóng">
            <X className="h-4 w-4 text-slate-500" />
          </button>
        </div>

        <form
          onSubmit={form.handleSubmit(async (values) => {
            setSubmitError(null);
            try {
              await onSubmit(values);
            } catch (err) {
              setSubmitError(err instanceof ApiError ? err.message : "Không thể tạo Handover");
            }
          })}
          className="mt-4 space-y-3"
        >
          <div>
            <label htmlFor="ho-opp" className="text-xs font-medium text-slate-600">
              Opportunity (Closed Won) *
            </label>
            <select
              id="ho-opp"
              {...form.register("opportunityId")}
              className="mt-1 w-full rounded-lg border border-slate-200 bg-white px-3 py-2 text-sm"
            >
              <option value="">-- Chọn deal Closed Won --</option>
              {wonOpportunities.map((o) => (
                <option key={o.id} value={o.id}>
                  {o.title} ({o.accountName})
                </option>
              ))}
            </select>
            {form.formState.errors.opportunityId && (
              <p className="mt-1 text-xs text-red-600">{form.formState.errors.opportunityId.message}</p>
            )}
          </div>

          <div>
            <label htmlFor="ho-dm" className="text-xs font-medium text-slate-600">
              Delivery Manager tiếp nhận
            </label>
            <select
              id="ho-dm"
              {...form.register("deliveryManagerId")}
              className="mt-1 w-full rounded-lg border border-slate-200 bg-white px-3 py-2 text-sm"
            >
              <option value="">-- Chọn Delivery Manager --</option>
              {deliveryManagers.map((dm) => (
                <option key={dm.userId} value={dm.userId}>
                  {dm.fullName}
                </option>
              ))}
            </select>
          </div>

          <div>
            <label htmlFor="ho-commitments" className="text-xs font-medium text-slate-600">
              Cam kết chính (Key Commitments)
            </label>
            <textarea
              id="ho-commitments"
              rows={2}
              placeholder="VD: Go-live MVP sau 12 tuần, SLA 99.9%..."
              {...form.register("keyCommitments")}
              className="mt-1 w-full rounded-lg border border-slate-200 px-3 py-2 text-sm"
            />
          </div>

          {submitError && <p className="text-xs text-red-600">{submitError}</p>}

          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="secondary" onClick={onClose}>
              Hủy
            </Button>
            <Button type="submit" disabled={isPending}>
              {isPending ? "Đang tạo..." : "Tạo Handover"}
            </Button>
          </div>
        </form>
      </div>
    </div>
  );
}
