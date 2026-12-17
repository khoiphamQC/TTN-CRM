"use client";

import { useEffect, useMemo, useState } from "react";
import { useRouter } from "next/navigation";
import { CheckCircle2, Circle, FileText, Plus, X } from "lucide-react";
import { useCurrentUser, useLogout } from "@/features/auth/use-auth";
import { useOpportunities } from "@/features/sales/use-sales";
import {
  type Contract,
  type ContractStatus,
  type MilestoneStatus,
} from "@/features/commercial/schemas";
import {
  useContracts,
  useCreateContract,
  useQuotations,
  useUpdateContractStatus,
  useUpdateMilestoneStatus,
} from "@/features/commercial/use-commercial";
import { AppShell } from "@/components/layout/app-shell";
import { AttachmentSection } from "@/components/attachments/attachment-section";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { ApiError } from "@/lib/api-client";

function formatMoney(value: number, currency = "USD") {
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

const contractTone: Record<ContractStatus, "neutral" | "brand" | "success" | "danger"> = {
  DRAFT: "neutral",
  ACTIVE: "brand",
  COMPLETED: "success",
  TERMINATED: "danger",
};

const milestoneTone: Record<MilestoneStatus, "neutral" | "warning" | "success"> = {
  PLANNED: "neutral",
  INVOICED: "warning",
  PAID: "success",
};

export default function ContractsPage() {
  const router = useRouter();
  const { data: session, isLoading: sessionLoading, isError: sessionError } = useCurrentUser();
  const logout = useLogout();

  const [selectedId, setSelectedId] = useState<string | null>(null);
  const [showCreateModal, setShowCreateModal] = useState(false);
  const [feedbackError, setFeedbackError] = useState<string | null>(null);

  useEffect(() => {
    if (!sessionLoading && (sessionError || !session)) {
      router.replace("/login");
    }
  }, [sessionLoading, sessionError, session, router]);

  const isAuth = Boolean(session);
  const role = session?.role ?? "";
  const canCreate = role === "ORG_ADMIN" || role === "SALES_MANAGER" || role === "SALES_REP";
  const canManageStatus = role === "ORG_ADMIN" || role === "SALES_MANAGER";

  const { data: contracts = [], isLoading, isError } = useContracts(isAuth);
  const { data: opportunities = [] } = useOpportunities("", isAuth && canCreate);

  const wonOpportunities = useMemo(() => {
    const existingOppIds = new Set(contracts.map((c) => c.opportunityId));
    return opportunities.filter((o) => o.closedWon && !existingOppIds.has(o.id));
  }, [opportunities, contracts]);

  const selected: Contract | null = useMemo(
    () => contracts.find((c) => c.id === selectedId) ?? contracts[0] ?? null,
    [contracts, selectedId]
  );

  const updateStatus = useUpdateContractStatus();
  const updateMilestone = useUpdateMilestoneStatus();

  if (sessionLoading || !session) {
    return (
      <div className="flex min-h-screen items-center justify-center bg-slate-50 text-sm text-slate-500">
        Đang kiểm tra phiên đăng nhập...
      </div>
    );
  }

  return (
    <AppShell
      session={session}
      pageTitle="Contracts & Milestones"
      isLoggingOut={logout.isPending}
      onLogout={async () => {
        await logout.mutateAsync();
        router.replace("/login");
      }}
    >
      <div className="space-y-5">
        <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
          <div>
            <h1 className="text-lg font-semibold text-slate-900">Contracts & Payment Milestones</h1>
            <p className="text-sm text-slate-500">
              Quản lý hợp đồng ký kết từ Opportunity Closed Won và tiến độ thanh toán theo đợt.
            </p>
          </div>
          {canCreate && (
            <Button onClick={() => setShowCreateModal(true)}>
              <Plus className="h-4 w-4" />
              Tạo Contract
            </Button>
          )}
        </div>

        {feedbackError && (
          <div className="flex items-center justify-between rounded-lg border border-rose-200 bg-rose-50 px-3.5 py-2.5 text-sm text-rose-700">
            <span>{feedbackError}</span>
            <button type="button" onClick={() => setFeedbackError(null)} aria-label="Đóng thông báo">
              <X className="h-4 w-4" />
            </button>
          </div>
        )}

        {isLoading ? (
          <div className="rounded-xl border border-slate-200 bg-white p-8 text-center text-sm text-slate-500">
            Đang tải danh sách hợp đồng...
          </div>
        ) : isError ? (
          <div className="rounded-xl border border-rose-200 bg-rose-50 p-6 text-sm text-rose-700">
            Không thể tải danh sách Contract.
          </div>
        ) : contracts.length === 0 ? (
          <div className="rounded-xl border border-dashed border-slate-300 bg-white p-10 text-center">
            <FileText className="mx-auto h-8 w-8 text-slate-400" />
            <p className="mt-2 text-sm font-medium text-slate-800">Chưa có Contract nào</p>
            <p className="mt-1 text-xs text-slate-500">
              Opportunity cần đạt trạng thái Closed Won trước khi lập hợp đồng.
            </p>
          </div>
        ) : (
          <div className="grid gap-5 lg:grid-cols-12">
            <div className="space-y-2.5 lg:col-span-5">
              {contracts.map((c) => (
                <button
                  key={c.id}
                  type="button"
                  onClick={() => setSelectedId(c.id)}
                  className={`w-full rounded-xl border bg-white p-4 text-left transition-colors ${
                    selected?.id === c.id
                      ? "border-blue-600 ring-1 ring-blue-600"
                      : "border-slate-200 hover:border-slate-300"
                  }`}
                >
                  <div className="flex items-start justify-between gap-2">
                    <div>
                      <p className="text-xs font-mono text-slate-500">{c.contractNumber}</p>
                      <p className="text-sm font-semibold text-slate-900">{c.title}</p>
                    </div>
                    <Badge tone={contractTone[c.status]}>{c.status}</Badge>
                  </div>
                  <p className="mt-1 text-xs text-slate-500">{c.accountName}</p>
                  <div className="mt-2 flex items-center justify-between text-xs">
                    <span className="font-semibold tabular-nums text-slate-900">
                      {formatMoney(c.contractValue, c.currency)}
                    </span>
                    <span className="text-slate-500 tabular-nums">
                      {c.milestones.filter((m) => m.status === "PAID").length}/{c.milestones.length} đợt đã thu
                    </span>
                  </div>
                </button>
              ))}
            </div>

            {selected && (
              <div className="rounded-xl border border-slate-200 bg-white p-5 lg:col-span-7">
                <div className="flex flex-wrap items-start justify-between gap-3 border-b border-slate-200 pb-4">
                  <div>
                    <p className="text-xs font-mono text-slate-500">{selected.contractNumber}</p>
                    <div className="mt-0.5 flex items-center gap-2">
                      <h2 className="text-base font-semibold text-slate-900">{selected.title}</h2>
                      <Badge tone={contractTone[selected.status]}>{selected.status}</Badge>
                    </div>
                    <p className="mt-1 text-xs text-slate-500">
                      {selected.accountName} · Giá trị:{" "}
                      <span className="font-semibold tabular-nums text-slate-900">
                        {formatMoney(selected.contractValue, selected.currency)}
                      </span>
                    </p>
                  </div>

                  {canManageStatus && selected.status !== "COMPLETED" && selected.status !== "TERMINATED" && (
                    <div className="flex flex-wrap gap-2">
                      {selected.status === "DRAFT" && (
                        <Button
                          disabled={updateStatus.isPending}
                          onClick={async () => {
                            setFeedbackError(null);
                            try {
                              await updateStatus.mutateAsync({ contractId: selected.id, status: "ACTIVE" });
                            } catch (err) {
                              setFeedbackError(err instanceof ApiError ? err.message : "Không thể kích hoạt hợp đồng");
                            }
                          }}
                        >
                          Kích hoạt (Active)
                        </Button>
                      )}
                      {selected.status === "ACTIVE" && (
                        <Button
                          disabled={updateStatus.isPending}
                          onClick={async () => {
                            setFeedbackError(null);
                            try {
                              await updateStatus.mutateAsync({ contractId: selected.id, status: "COMPLETED" });
                            } catch (err) {
                              setFeedbackError(err instanceof ApiError ? err.message : "Không thể hoàn tất hợp đồng");
                            }
                          }}
                        >
                          Hoàn tất (Complete)
                        </Button>
                      )}
                    </div>
                  )}
                </div>

                <div className="mt-4 space-y-3">
                  <h3 className="text-sm font-semibold text-slate-900">
                    Lịch thanh toán (Milestones)
                  </h3>
                  {selected.milestones.length === 0 ? (
                    <p className="text-xs text-slate-500">Chưa khai báo đợt thanh toán nào.</p>
                  ) : (
                    <div className="space-y-2">
                      {selected.milestones.map((m) => {
                        const nextStatus: MilestoneStatus =
                          m.status === "PLANNED" ? "INVOICED" : m.status === "INVOICED" ? "PAID" : "PAID";
                        return (
                          <div
                            key={m.id}
                            className="flex items-center justify-between gap-3 rounded-lg border border-slate-200 px-3.5 py-2.5"
                          >
                            <div className="flex items-center gap-2.5">
                              {m.status === "PAID" ? (
                                <CheckCircle2 className="h-4 w-4 shrink-0 text-emerald-600" />
                              ) : (
                                <Circle className="h-4 w-4 shrink-0 text-slate-400" />
                              )}
                              <div>
                                <p className="text-sm font-medium text-slate-900">{m.title}</p>
                                <p className="text-xs tabular-nums text-slate-500">
                                  {formatMoney(m.amount, selected.currency)}
                                  {m.dueDate ? ` · Hạn ${m.dueDate}` : ""}
                                </p>
                              </div>
                            </div>

                            <div className="flex items-center gap-2">
                              <Badge tone={milestoneTone[m.status]}>{m.status}</Badge>
                              {canCreate && m.status !== "PAID" && (
                                <Button
                                  variant="secondary"
                                  className="h-7 px-2.5 text-xs"
                                  disabled={updateMilestone.isPending}
                                  onClick={async () => {
                                    setFeedbackError(null);
                                    try {
                                      await updateMilestone.mutateAsync({
                                        contractId: selected.id,
                                        milestoneId: m.id,
                                        status: nextStatus,
                                      });
                                    } catch (err) {
                                      setFeedbackError(
                                        err instanceof ApiError ? err.message : "Không thể cập nhật milestone"
                                      );
                                    }
                                  }}
                                >
                                  {m.status === "PLANNED" ? "Xuất hóa đơn" : "Xác nhận đã thu"}
                                </Button>
                              )}
                            </div>
                          </div>
                        );
                      })}
                    </div>
                  )}
                </div>

                <div className="mt-4">
                  <AttachmentSection
                    entityType="CONTRACT"
                    entityId={selected.id}
                    title="Tài liệu hợp đồng (PDF / Scan ký kết)"
                  />
                </div>
              </div>
            )}
          </div>
        )}
      </div>

      {showCreateModal && (
        <CreateContractModal
          wonOpportunities={wonOpportunities}
          onClose={() => setShowCreateModal(false)}
        />
      )}
    </AppShell>
  );
}

function CreateContractModal({
  wonOpportunities,
  onClose,
}: {
  wonOpportunities: { id: string; title: string; accountName: string; estimatedValue: number | null }[];
  onClose: () => void;
}) {
  const [opportunityId, setOpportunityId] = useState(wonOpportunities[0]?.id ?? "");
  const [quotationId, setQuotationId] = useState("");
  const [contractNumber, setContractNumber] = useState(`HD-${new Date().getFullYear()}-001`);
  const [title, setTitle] = useState("");
  const [contractValue, setContractValue] = useState(
    wonOpportunities[0]?.estimatedValue ? String(wonOpportunities[0].estimatedValue) : "0"
  );
  const [milestoneTitle, setMilestoneTitle] = useState("Đợt 1 - Tạm ứng 50%");
  const [milestoneAmount, setMilestoneAmount] = useState("");
  const [error, setError] = useState<string | null>(null);

  const { data: quotations = [] } = useQuotations(opportunityId || null);
  const eligibleQuotations = quotations.filter((q) => q.status === "APPROVED" || q.status === "SENT");
  const createContract = useCreateContract();

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    try {
      const valueNum = Number(contractValue) || 0;
      const msAmt = milestoneAmount.trim() !== "" ? Number(milestoneAmount) : null;
      await createContract.mutateAsync({
        opportunityId,
        quotationId: quotationId || null,
        contractNumber,
        title,
        contractValue: valueNum,
        milestones:
          msAmt !== null && milestoneTitle.trim()
            ? [{ title: milestoneTitle.trim(), amount: msAmt }]
            : [],
      });
      onClose();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Không thể tạo Contract");
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4">
      <div className="w-full max-w-md rounded-xl border border-slate-200 bg-white p-5 shadow-lg">
        <div className="flex items-center justify-between">
          <h2 className="text-base font-semibold text-slate-900">Tạo Contract mới</h2>
          <button type="button" onClick={onClose} aria-label="Đóng">
            <X className="h-4 w-4 text-slate-500" />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="mt-4 space-y-3">
          <div>
            <label className="text-xs font-medium text-slate-600">Opportunity (Closed Won) *</label>
            <select
              value={opportunityId}
              onChange={(e) => setOpportunityId(e.target.value)}
              className="mt-1 w-full rounded-lg border border-slate-200 bg-white px-3 py-2 text-sm"
            >
              <option value="">-- Chọn Opportunity --</option>
              {wonOpportunities.map((o) => (
                <option key={o.id} value={o.id}>
                  {o.title} ({o.accountName})
                </option>
              ))}
            </select>
          </div>

          {eligibleQuotations.length > 0 && (
            <div>
              <label className="text-xs font-medium text-slate-600">Liên kết Quotation (tùy chọn)</label>
              <select
                value={quotationId}
                onChange={(e) => {
                  setQuotationId(e.target.value);
                  const found = eligibleQuotations.find((q) => q.id === e.target.value);
                  if (found) setContractValue(String(found.totalAmount));
                }}
                className="mt-1 w-full rounded-lg border border-slate-200 bg-white px-3 py-2 text-sm"
              >
                <option value="">-- Không liên kết --</option>
                {eligibleQuotations.map((q) => (
                  <option key={q.id} value={q.id}>
                    v{q.versionNumber} · {q.title} ({formatMoney(q.totalAmount, q.currency)})
                  </option>
                ))}
              </select>
            </div>
          )}

          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="text-xs font-medium text-slate-600">Số hợp đồng *</label>
              <Input value={contractNumber} onChange={(e) => setContractNumber(e.target.value)} required />
            </div>
            <div>
              <label className="text-xs font-medium text-slate-600">Giá trị hợp đồng *</label>
              <Input
                type="number"
                min="0"
                step="0.01"
                value={contractValue}
                onChange={(e) => setContractValue(e.target.value)}
                required
              />
            </div>
          </div>

          <div>
            <label className="text-xs font-medium text-slate-600">Tên hợp đồng *</label>
            <Input
              placeholder="VD: Hợp đồng phát triển ERP Portal"
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              required
            />
          </div>

          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="text-xs font-medium text-slate-600">Milestone 1 (tùy chọn)</label>
              <Input value={milestoneTitle} onChange={(e) => setMilestoneTitle(e.target.value)} />
            </div>
            <div>
              <label className="text-xs font-medium text-slate-600">Số tiền Milestone 1</label>
              <Input
                type="number"
                min="0"
                step="0.01"
                placeholder="25000"
                value={milestoneAmount}
                onChange={(e) => setMilestoneAmount(e.target.value)}
              />
            </div>
          </div>

          {error && <p className="text-xs text-rose-600">{error}</p>}

          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="secondary" onClick={onClose}>
              Hủy
            </Button>
            <Button type="submit" disabled={createContract.isPending}>
              {createContract.isPending ? "Đang tạo..." : "Tạo Contract"}
            </Button>
          </div>
        </form>
      </div>
    </div>
  );
}
