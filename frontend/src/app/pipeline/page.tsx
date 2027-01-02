"use client";

import { useEffect, useMemo, useState } from "react";
import { useRouter } from "next/navigation";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import {
  Building2,
  Calendar,
  CheckCircle2,
  Circle,
  Kanban,
  List,
  Lock,
  Mail,
  MessageSquare,
  Phone,
  Plus,
  Search,
  SlidersHorizontal,
  UserCheck,
  Users,
  X,
} from "lucide-react";
import { useCurrentUser, useLogout } from "@/features/auth/use-auth";
import { useAccounts } from "@/features/crm/use-crm";
import { useMembers } from "@/features/members/use-members";
import {
  upsertBriefFormSchema,
  type UpsertBriefFormValues,
} from "@/features/outsourcing/schemas";
import {
  useRequirementBrief,
  useUpsertRequirementBrief,
} from "@/features/outsourcing/use-outsourcing";
import {
  useCreateEstimation,
  useCreateQuotation,
  useEstimations,
  useQuotations,
  useTransitionQuotation,
} from "@/features/commercial/use-commercial";
import { AttachmentSection } from "@/components/attachments/attachment-section";
import { EmailMeetingComposer } from "@/components/activities/email-meeting-composer";
import { CustomFieldsPanel } from "@/components/custom-fields/custom-fields-panel";
import { ManageStagesModal } from "@/components/pipeline/manage-stages-modal";
import {
  createActivitySchema,
  createOpportunitySchema,
  createTaskSchema,
  type ActivityType,
  type CreateActivityFormValues,
  type CreateOpportunityFormValues,
  type CreateTaskFormValues,
  type Opportunity,
  type PipelineStage,
  type TaskStatus,
} from "@/features/sales/schemas";
import {
  useActivities,
  useAssignPresales,
  useChangeOpportunityStage,
  useCreateActivity,
  useCreateOpportunity,
  useCreateTask,
  useOpportunities,
  usePipelineStages,
  useTasks,
  useUpdateTaskStatus,
} from "@/features/sales/use-sales";
import { AppShell } from "@/components/layout/app-shell";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { ApiError } from "@/lib/api-client";
import { cn } from "@/lib/utils";

function formatMoney(value: number | null, currency = "USD") {
  if (value === null || value === undefined) return "—";
  const safeCurrency = /^[A-Za-z]{3}$/.test(currency) ? currency.toUpperCase() : "USD";
  try {
    return new Intl.NumberFormat("en-US", {
      style: "currency",
      currency: safeCurrency,
      maximumFractionDigits: 2,
    }).format(value);
  } catch {
    return `${value.toLocaleString("en-US")} ${safeCurrency}`;
  }
}

function formatDateTime(iso: string) {
  return new Date(iso).toLocaleString("vi-VN", {
    day: "2-digit",
    month: "2-digit",
    year: "numeric",
    hour: "2-digit",
    minute: "2-digit",
  });
}

function ActivityIcon({ type }: { type: ActivityType }) {
  switch (type) {
    case "CALL":
      return <Phone className="h-3.5 w-3.5 text-emerald-600" />;
    case "MEETING":
      return <Users className="h-3.5 w-3.5 text-indigo-600" />;
    case "EMAIL":
      return <Mail className="h-3.5 w-3.5 text-amber-600" />;
    default:
      return <MessageSquare className="h-3.5 w-3.5 text-slate-600" />;
  }
}

export default function PipelinePage() {
  const router = useRouter();
  const { data: session, isLoading: sessionLoading, isError: sessionError } = useCurrentUser();
  const logout = useLogout();

  const [viewMode, setViewMode] = useState<"kanban" | "list">("kanban");
  const [search, setSearch] = useState("");
  const [selectedOppId, setSelectedOppId] = useState<string | null>(null);
  const [showCreateModal, setShowCreateModal] = useState(false);
  const [showStagesModal, setShowStagesModal] = useState(false);
  const [lostModalTarget, setLostModalTarget] = useState<{ opp: Opportunity; stage: PipelineStage } | null>(null);
  const [lostReasonInput, setLostReasonInput] = useState("");
  const [feedbackError, setFeedbackError] = useState<string | null>(null);

  useEffect(() => {
    if (!sessionLoading && (sessionError || !session)) {
      router.replace("/login");
    }
  }, [sessionLoading, sessionError, session, router]);

  const isAuthenticated = Boolean(session);
  const role = session?.role ?? "";
  const canEditDeals = role === "ORG_ADMIN" || role === "SALES_MANAGER" || role === "SALES_REP";
  const canManageTeam = role === "ORG_ADMIN" || role === "SALES_MANAGER";

  const { data: stages = [], isLoading: stagesLoading } = usePipelineStages(isAuthenticated);
  const { data: opportunities = [], isLoading: oppsLoading, isError: oppsError } = useOpportunities(
    search,
    isAuthenticated
  );
  const { data: accounts = [] } = useAccounts(isAuthenticated && canEditDeals);
  const { data: members = [] } = useMembers(isAuthenticated);

  const presalesMembers = useMemo(
    () => members.filter((m) => m.status === "ACTIVE" && m.role === "PRESALES"),
    [members]
  );
  const activeMembers = useMemo(() => members.filter((m) => m.status === "ACTIVE"), [members]);

  const selectedOpp = useMemo(
    () => opportunities.find((o) => o.id === selectedOppId) ?? null,
    [opportunities, selectedOppId]
  );

  const changeStage = useChangeOpportunityStage();
  const assignPresales = useAssignPresales();
  const createOpportunity = useCreateOpportunity();

  const pipelineMetrics = useMemo(() => {
    const openDeals = opportunities.filter((o) => !o.closedWon && !o.closedLost);
    const wonDeals = opportunities.filter((o) => o.closedWon);
    const openValue = openDeals.reduce((sum, o) => sum + (o.estimatedValue ?? 0), 0);
    const wonValue = wonDeals.reduce((sum, o) => sum + (o.estimatedValue ?? 0), 0);
    return { openCount: openDeals.length, openValue, wonCount: wonDeals.length, wonValue };
  }, [opportunities]);

  const handleStageSelect = async (opp: Opportunity, nextStageId: string) => {
    setFeedbackError(null);
    if (nextStageId === opp.stageId) return;
    const targetStage = stages.find((s) => s.id === nextStageId);
    if (!targetStage) return;

    if (targetStage.closedLost) {
      setLostReasonInput("");
      setLostModalTarget({ opp, stage: targetStage });
      return;
    }

    try {
      await changeStage.mutateAsync({ opportunityId: opp.id, stageId: nextStageId });
    } catch (err) {
      setFeedbackError(err instanceof ApiError ? err.message : "Không thể chuyển stage");
    }
  };

  const handleConfirmLost = async () => {
    if (!lostModalTarget) return;
    const trimmed = lostReasonInput.trim();
    if (!trimmed) {
      setFeedbackError("Vui lòng nhập lý do mất deal (lost_reason)");
      return;
    }
    setFeedbackError(null);
    try {
      await changeStage.mutateAsync({
        opportunityId: lostModalTarget.opp.id,
        stageId: lostModalTarget.stage.id,
        lostReason: trimmed,
      });
      setLostModalTarget(null);
    } catch (err) {
      setFeedbackError(err instanceof ApiError ? err.message : "Không thể đóng deal");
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
      pageTitle="Pipeline & Deals"
      isLoggingOut={logout.isPending}
      onLogout={async () => {
        await logout.mutateAsync();
        router.replace("/login");
      }}
    >
      <div className="space-y-5">
        {/* Header & Controls */}
        <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
          <div>
            <h1 className="text-lg font-semibold text-[#0f172a]">Sales Pipeline</h1>
            <p className="text-sm text-[#64748b]">
              Theo dõi Opportunity qua các giai đoạn từ tiếp nhận đến chốt hợp đồng.
            </p>
          </div>
          <div className="flex flex-wrap items-center gap-2">
            <div className="relative w-64">
              <Search className="pointer-events-none absolute left-2.5 top-2.5 h-4 w-4 text-[#94a3b8]" />
              <Input
                value={search}
                onChange={(e) => setSearch(e.target.value)}
                placeholder="Tìm deal hoặc Account..."
                className="pl-8"
              />
            </div>
            <div className="inline-flex rounded-lg border border-[#e2e8f0] bg-white p-0.5">
              <button
                type="button"
                onClick={() => setViewMode("kanban")}
                className={cn(
                  "inline-flex items-center gap-1.5 rounded-md px-2.5 py-1.5 text-xs font-medium transition-colors",
                  viewMode === "kanban" ? "bg-[#0f172a] text-white" : "text-[#475569] hover:text-[#0f172a]"
                )}
              >
                <Kanban className="h-3.5 w-3.5" />
                Kanban
              </button>
              <button
                type="button"
                onClick={() => setViewMode("list")}
                className={cn(
                  "inline-flex items-center gap-1.5 rounded-md px-2.5 py-1.5 text-xs font-medium transition-colors",
                  viewMode === "list" ? "bg-[#0f172a] text-white" : "text-[#475569] hover:text-[#0f172a]"
                )}
              >
                <List className="h-3.5 w-3.5" />
                Danh sách
              </button>
            </div>
            {canManageTeam && (
              <Button variant="secondary" onClick={() => setShowStagesModal(true)}>
                <SlidersHorizontal className="mr-1.5 h-4 w-4" />
                Cấu hình Stages
              </Button>
            )}
            {canEditDeals && (
              <Button onClick={() => setShowCreateModal(true)}>
                <Plus className="mr-1.5 h-4 w-4" />
                Tạo Opportunity
              </Button>
            )}
          </div>
        </div>

        {/* Summary Strip */}
        <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
          <div className="rounded-xl border border-[#e2e8f0] bg-white px-4 py-3">
            <p className="text-xs font-medium text-[#64748b]">Pipeline đang mở</p>
            <p className="mt-1 text-xl font-semibold tabular-nums text-[#0f172a]">
              {formatMoney(pipelineMetrics.openValue)}
            </p>
          </div>
          <div className="rounded-xl border border-[#e2e8f0] bg-white px-4 py-3">
            <p className="text-xs font-medium text-[#64748b]">Số deal đang xử lý</p>
            <p className="mt-1 text-xl font-semibold tabular-nums text-[#0f172a]">
              {pipelineMetrics.openCount}
            </p>
          </div>
          <div className="rounded-xl border border-[#e2e8f0] bg-white px-4 py-3">
            <p className="text-xs font-medium text-[#64748b]">Closed Won</p>
            <p className="mt-1 text-xl font-semibold tabular-nums text-emerald-700">
              {pipelineMetrics.wonCount} deals · {formatMoney(pipelineMetrics.wonValue)}
            </p>
          </div>
        </div>

        {feedbackError && (
          <div className="flex items-center justify-between rounded-lg border border-red-200 bg-red-50 px-3.5 py-2.5 text-sm text-red-700">
            <span>{feedbackError}</span>
            <button type="button" onClick={() => setFeedbackError(null)} aria-label="Đóng thông báo">
              <X className="h-4 w-4" />
            </button>
          </div>
        )}

        {/* Loading / Error */}
        {(stagesLoading || oppsLoading) && (
          <div className="rounded-xl border border-[#e2e8f0] bg-white p-8 text-center text-sm text-[#64748b]">
            Đang tải dữ liệu Pipeline...
          </div>
        )}

        {oppsError && (
          <div className="rounded-xl border border-red-200 bg-red-50 p-6 text-sm text-red-700">
            Không thể tải danh sách Opportunity. Vui lòng thử lại sau.
          </div>
        )}

        {/* Kanban View */}
        {!stagesLoading && !oppsLoading && !oppsError && viewMode === "kanban" && (
          <div className="flex gap-4 overflow-x-auto pb-4">
            {stages.map((stage) => {
              const stageOpps = opportunities.filter((o) => o.stageId === stage.id);
              const stageSum = stageOpps.reduce((sum, o) => sum + (o.estimatedValue ?? 0), 0);

              return (
                <div
                  key={stage.id}
                  className="flex w-72 shrink-0 flex-col rounded-xl border border-[#e2e8f0] bg-[#f8fafc]"
                >
                  <div className="flex items-center justify-between border-b border-[#e2e8f0] px-3.5 py-3">
                    <div>
                      <div className="flex items-center gap-2">
                        <span className="text-sm font-semibold text-[#0f172a]">{stage.name}</span>
                        <span className="rounded-full bg-[#e2e8f0] px-2 py-0.5 text-xs font-medium tabular-nums text-[#334155]">
                          {stageOpps.length}
                        </span>
                      </div>
                      <p className="mt-0.5 text-xs tabular-nums text-[#64748b]">
                        {stage.probability}% · {formatMoney(stageSum)}
                      </p>
                    </div>
                  </div>

                  <div className="flex flex-1 flex-col gap-2.5 p-2.5">
                    {stageOpps.length === 0 ? (
                      <div className="rounded-lg border border-dashed border-[#cbd5e1] px-3 py-6 text-center text-xs text-[#94a3b8]">
                        Chưa có deal
                      </div>
                    ) : (
                      stageOpps.map((opp) => {
                        const isClosed = opp.closedWon || opp.closedLost;
                        const stageLocked = !canEditDeals || (isClosed && !canManageTeam);

                        return (
                          <div
                            key={opp.id}
                            className={cn(
                              "rounded-lg border bg-white p-3 transition-colors",
                              selectedOppId === opp.id
                                ? "border-[#4f46e5] ring-1 ring-[#4f46e5]"
                                : "border-[#e2e8f0] hover:border-[#cbd5e1]"
                            )}
                          >
                            <button
                              type="button"
                              onClick={() => setSelectedOppId(opp.id)}
                              className="w-full text-left"
                            >
                              <div className="flex items-start justify-between gap-2">
                                <span className="text-sm font-medium text-[#0f172a] line-clamp-2">
                                  {opp.title}
                                </span>
                                {isClosed && (
                                  <Badge tone={opp.closedWon ? "success" : "danger"}>
                                    {opp.closedWon ? "Won" : "Lost"}
                                  </Badge>
                                )}
                              </div>
                              <div className="mt-1.5 flex items-center gap-1.5 text-xs text-[#64748b]">
                                <Building2 className="h-3.5 w-3.5 shrink-0" />
                                <span className="truncate">{opp.accountName}</span>
                              </div>
                              <div className="mt-2 flex items-center justify-between text-xs">
                                <span className="font-semibold tabular-nums text-[#0f172a]">
                                  {formatMoney(opp.estimatedValue, opp.currency)}
                                </span>
                                <span className="text-[#64748b] truncate max-w-[110px]">{opp.ownerName}</span>
                              </div>
                              {opp.presalesName && (
                                <div className="mt-1.5 inline-flex items-center gap-1 rounded bg-[#eef2ff] px-1.5 py-0.5 text-[11px] font-medium text-[#4338ca]">
                                  <UserCheck className="h-3 w-3" />
                                  Presales: {opp.presalesName}
                                </div>
                              )}
                            </button>

                            <div className="mt-2.5 border-t border-[#f1f5f9] pt-2">
                              <div className="flex items-center justify-between gap-2">
                                <select
                                  aria-label={`Chuyển stage cho ${opp.title}`}
                                  disabled={stageLocked || changeStage.isPending}
                                  value={opp.stageId}
                                  onChange={(e) => handleStageSelect(opp, e.target.value)}
                                  className="w-full rounded-md border border-[#e2e8f0] bg-[#f8fafc] px-2 py-1 text-xs text-[#334155] focus:border-[#4f46e5] focus:outline-none disabled:cursor-not-allowed disabled:opacity-60"
                                >
                                  {stages.map((s) => (
                                    <option key={s.id} value={s.id}>
                                      {s.name}
                                    </option>
                                  ))}
                                </select>
                                {stageLocked && (
                                  <Lock
                                    className="h-3.5 w-3.5 shrink-0 text-[#94a3b8]"
                                    aria-label="Không có quyền đổi stage"
                                  />
                                )}
                              </div>
                            </div>
                          </div>
                        );
                      })
                    )}
                  </div>
                </div>
              );
            })}
          </div>
        )}

        {/* List View */}
        {!stagesLoading && !oppsLoading && !oppsError && viewMode === "list" && (
          <div className="overflow-hidden rounded-xl border border-[#e2e8f0] bg-white">
            <table className="w-full text-left text-sm">
              <thead className="border-b border-[#e2e8f0] bg-[#f8fafc] text-xs font-medium text-[#64748b]">
                <tr>
                  <th className="px-4 py-3">Opportunity</th>
                  <th className="px-4 py-3">Account</th>
                  <th className="px-4 py-3">Stage</th>
                  <th className="px-4 py-3 text-right">Giá trị</th>
                  <th className="px-4 py-3">Owner</th>
                  <th className="px-4 py-3">Presales</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[#f1f5f9]">
                {opportunities.length === 0 ? (
                  <tr>
                    <td colSpan={6} className="px-4 py-8 text-center text-sm text-[#64748b]">
                      Chưa có Opportunity nào trong phạm vi quyền của bạn.
                    </td>
                  </tr>
                ) : (
                  opportunities.map((opp) => (
                    <tr
                      key={opp.id}
                      onClick={() => setSelectedOppId(opp.id)}
                      className="cursor-pointer hover:bg-[#f8fafc]"
                    >
                      <td className="px-4 py-3 font-medium text-[#0f172a]">{opp.title}</td>
                      <td className="px-4 py-3 text-[#475569]">{opp.accountName}</td>
                      <td className="px-4 py-3">
                        <Badge tone={opp.closedWon ? "success" : opp.closedLost ? "danger" : "neutral"}>
                          {opp.stageName}
                        </Badge>
                      </td>
                      <td className="px-4 py-3 text-right font-medium tabular-nums text-[#0f172a]">
                        {formatMoney(opp.estimatedValue, opp.currency)}
                      </td>
                      <td className="px-4 py-3 text-[#475569]">{opp.ownerName}</td>
                      <td className="px-4 py-3 text-[#475569]">{opp.presalesName ?? "—"}</td>
                    </tr>
                  ))
                )}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {/* Deal Detail Slide-over */}
      {selectedOpp && (
        <OpportunityDetailDrawer
          opp={selectedOpp}
          stages={stages}
          canEditDeals={canEditDeals}
          canManageTeam={canManageTeam}
          presalesMembers={presalesMembers}
          activeMembers={activeMembers}
          onClose={() => setSelectedOppId(null)}
          onStageChange={handleStageSelect}
          onAssignPresales={async (presalesId) => {
            setFeedbackError(null);
            try {
              await assignPresales.mutateAsync({ opportunityId: selectedOpp.id, presalesId });
            } catch (err) {
              setFeedbackError(err instanceof ApiError ? err.message : "Không thể gán Presales");
            }
          }}
        />
      )}

      {/* Create Opportunity Modal */}
      {showCreateModal && (
        <CreateOpportunityModal
          accounts={accounts}
          isPending={createOpportunity.isPending}
          onClose={() => setShowCreateModal(false)}
          onSubmit={async (values) => {
            setFeedbackError(null);
            await createOpportunity.mutateAsync(values);
            setShowCreateModal(false);
          }}
        />
      )}

      {/* Closed Lost Reason Modal */}
      {lostModalTarget && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4">
          <div className="w-full max-w-md rounded-xl border border-[#e2e8f0] bg-white p-5 shadow-lg">
            <h2 className="text-base font-semibold text-[#0f172a]">Đóng Opportunity (Closed Lost)</h2>
            <p className="mt-1 text-sm text-[#64748b]">
              Vui lòng nhập lý do mất deal cho <span className="font-medium text-[#0f172a]">{lostModalTarget.opp.title}</span>.
            </p>
            <div className="mt-4 space-y-2">
              <label htmlFor="lost-reason" className="text-xs font-medium text-[#475569]">
                Lý do mất deal *
              </label>
              <textarea
                id="lost-reason"
                rows={3}
                value={lostReasonInput}
                onChange={(e) => setLostReasonInput(e.target.value)}
                placeholder="Ví dụ: Khách hàng cắt giảm ngân sách Q4..."
                className="w-full rounded-lg border border-[#e2e8f0] px-3 py-2 text-sm focus:border-[#4f46e5] focus:outline-none"
              />
            </div>
            <div className="mt-4 flex justify-end gap-2">
              <Button variant="secondary" onClick={() => setLostModalTarget(null)}>
                Hủy
              </Button>
              <Button
                variant="danger"
                disabled={changeStage.isPending}
                onClick={handleConfirmLost}
              >
                Xác nhận Closed Lost
              </Button>
            </div>
          </div>
        </div>
      )}
      {showStagesModal && (
        <ManageStagesModal
          stages={stages}
          onClose={() => setShowStagesModal(false)}
        />
      )}
    </AppShell>
  );
}

function OpportunityDetailDrawer({
  opp,
  stages,
  canEditDeals,
  canManageTeam,
  presalesMembers,
  activeMembers,
  onClose,
  onStageChange,
  onAssignPresales,
}: {
  opp: Opportunity;
  stages: PipelineStage[];
  canEditDeals: boolean;
  canManageTeam: boolean;
  presalesMembers: { userId: string; fullName: string }[];
  activeMembers: { userId: string; fullName: string }[];
  onClose: () => void;
  onStageChange: (opp: Opportunity, stageId: string) => void;
  onAssignPresales: (presalesId: string | null) => void;
}) {
  const { data: activities = [], isLoading: actLoading } = useActivities("OPPORTUNITY", opp.id);
  const { data: tasks = [], isLoading: taskLoading } = useTasks("OPPORTUNITY", opp.id);
  const createActivity = useCreateActivity();
  const createTask = useCreateTask();
  const updateTaskStatus = useUpdateTaskStatus();
  const [drawerError, setDrawerError] = useState<string | null>(null);

  const activityForm = useForm<CreateActivityFormValues>({
    resolver: zodResolver(createActivitySchema),
    defaultValues: { activityType: "NOTE", subject: "", description: "" },
  });

  const taskForm = useForm<CreateTaskFormValues>({
    resolver: zodResolver(createTaskSchema),
    defaultValues: { title: "", priority: "MEDIUM", dueDate: "", assigneeId: "" },
  });

  const isClosed = opp.closedWon || opp.closedLost;
  const stageLocked = !canEditDeals || (isClosed && !canManageTeam);

  return (
    <div className="fixed inset-0 z-40 flex justify-end bg-black/30">
      <div className="flex h-full w-full max-w-xl flex-col border-l border-[#e2e8f0] bg-white shadow-xl">
        {/* Drawer Header */}
        <div className="flex items-start justify-between border-b border-[#e2e8f0] px-5 py-4">
          <div className="min-w-0 pr-4">
            <div className="flex items-center gap-2">
              <h2 className="truncate text-base font-semibold text-[#0f172a]">{opp.title}</h2>
              <Badge tone={opp.closedWon ? "success" : opp.closedLost ? "danger" : "neutral"}>
                {opp.stageName}
              </Badge>
            </div>
            <p className="mt-1 text-xs text-[#64748b]">
              {opp.accountName} · Giá trị:{" "}
              <span className="font-medium tabular-nums text-[#0f172a]">
                {formatMoney(opp.estimatedValue, opp.currency)}
              </span>
            </p>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Đóng chi tiết"
            className="rounded-lg p-1.5 text-[#64748b] hover:bg-[#f1f5f9] hover:text-[#0f172a]"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        {/* Drawer Body */}
        <div className="flex-1 space-y-6 overflow-y-auto px-5 py-4">
          {/* Deal Controls */}
          <div className="grid grid-cols-1 gap-3 rounded-xl border border-[#e2e8f0] bg-[#f8fafc] p-3.5 sm:grid-cols-2">
            <div>
              <label className="text-xs font-medium text-[#64748b]">Stage</label>
              <select
                disabled={stageLocked}
                value={opp.stageId}
                onChange={(e) => onStageChange(opp, e.target.value)}
                className="mt-1 w-full rounded-md border border-[#e2e8f0] bg-white px-2.5 py-1.5 text-sm text-[#0f172a] disabled:opacity-60"
              >
                {stages.map((s) => (
                  <option key={s.id} value={s.id}>
                    {s.name} ({s.probability}%)
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label className="text-xs font-medium text-[#64748b]">Presales phụ trách</label>
              {canManageTeam ? (
                <select
                  value={opp.presalesId ?? ""}
                  onChange={(e) => onAssignPresales(e.target.value || null)}
                  className="mt-1 w-full rounded-md border border-[#e2e8f0] bg-white px-2.5 py-1.5 text-sm text-[#0f172a]"
                >
                  <option value="">Chưa phân công</option>
                  {presalesMembers.map((m) => (
                    <option key={m.userId} value={m.userId}>
                      {m.fullName}
                    </option>
                  ))}
                </select>
              ) : (
                <p className="mt-2 text-sm font-medium text-[#0f172a]">
                  {opp.presalesName ?? "Chưa phân công"}
                </p>
              )}
            </div>

            {opp.lostReason && (
              <div className="sm:col-span-2 rounded-lg border border-red-200 bg-red-50 px-3 py-2 text-xs text-red-700">
                <span className="font-medium">Lý do Closed Lost:</span> {opp.lostReason}
              </div>
            )}
          </div>

          <CustomFieldsPanel entityType="OPPORTUNITY" entityId={opp.id} />

          <RequirementBriefSection opportunityId={opp.id} isClosedWon={opp.closedWon} />

          <CommercialSection opportunityId={opp.id} canManageTeam={canManageTeam} />

          {/* Tasks Section */}
          <section className="space-y-3">
            <h3 className="text-sm font-semibold text-[#0f172a]">Tasks ({tasks.length})</h3>
            {drawerError && (
              <div className="flex items-center justify-between rounded-lg border border-red-200 bg-red-50 px-3 py-2 text-xs text-red-700">
                <span>{drawerError}</span>
                <button type="button" onClick={() => setDrawerError(null)} aria-label="Đóng lỗi">
                  <X className="h-3.5 w-3.5" />
                </button>
              </div>
            )}
            <form
              onSubmit={taskForm.handleSubmit(async (values) => {
                setDrawerError(null);
                try {
                  await createTask.mutateAsync({
                    entityType: "OPPORTUNITY",
                    entityId: opp.id,
                    title: values.title,
                    priority: values.priority,
                    dueAt: values.dueDate ? new Date(`${values.dueDate}T23:59:59`).toISOString() : null,
                    assigneeId: values.assigneeId || null,
                  });
                  taskForm.reset();
                } catch (err) {
                  setDrawerError(err instanceof ApiError ? err.message : "Không thể tạo Task");
                }
              })}
              className="flex flex-col gap-2 rounded-lg border border-[#e2e8f0] p-3"
            >
              <div className="flex gap-2">
                <Input
                  placeholder="Thêm việc cần làm (VD: Gửi proposal v1)..."
                  {...taskForm.register("title")}
                />
                <Button type="submit" className="h-9 px-3 text-xs" disabled={createTask.isPending}>
                  Thêm
                </Button>
              </div>
              {taskForm.formState.errors.title && (
                <p className="text-xs text-red-600">{taskForm.formState.errors.title.message}</p>
              )}
              <div className="flex flex-wrap gap-2">
                <select
                  {...taskForm.register("priority")}
                  className="rounded-md border border-[#e2e8f0] bg-white px-2 py-1 text-xs text-[#334155]"
                >
                  <option value="LOW">Ưu tiên: Thấp</option>
                  <option value="MEDIUM">Ưu tiên: Trung bình</option>
                  <option value="HIGH">Ưu tiên: Cao</option>
                </select>
                <input
                  type="date"
                  {...taskForm.register("dueDate")}
                  className="rounded-md border border-[#e2e8f0] bg-white px-2 py-1 text-xs text-[#334155]"
                />
                <select
                  {...taskForm.register("assigneeId")}
                  className="rounded-md border border-[#e2e8f0] bg-white px-2 py-1 text-xs text-[#334155]"
                >
                  <option value="">Giao cho: Tôi</option>
                  {activeMembers.map((m) => (
                    <option key={m.userId} value={m.userId}>
                      {m.fullName}
                    </option>
                  ))}
                </select>
              </div>
            </form>

            {taskLoading ? (
              <p className="text-xs text-[#64748b]">Đang tải tasks...</p>
            ) : tasks.length === 0 ? (
              <p className="text-xs text-[#94a3b8]">Chưa có task nào cho deal này.</p>
            ) : (
              <div className="space-y-2">
                {tasks.map((task) => {
                  const isDone = task.status === "DONE";
                  const nextStatus: TaskStatus = isDone ? "TODO" : "DONE";
                  return (
                    <div
                      key={task.id}
                      className="flex items-start justify-between gap-3 rounded-lg border border-[#e2e8f0] px-3 py-2.5"
                    >
                      <button
                        type="button"
                        onClick={async () => {
                          setDrawerError(null);
                          try {
                            await updateTaskStatus.mutateAsync({
                              taskId: task.id,
                              status: nextStatus,
                              entityType: "OPPORTUNITY",
                              entityId: opp.id,
                            });
                          } catch (err) {
                            setDrawerError(
                              err instanceof ApiError ? err.message : "Không thể cập nhật trạng thái Task"
                            );
                          }
                        }}
                        className="mt-0.5 shrink-0 text-[#64748b] hover:text-[#4f46e5]"
                        aria-label={isDone ? "Đánh dấu chưa xong" : "Đánh dấu hoàn thành"}
                      >
                        {isDone ? (
                          <CheckCircle2 className="h-4 w-4 text-emerald-600" />
                        ) : (
                          <Circle className="h-4 w-4" />
                        )}
                      </button>
                      <div className="min-w-0 flex-1">
                        <p className={cn("text-sm font-medium", isDone && "line-through text-[#94a3b8]")}>
                          {task.title}
                        </p>
                        <div className="mt-1 flex flex-wrap items-center gap-2 text-xs text-[#64748b]">
                          <span>{task.assigneeName}</span>
                          <span>· {task.priority}</span>
                          {task.dueAt && (
                            <span className="inline-flex items-center gap-1">
                              <Calendar className="h-3 w-3" />
                              {new Date(task.dueAt).toLocaleDateString("vi-VN")}
                            </span>
                          )}
                        </div>
                      </div>
                    </div>
                  );
                })}
              </div>
            )}
          </section>

          {/* Activities Timeline Section */}
          <section className="space-y-3">
            <h3 className="text-sm font-semibold text-[#0f172a]">Activities Timeline ({activities.length})</h3>
            <EmailMeetingComposer entityType="OPPORTUNITY" entityId={opp.id} />
            <form
              onSubmit={activityForm.handleSubmit(async (values) => {
                setDrawerError(null);
                try {
                  await createActivity.mutateAsync({
                    entityType: "OPPORTUNITY",
                    entityId: opp.id,
                    activityType: values.activityType,
                    subject: values.subject,
                    description: values.description,
                  });
                  activityForm.reset({ activityType: "NOTE", subject: "", description: "" });
                } catch (err) {
                  setDrawerError(err instanceof ApiError ? err.message : "Không thể lưu Activity");
                }
              })}
              className="space-y-2 rounded-lg border border-[#e2e8f0] p-3"
            >
              <div className="flex gap-2">
                <select
                  {...activityForm.register("activityType")}
                  className="rounded-md border border-[#e2e8f0] bg-white px-2.5 py-1.5 text-xs font-medium text-[#334155]"
                >
                  <option value="NOTE">Note</option>
                  <option value="CALL">Call</option>
                  <option value="MEETING">Meeting</option>
                  <option value="EMAIL">Email</option>
                </select>
                <Input placeholder="Tiêu đề hoạt động..." {...activityForm.register("subject")} />
                <Button type="submit" className="h-9 px-3 text-xs" disabled={createActivity.isPending}>
                  Lưu
                </Button>
              </div>
              {activityForm.formState.errors.subject && (
                <p className="text-xs text-red-600">{activityForm.formState.errors.subject.message}</p>
              )}
              <Input
                placeholder="Ghi chú chi tiết (tùy chọn)..."
                {...activityForm.register("description")}
              />
              {activityForm.formState.errors.description && (
                <p className="text-xs text-red-600">{activityForm.formState.errors.description.message}</p>
              )}
            </form>

            {actLoading ? (
              <p className="text-xs text-[#64748b]">Đang tải timeline...</p>
            ) : activities.length === 0 ? (
              <p className="text-xs text-[#94a3b8]">Chưa có ghi nhận trao đổi nào.</p>
            ) : (
              <div className="space-y-2.5">
                {activities.map((act) => (
                  <div key={act.id} className="rounded-lg border border-[#e2e8f0] p-3">
                    <div className="flex items-center justify-between gap-2">
                      <div className="flex items-center gap-2">
                        <ActivityIcon type={act.activityType} />
                        <span className="text-sm font-medium text-[#0f172a]">{act.subject}</span>
                      </div>
                      <span className="text-[11px] tabular-nums text-[#64748b]">
                        {formatDateTime(act.occurredAt)}
                      </span>
                    </div>
                    {act.description && <p className="mt-1.5 text-xs text-[#475569]">{act.description}</p>}
                    <div className="mt-1.5 flex items-center justify-between gap-2">
                      <p className="text-[11px] text-[#94a3b8]">Ghi nhận bởi {act.createdByName}</p>
                      {act.activityType === "MEETING" && (
                        <a
                          href={`/api/v1/activities/${act.id}/calendar.ics`}
                          download
                          className="inline-flex items-center gap-1 rounded-md border border-slate-200 bg-slate-50 px-2 py-0.5 text-[11px] font-medium text-blue-700 hover:bg-blue-50"
                        >
                          <Calendar className="h-3 w-3" aria-hidden="true" />
                          Tải lịch .ics
                        </a>
                      )}
                    </div>
                  </div>
                ))}
              </div>
            )}
          </section>
        </div>
      </div>
    </div>
  );
}

function CreateOpportunityModal({
  accounts,
  isPending,
  onClose,
  onSubmit,
}: {
  accounts: { id: string; name: string }[];
  isPending: boolean;
  onClose: () => void;
  onSubmit: (values: CreateOpportunityFormValues) => Promise<void>;
}) {
  const [submitError, setSubmitError] = useState<string | null>(null);
  const form = useForm<CreateOpportunityFormValues>({
    resolver: zodResolver(createOpportunitySchema),
    defaultValues: {
      accountId: accounts[0]?.id ?? "",
      title: "",
      estimatedValue: "",
      currency: "USD",
      expectedCloseDate: "",
    },
  });

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4">
      <div className="w-full max-w-md rounded-xl border border-[#e2e8f0] bg-white p-5 shadow-lg">
        <div className="flex items-center justify-between">
          <h2 className="text-base font-semibold text-[#0f172a]">Tạo Opportunity mới</h2>
          <button type="button" onClick={onClose} aria-label="Đóng">
            <X className="h-4 w-4 text-[#64748b]" />
          </button>
        </div>

        <form
          onSubmit={form.handleSubmit(async (values) => {
            setSubmitError(null);
            try {
              await onSubmit(values);
            } catch (err) {
              setSubmitError(err instanceof ApiError ? err.message : "Không thể tạo Opportunity");
            }
          })}
          className="mt-4 space-y-3"
        >
          <div>
            <label htmlFor="opp-account" className="text-xs font-medium text-[#475569]">
              Account *
            </label>
            <select
              id="opp-account"
              {...form.register("accountId")}
              className="mt-1 w-full rounded-lg border border-[#e2e8f0] bg-white px-3 py-2 text-sm"
            >
              <option value="">-- Chọn Account --</option>
              {accounts.map((acc) => (
                <option key={acc.id} value={acc.id}>
                  {acc.name}
                </option>
              ))}
            </select>
            {form.formState.errors.accountId && (
              <p className="mt-1 text-xs text-red-600">{form.formState.errors.accountId.message}</p>
            )}
          </div>

          <div>
            <label htmlFor="opp-title" className="text-xs font-medium text-[#475569]">
              Tên Opportunity *
            </label>
            <Input id="opp-title" placeholder="VD: Hệ thống ERP cho Acme Corp" {...form.register("title")} />
            {form.formState.errors.title && (
              <p className="mt-1 text-xs text-red-600">{form.formState.errors.title.message}</p>
            )}
          </div>

          <div className="grid grid-cols-2 gap-3">
            <div>
              <label htmlFor="opp-value" className="text-xs font-medium text-[#475569]">
                Giá trị ước tính
              </label>
              <Input id="opp-value" type="number" min="0" step="0.01" placeholder="50000" {...form.register("estimatedValue")} />
            </div>
            <div>
              <label htmlFor="opp-currency" className="text-xs font-medium text-[#475569]">
                Tiền tệ
              </label>
              <Input id="opp-currency" maxLength={3} {...form.register("currency")} />
              {form.formState.errors.currency && (
                <p className="mt-1 text-xs text-red-600">{form.formState.errors.currency.message}</p>
              )}
            </div>
          </div>

          <div>
            <label htmlFor="opp-date" className="text-xs font-medium text-[#475569]">
              Ngày dự kiến chốt
            </label>
            <Input id="opp-date" type="date" {...form.register("expectedCloseDate")} />
          </div>

          {submitError && <p className="text-xs text-red-600">{submitError}</p>}

          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="secondary" onClick={onClose}>
              Hủy
            </Button>
            <Button type="submit" disabled={isPending}>
              {isPending ? "Đang tạo..." : "Tạo Opportunity"}
            </Button>
          </div>
        </form>
      </div>
    </div>
  );
}

function RequirementBriefSection({
  opportunityId,
  isClosedWon,
}: {
  opportunityId: string;
  isClosedWon: boolean;
}) {
  const router = useRouter();
  const { data: brief, isLoading } = useRequirementBrief(opportunityId);
  const upsertBrief = useUpsertRequirementBrief();
  const [editing, setEditing] = useState(false);
  const [briefError, setBriefError] = useState<string | null>(null);

  const form = useForm<UpsertBriefFormValues>({
    resolver: zodResolver(upsertBriefFormSchema),
    values: {
      projectType: brief?.projectType ?? "WEB",
      summary: brief?.summary ?? "",
      scopeDescription: brief?.scopeDescription ?? "",
      proposedTechStack: brief?.proposedTechStack ?? "",
      targetTimeline: brief?.targetTimeline ?? "",
      budgetMin: brief?.budgetMin !== null && brief?.budgetMin !== undefined ? String(brief.budgetMin) : "",
      budgetMax: brief?.budgetMax !== null && brief?.budgetMax !== undefined ? String(brief.budgetMax) : "",
      currency: brief?.currency ?? "USD",
      presalesNotes: brief?.presalesNotes ?? "",
    },
  });

  return (
    <section className="space-y-2.5 rounded-xl border border-[#e2e8f0] p-3.5">
      <div className="flex items-center justify-between gap-2">
        <h3 className="text-sm font-semibold text-[#0f172a]">Requirement Brief (IT Outsourcing)</h3>
        <div className="flex items-center gap-2">
          {isClosedWon && brief?.summary && (
            <Button
              type="button"
              variant="secondary"
              className="h-7 px-2.5 text-xs"
              onClick={() => router.push("/handovers")}
            >
              Mở Handovers
            </Button>
          )}
          <Button
            type="button"
            variant="ghost"
            className="h-7 px-2.5 text-xs"
            onClick={() => {
              setBriefError(null);
              setEditing((prev) => !prev);
            }}
          >
            {editing ? "Đóng" : brief ? "Chỉnh sửa" : "Tạo Brief"}
          </Button>
        </div>
      </div>

      {isLoading ? (
        <p className="text-xs text-[#64748b]">Đang tải Requirement Brief...</p>
      ) : !editing ? (
        brief ? (
          <div className="space-y-1.5 text-xs text-[#334155]">
            <p>
              <span className="font-medium">Loại dự án:</span> {brief.projectType} ·{" "}
              <span className="font-medium">Ngân sách:</span>{" "}
              <span className="tabular-nums">
                {brief.budgetMin !== null ? formatMoney(brief.budgetMin, brief.currency) : "—"} –{" "}
                {brief.budgetMax !== null ? formatMoney(brief.budgetMax, brief.currency) : "—"}
              </span>
            </p>
            <p>
              <span className="font-medium">Tóm tắt:</span> {brief.summary ?? "—"}
            </p>
            {brief.proposedTechStack && (
              <p>
                <span className="font-medium">Tech stack:</span> {brief.proposedTechStack}
              </p>
            )}
            <AttachmentSection
              entityType="REQUIREMENT_BRIEF"
              entityId={brief.id}
              title="Tài liệu Brief"
              compact
            />
          </div>
        ) : (
          <p className="text-xs text-[#94a3b8]">Chưa có Requirement Brief. Presales/Sales có thể tạo ngay.</p>
        )
      ) : (
        <form
          onSubmit={form.handleSubmit(async (values) => {
            setBriefError(null);
            try {
              await upsertBrief.mutateAsync({ opportunityId, values });
              setEditing(false);
            } catch (err) {
              setBriefError(err instanceof ApiError ? err.message : "Không thể lưu Requirement Brief");
            }
          })}
          className="space-y-2.5 pt-1"
        >
          <div className="grid grid-cols-2 gap-2">
            <select
              {...form.register("projectType")}
              className="rounded-md border border-[#e2e8f0] bg-white px-2.5 py-1.5 text-xs"
            >
              <option value="WEB">WEB</option>
              <option value="MOBILE">MOBILE</option>
              <option value="CLOUD">CLOUD</option>
              <option value="DATA">DATA</option>
              <option value="AI">AI</option>
              <option value="DEDICATED_TEAM">DEDICATED_TEAM</option>
              <option value="OTHER">OTHER</option>
            </select>
            <Input placeholder="Timeline (VD: 3 tháng)" {...form.register("targetTimeline")} />
          </div>

          <Input placeholder="Tóm tắt yêu cầu (bắt buộc để Handover) *" {...form.register("summary")} />
          {form.formState.errors.summary && (
            <p className="text-xs text-red-600">{form.formState.errors.summary.message}</p>
          )}

          <Input placeholder="Tech stack đề xuất (VD: Next.js, Java 21...)" {...form.register("proposedTechStack")} />

          <div className="grid grid-cols-3 gap-2">
            <Input type="number" min="0" step="0.01" placeholder="Budget Min" {...form.register("budgetMin")} />
            <Input type="number" min="0" step="0.01" placeholder="Budget Max" {...form.register("budgetMax")} />
            <Input maxLength={3} placeholder="USD" {...form.register("currency")} />
          </div>

          {briefError && <p className="text-xs text-red-600">{briefError}</p>}

          <div className="flex justify-end gap-2">
            <Button type="submit" className="h-8 px-3 text-xs" disabled={upsertBrief.isPending}>
              {upsertBrief.isPending ? "Đang lưu..." : "Lưu Brief"}
            </Button>
          </div>
        </form>
      )}
    </section>
  );
}

function CommercialSection({
  opportunityId,
  canManageTeam,
}: {
  opportunityId: string;
  canManageTeam: boolean;
}) {
  const { data: estimations = [] } = useEstimations(opportunityId);
  const { data: quotations = [] } = useQuotations(opportunityId);
  const createEstimation = useCreateEstimation();
  const createQuotation = useCreateQuotation();
  const transitionQuotation = useTransitionQuotation();

  const [showEstForm, setShowEstForm] = useState(false);
  const [roleName, setRoleName] = useState("Backend Java");
  const [manDays, setManDays] = useState("20");
  const [unitRate, setUnitRate] = useState("450");
  const [commError, setCommError] = useState<string | null>(null);

  return (
    <section className="space-y-3 rounded-xl border border-[#e2e8f0] p-3.5">
      <div className="flex items-center justify-between gap-2">
        <h3 className="text-sm font-semibold text-[#0f172a]">
          Estimation ({estimations.length}) & Quotations ({quotations.length})
        </h3>
        <Button
          type="button"
          variant="ghost"
          className="h-7 px-2.5 text-xs"
          onClick={() => {
            setCommError(null);
            setShowEstForm((prev) => !prev);
          }}
        >
          {showEstForm ? "Đóng" : "+ Estimation"}
        </Button>
      </div>

      {commError && <p className="text-xs text-red-600">{commError}</p>}

      {showEstForm && (
        <form
          onSubmit={async (e) => {
            e.preventDefault();
            setCommError(null);
            try {
              await createEstimation.mutateAsync({
                opportunityId,
                title: `Ước lượng ${roleName}`,
                items: [
                  {
                    roleName,
                    seniority: "SENIOR",
                    manDays: Number(manDays) || 1,
                    unitRate: Number(unitRate) || 0,
                  },
                ],
              });
              setShowEstForm(false);
            } catch (err) {
              setCommError(err instanceof ApiError ? err.message : "Không thể tạo Estimation");
            }
          }}
          className="grid grid-cols-3 gap-2 rounded-lg border border-[#e2e8f0] bg-[#f8fafc] p-2.5"
        >
          <Input placeholder="Vị trí (BE/FE/QC)" value={roleName} onChange={(e) => setRoleName(e.target.value)} />
          <Input type="number" min="0.5" step="0.5" placeholder="Man-days" value={manDays} onChange={(e) => setManDays(e.target.value)} />
          <Input type="number" min="0" step="1" placeholder="Đơn giá/ngày" value={unitRate} onChange={(e) => setUnitRate(e.target.value)} />
          <div className="col-span-3 flex justify-end">
            <Button type="submit" className="h-8 px-3 text-xs" disabled={createEstimation.isPending}>
              Lưu Estimation
            </Button>
          </div>
        </form>
      )}

      {estimations.length > 0 && (
        <div className="space-y-1.5">
          {estimations.slice(0, 2).map((est) => (
            <div
              key={est.id}
              className="flex items-center justify-between gap-2 rounded-lg border border-[#e2e8f0] px-2.5 py-2 text-xs"
            >
              <div>
                <p className="font-medium text-[#0f172a]">{est.title}</p>
                <p className="tabular-nums text-[#64748b]">
                  {est.totalManDays} man-days · {formatMoney(est.totalCost, est.currency)}
                </p>
              </div>
              <Button
                type="button"
                variant="secondary"
                className="h-7 px-2.5 text-xs"
                disabled={createQuotation.isPending}
                onClick={async () => {
                  setCommError(null);
                  try {
                    await createQuotation.mutateAsync({
                      opportunityId,
                      estimationId: est.id,
                      title: `Báo giá từ ${est.title}`,
                      currency: est.currency,
                    });
                  } catch (err) {
                    setCommError(err instanceof ApiError ? err.message : "Không thể tạo Quotation");
                  }
                }}
              >
                Tạo Báo giá
              </Button>
            </div>
          ))}
        </div>
      )}

      {quotations.length > 0 && (
        <div className="space-y-1.5">
          {quotations.map((q) => (
            <div
              key={q.id}
              className="rounded-lg border border-[#e2e8f0] px-2.5 py-2 text-xs"
            >
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div>
                  <p className="font-medium text-[#0f172a]">
                    v{q.versionNumber} · {q.title}
                  </p>
                  <p className="tabular-nums text-[#64748b]">
                    {formatMoney(q.totalAmount, q.currency)} · {q.status}
                  </p>
                </div>
                <div className="flex items-center gap-1.5">
                  {q.status === "DRAFT" && (
                    <Button
                      type="button"
                      variant="secondary"
                      className="h-7 px-2 text-[11px]"
                      onClick={() =>
                        transitionQuotation.mutate({
                          quotationId: q.id,
                          opportunityId,
                          status: "SENT",
                        })
                      }
                    >
                      Gửi khách
                    </Button>
                  )}
                  {q.status === "SENT" && canManageTeam && (
                    <Button
                      type="button"
                      className="h-7 px-2 text-[11px]"
                      onClick={() =>
                        transitionQuotation.mutate({
                          quotationId: q.id,
                          opportunityId,
                          status: "APPROVED",
                        })
                      }
                    >
                      Duyệt
                    </Button>
                  )}
                </div>
              </div>
              <AttachmentSection
                entityType="QUOTATION"
                entityId={q.id}
                title="File báo giá"
                compact
              />
            </div>
          ))}
        </div>
      )}
    </section>
  );
}
