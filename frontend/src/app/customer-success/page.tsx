"use client";

import Link from "next/link";
import { useEffect, useMemo, useState } from "react";
import { useRouter } from "next/navigation";
import {
  AlertTriangle,
  CalendarClock,
  CheckCircle2,
  HeartHandshake,
  Sparkles,
  TrendingUp,
} from "lucide-react";
import { useCurrentUser, useLogout } from "@/features/auth/use-auth";
import {
  useCreateUpsellOpportunity,
  useCustomerSuccessOverview,
  useUpdateCustomerHealth,
} from "@/features/success/use-customer-success";
import type { CustomerSuccessItem } from "@/features/success/schemas";
import { AppShell } from "@/components/layout/app-shell";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Skeleton } from "@/components/ui/skeleton";
import { cn } from "@/lib/utils";

type FilterMode = "ALL" | "EXPIRING" | "AT_RISK" | "RENEWED";

function formatCurrency(value: number, currency = "USD") {
  return new Intl.NumberFormat("en-US", {
    style: "currency",
    currency,
    maximumFractionDigits: 0,
  }).format(value);
}

function healthBadgeTone(status: CustomerSuccessItem["healthStatus"]) {
  if (status === "HEALTHY") return "success" as const;
  if (status === "AT_RISK") return "warning" as const;
  return "danger" as const;
}

function renewalLabel(status: CustomerSuccessItem["renewalStatus"]) {
  switch (status) {
    case "MONITORING":
      return "Đang theo dõi";
    case "RENEWAL_PROPOSED":
      return "Đã đề xuất gia hạn";
    case "RENEWED":
      return "Đã gia hạn";
    case "CHURNED":
      return "Ngưng hợp tác";
  }
}

export default function CustomerSuccessPage() {
  const router = useRouter();
  const [filter, setFilter] = useState<FilterMode>("ALL");
  const [editingItem, setEditingItem] = useState<CustomerSuccessItem | null>(null);
  const [upsellItem, setUpsellItem] = useState<CustomerSuccessItem | null>(null);

  const [scoreInput, setScoreInput] = useState("85");
  const [renewalStatusInput, setRenewalStatusInput] =
    useState<CustomerSuccessItem["renewalStatus"]>("MONITORING");
  const [renewalDateInput, setRenewalDateInput] = useState("");
  const [notesInput, setNotesInput] = useState("");

  const [upsellTitle, setUpsellTitle] = useState("");
  const [upsellValue, setUpsellValue] = useState("");
  const [upsellCloseDate, setUpsellCloseDate] = useState("");
  const [actionError, setActionError] = useState<string | null>(null);

  const { data: session, isLoading: authLoading, isError: authError } = useCurrentUser();
  const logout = useLogout();
  const { data, isLoading } = useCustomerSuccessOverview(Boolean(session));
  const updateHealth = useUpdateCustomerHealth();
  const createUpsell = useCreateUpsellOpportunity();

  useEffect(() => {
    if (!authLoading && (authError || !session)) {
      router.replace("/login");
    }
  }, [authLoading, authError, session, router]);

  const filteredItems = useMemo(() => {
    const items = data?.items ?? [];
    if (filter === "EXPIRING") return items.filter((i) => i.renewalAlert);
    if (filter === "AT_RISK")
      return items.filter((i) => i.healthStatus === "AT_RISK" || i.healthStatus === "CRITICAL");
    if (filter === "RENEWED") return items.filter((i) => i.renewalStatus === "RENEWED");
    return items;
  }, [data, filter]);

  const openHealthModal = (item: CustomerSuccessItem) => {
    setActionError(null);
    setEditingItem(item);
    setScoreInput(String(item.healthScore));
    setRenewalStatusInput(item.renewalStatus);
    setRenewalDateInput(item.renewalTargetDate ?? "");
    setNotesInput(item.notes ?? "");
  };

  const openUpsellModal = (item: CustomerSuccessItem) => {
    setActionError(null);
    setUpsellItem(item);
    setUpsellTitle(`Mở rộng / Gia hạn: ${item.contractTitle}`);
    setUpsellValue(String(Math.round(item.contractValue)));
    setUpsellCloseDate(item.renewalTargetDate ?? "");
  };

  const handleSaveHealth = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!editingItem) return;
    setActionError(null);
    const parsedScore = Number(scoreInput);
    if (Number.isNaN(parsedScore) || parsedScore < 0 || parsedScore > 100) {
      setActionError("Health Score phải nằm trong khoảng 0 đến 100.");
      return;
    }
    try {
      await updateHealth.mutateAsync({
        contractId: editingItem.contractId,
        payload: {
          healthScore: Math.round(parsedScore),
          renewalStatus: renewalStatusInput,
          renewalTargetDate: renewalDateInput || undefined,
          notes: notesInput || undefined,
        },
      });
      setEditingItem(null);
    } catch (err) {
      setActionError(err instanceof Error ? err.message : "Không thể cập nhật Health Score");
    }
  };

  const handleCreateUpsell = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!upsellItem) return;
    setActionError(null);
    const val = Number(upsellValue);
    if (!upsellTitle.trim() || Number.isNaN(val) || val < 0) {
      setActionError("Vui lòng nhập tên Upsell và giá trị hợp lệ.");
      return;
    }
    try {
      await createUpsell.mutateAsync({
        contractId: upsellItem.contractId,
        payload: {
          title: upsellTitle.trim(),
          estimatedValue: val,
          expectedCloseDate: upsellCloseDate || undefined,
        },
      });
      setUpsellItem(null);
    } catch (err) {
      setActionError(err instanceof Error ? err.message : "Không thể tạo Upsell Opportunity");
    }
  };

  if (authLoading || !session) {
    return (
      <div className="flex min-h-screen bg-slate-50 p-6">
        <Skeleton className="h-64 w-full rounded-xl" />
      </div>
    );
  }

  const summary = data?.summary;
  const canUpdateHealth = ["ORG_ADMIN", "SALES_MANAGER", "SALES_REP", "DELIVERY"].includes(
    session.role
  );
  const canCreateUpsell = ["ORG_ADMIN", "SALES_MANAGER", "SALES_REP"].includes(session.role);

  return (
    <AppShell
      session={session}
      pageTitle="Customer Success & Renewal"
      onLogout={() => logout.mutate()}
      isLoggingOut={logout.isPending}
    >
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-xl font-bold tracking-tight text-slate-900">
            Customer Success, Renewal &amp; Upselling
          </h1>
          <p className="mt-1 text-sm text-slate-600">
            Theo dõi sức khỏe tài khoản sau bàn giao, cảnh báo hợp đồng sắp hết hạn và tạo cơ hội Upsell.
          </p>
        </div>

        <div className="inline-flex flex-wrap gap-1 rounded-lg border border-slate-200 bg-white p-1">
          {(
            [
              ["ALL", "Tất cả"],
              ["EXPIRING", "Sắp hết hạn (≤30d)"],
              ["AT_RISK", "At Risk / Critical"],
              ["RENEWED", "Đã gia hạn"],
            ] as const
          ).map(([key, label]) => (
            <button
              key={key}
              type="button"
              onClick={() => setFilter(key)}
              className={cn(
                "rounded-md px-3 py-1.5 text-xs font-medium transition-colors",
                filter === key
                  ? "bg-slate-900 text-white"
                  : "text-slate-600 hover:bg-slate-100 hover:text-slate-900"
              )}
            >
              {label}
            </button>
          ))}
        </div>
      </div>

      {/* KPI Summary Strip */}
      <section className="mt-6 grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <div className="rounded-xl border border-slate-200 bg-white p-4">
          <div className="flex items-center justify-between text-slate-500">
            <span className="text-xs font-medium">Hợp đồng đang theo dõi</span>
            <HeartHandshake className="h-4 w-4 text-blue-600" aria-hidden="true" />
          </div>
          <p className="mt-2 text-2xl font-bold tabular-nums text-slate-900">
            {isLoading ? "..." : summary?.totalTracked ?? 0}
          </p>
          <p className="mt-1 text-xs text-slate-500">
            {summary?.healthyCount ?? 0} tài khoản Healthy
          </p>
        </div>

        <div className="rounded-xl border border-slate-200 bg-white p-4">
          <div className="flex items-center justify-between text-slate-500">
            <span className="text-xs font-medium">Sắp đến hạn gia hạn</span>
            <CalendarClock className="h-4 w-4 text-amber-600" aria-hidden="true" />
          </div>
          <p className="mt-2 text-2xl font-bold tabular-nums text-slate-900">
            {isLoading ? "..." : summary?.expiringSoonCount ?? 0}
          </p>
          <p className="mt-1 text-xs text-slate-500">Trong vòng 30 ngày tới</p>
        </div>

        <div className="rounded-xl border border-slate-200 bg-white p-4">
          <div className="flex items-center justify-between text-slate-500">
            <span className="text-xs font-medium">Cần chú ý (At Risk / Critical)</span>
            <AlertTriangle className="h-4 w-4 text-rose-600" aria-hidden="true" />
          </div>
          <p className="mt-2 text-2xl font-bold tabular-nums text-slate-900">
            {isLoading ? "..." : (summary?.atRiskCount ?? 0) + (summary?.criticalCount ?? 0)}
          </p>
          <p className="mt-1 text-xs text-slate-500">
            {summary?.atRiskCount ?? 0} At Risk · {summary?.criticalCount ?? 0} Critical
          </p>
        </div>

        <div className="rounded-xl border border-slate-200 bg-white p-4">
          <div className="flex items-center justify-between text-slate-500">
            <span className="text-xs font-medium">Đã gia hạn (Renewed)</span>
            <CheckCircle2 className="h-4 w-4 text-emerald-600" aria-hidden="true" />
          </div>
          <p className="mt-2 text-2xl font-bold tabular-nums text-slate-900">
            {isLoading ? "..." : summary?.renewedCount ?? 0}
          </p>
          <p className="mt-1 text-xs text-slate-500">Tái ký hợp đồng thành công</p>
        </div>
      </section>

      {/* Tracked Contracts List */}
      <section className="mt-6 rounded-xl border border-slate-200 bg-white p-5">
        {isLoading ? (
          <Skeleton className="h-48 w-full" />
        ) : filteredItems.length === 0 ? (
          <div className="rounded-lg border border-dashed border-slate-200 p-8 text-center text-sm text-slate-500">
            Chưa có hợp đồng nào khớp bộ lọc. Tạo Contract ở trang{" "}
            <Link href="/contracts" className="font-medium text-blue-600 hover:underline">
              Contracts
            </Link>{" "}
            để bắt đầu theo dõi Customer Success.
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full min-w-[820px] border-collapse text-left text-sm">
              <thead>
                <tr className="border-b border-slate-200 text-xs font-semibold uppercase tracking-wide text-slate-500">
                  <th className="py-2.5 pr-4">Hợp đồng &amp; Khách hàng</th>
                  <th className="px-3 py-2.5 text-right">Giá trị</th>
                  <th className="px-3 py-2.5">Health Score</th>
                  <th className="px-3 py-2.5">Gia hạn (Renewal)</th>
                  <th className="px-3 py-2.5">Upsell</th>
                  <th className="pl-3 py-2.5 text-right">Thao tác</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {filteredItems.map((item) => (
                  <tr key={item.contractId} className="hover:bg-slate-50">
                    <td className="py-3 pr-4">
                      <p className="font-medium text-slate-900">{item.contractTitle}</p>
                      <p className="text-xs text-slate-500">
                        {item.contractNumber} · {item.accountName}
                      </p>
                      {item.notes ? (
                        <p className="mt-1 text-xs italic text-slate-500">{item.notes}</p>
                      ) : null}
                    </td>
                    <td className="px-3 py-3 text-right font-semibold tabular-nums text-slate-900">
                      {formatCurrency(item.contractValue, item.currency)}
                    </td>
                    <td className="px-3 py-3">
                      <div className="flex items-center gap-2">
                        <Badge tone={healthBadgeTone(item.healthStatus)}>
                          {item.healthScore}/100 · {item.healthStatus}
                        </Badge>
                      </div>
                      <div className="mt-1.5 h-1.5 w-28 overflow-hidden rounded-full bg-slate-100">
                        <div
                          className={cn(
                            "h-full rounded-full",
                            item.healthStatus === "HEALTHY"
                              ? "bg-emerald-600"
                              : item.healthStatus === "AT_RISK"
                                ? "bg-amber-500"
                                : "bg-rose-600"
                          )}
                          style={{ width: `${item.healthScore}%` }}
                        />
                      </div>
                    </td>
                    <td className="px-3 py-3">
                      <p className="text-xs font-medium text-slate-800">
                        {renewalLabel(item.renewalStatus)}
                      </p>
                      {item.renewalTargetDate ? (
                        <p
                          className={cn(
                            "mt-0.5 text-xs tabular-nums",
                            item.renewalAlert ? "font-semibold text-rose-600" : "text-slate-500"
                          )}
                        >
                          {item.renewalTargetDate}
                          {item.daysUntilRenewal !== null
                            ? item.daysUntilRenewal >= 0
                              ? ` (còn ${item.daysUntilRenewal} ngày)`
                              : ` (quá hạn ${Math.abs(item.daysUntilRenewal)} ngày)`
                            : ""}
                        </p>
                      ) : (
                        <p className="mt-0.5 text-xs text-slate-400">Chưa đặt ngày gia hạn</p>
                      )}
                    </td>
                    <td className="px-3 py-3">
                      {item.upsellOpportunityId ? (
                        <Link
                          href="/pipeline"
                          className="inline-flex items-center gap-1 rounded-md bg-blue-50 px-2 py-1 text-xs font-medium text-blue-700 hover:bg-blue-100"
                        >
                          <TrendingUp className="h-3.5 w-3.5" />
                          Xem trên Pipeline
                        </Link>
                      ) : (
                        <span className="text-xs text-slate-400">Chưa tạo</span>
                      )}
                    </td>
                    <td className="pl-3 py-3 text-right">
                      <div className="inline-flex items-center gap-2">
                        {canUpdateHealth && (
                          <Button
                            variant="secondary"
                            className="h-8 px-2.5 text-xs"
                            onClick={() => openHealthModal(item)}
                          >
                            Check-in
                          </Button>
                        )}
                        {canCreateUpsell && !item.upsellOpportunityId && (
                          <Button
                            className="h-8 px-2.5 text-xs"
                            onClick={() => openUpsellModal(item)}
                          >
                            <Sparkles className="mr-1 h-3.5 w-3.5" />
                            Tạo Upsell
                          </Button>
                        )}
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>

      {/* Check-in Health Modal */}
      {editingItem && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4">
          <form
            onSubmit={handleSaveHealth}
            className="w-full max-w-md rounded-xl border border-slate-200 bg-white p-5 shadow-xl"
          >
            <h2 className="text-base font-bold text-slate-900">
              Cập nhật Health &amp; Renewal
            </h2>
            <p className="mt-0.5 text-xs text-slate-500">
              {editingItem.contractNumber} · {editingItem.accountName}
            </p>

            {actionError && (
              <div className="mt-3 rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-xs text-rose-700">
                {actionError}
              </div>
            )}

            <div className="mt-4 space-y-3">
              <div>
                <label className="text-xs font-medium text-slate-700">
                  Health Score (0–100)
                </label>
                <Input
                  type="number"
                  min={0}
                  max={100}
                  value={scoreInput}
                  onChange={(e) => setScoreInput(e.target.value)}
                  required
                />
                <p className="mt-1 text-[11px] text-slate-500">
                  ≥75: Healthy · 50–74: At Risk · &lt;50: Critical
                </p>
              </div>

              <div>
                <label className="text-xs font-medium text-slate-700">
                  Trạng thái Renewal
                </label>
                <select
                  value={renewalStatusInput}
                  onChange={(e) =>
                    setRenewalStatusInput(
                      e.target.value as CustomerSuccessItem["renewalStatus"]
                    )
                  }
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900"
                >
                  <option value="MONITORING">Đang theo dõi (MONITORING)</option>
                  <option value="RENEWAL_PROPOSED">Đã đề xuất gia hạn (RENEWAL_PROPOSED)</option>
                  <option value="RENEWED">Đã gia hạn (RENEWED)</option>
                  <option value="CHURNED">Ngưng hợp tác (CHURNED)</option>
                </select>
              </div>

              <div>
                <label className="text-xs font-medium text-slate-700">
                  Ngày mục tiêu gia hạn
                </label>
                <Input
                  type="date"
                  value={renewalDateInput}
                  onChange={(e) => setRenewalDateInput(e.target.value)}
                />
              </div>

              <div>
                <label className="text-xs font-medium text-slate-700">Ghi chú Check-in</label>
                <textarea
                  rows={3}
                  value={notesInput}
                  onChange={(e) => setNotesInput(e.target.value)}
                  placeholder="Tình trạng hài lòng của khách hàng, rủi ro hoặc cơ hội mở rộng..."
                  className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm text-slate-900"
                />
              </div>
            </div>

            <div className="mt-5 flex justify-end gap-2">
              <Button
                type="button"
                variant="secondary"
                onClick={() => setEditingItem(null)}
              >
                Hủy
              </Button>
              <Button type="submit" isLoading={updateHealth.isPending}>
                Lưu Check-in
              </Button>
            </div>
          </form>
        </div>
      )}

      {/* Create Upsell Modal */}
      {upsellItem && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4">
          <form
            onSubmit={handleCreateUpsell}
            className="w-full max-w-md rounded-xl border border-slate-200 bg-white p-5 shadow-xl"
          >
            <h2 className="text-base font-bold text-slate-900">
              Tạo Upsell / Renewal Opportunity
            </h2>
            <p className="mt-0.5 text-xs text-slate-500">
              Khách hàng: {upsellItem.accountName} ({upsellItem.contractNumber})
            </p>

            {actionError && (
              <div className="mt-3 rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-xs text-rose-700">
                {actionError}
              </div>
            )}

            <div className="mt-4 space-y-3">
              <div>
                <label className="text-xs font-medium text-slate-700">Tên Opportunity mới</label>
                <Input
                  value={upsellTitle}
                  onChange={(e) => setUpsellTitle(e.target.value)}
                  required
                />
              </div>

              <div>
                <label className="text-xs font-medium text-slate-700">
                  Giá trị dự kiến ({upsellItem.currency})
                </label>
                <Input
                  type="number"
                  min={0}
                  value={upsellValue}
                  onChange={(e) => setUpsellValue(e.target.value)}
                  required
                />
              </div>

              <div>
                <label className="text-xs font-medium text-slate-700">Ngày dự kiến chốt</label>
                <Input
                  type="date"
                  value={upsellCloseDate}
                  onChange={(e) => setUpsellCloseDate(e.target.value)}
                />
              </div>
            </div>

            <div className="mt-5 flex justify-end gap-2">
              <Button
                type="button"
                variant="secondary"
                onClick={() => setUpsellItem(null)}
              >
                Hủy
              </Button>
              <Button type="submit" isLoading={createUpsell.isPending}>
                Tạo Opportunity
              </Button>
            </div>
          </form>
        </div>
      )}
    </AppShell>
  );
}
