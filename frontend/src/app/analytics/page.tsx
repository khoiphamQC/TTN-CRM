"use client";

import { useEffect, useMemo, useState } from "react";
import { useRouter } from "next/navigation";
import {
  AlertTriangle,
  Award,
  BarChart3,
  Clock,
  DollarSign,
  TrendingUp,
} from "lucide-react";
import { useCurrentUser, useLogout } from "@/features/auth/use-auth";
import { useAdvancedAnalytics } from "@/features/reporting/use-analytics";
import { AppShell } from "@/components/layout/app-shell";
import { Badge } from "@/components/ui/badge";
import { Skeleton } from "@/components/ui/skeleton";
import { cn } from "@/lib/utils";

const HORIZON_OPTIONS = [3, 6, 12] as const;

function formatCurrency(value: number) {
  return new Intl.NumberFormat("en-US", {
    style: "currency",
    currency: "USD",
    maximumFractionDigits: 0,
  }).format(value);
}

function formatCompactCurrency(value: number) {
  if (value >= 1_000_000) {
    return `$${(value / 1_000_000).toFixed(1)}M`;
  }
  if (value >= 1_000) {
    return `$${(value / 1_000).toFixed(1)}k`;
  }
  return `$${Math.round(value)}`;
}

export default function AnalyticsPage() {
  const router = useRouter();
  const [months, setMonths] = useState<number>(6);
  const { data: session, isLoading: authLoading, isError: authError } = useCurrentUser();
  const logout = useLogout();
  const {
    data: analytics,
    isLoading: analyticsLoading,
    isError: analyticsError,
  } = useAdvancedAnalytics(months, Boolean(session));

  useEffect(() => {
    if (!authLoading && (authError || !session)) {
      router.replace("/login");
    }
  }, [authLoading, authError, session, router]);

  const maxForecastMonthTotal = useMemo(() => {
    if (!analytics?.monthlyForecast.length) return 1;
    const peak = Math.max(
      ...analytics.monthlyForecast.map(
        (m) => m.collectedMilestones + m.committedMilestones + m.weightedPipeline
      )
    );
    return peak > 0 ? peak : 1;
  }, [analytics]);

  const maxStageValue = useMemo(() => {
    if (!analytics?.stageBreakdown.length) return 1;
    const peak = Math.max(...analytics.stageBreakdown.map((s) => s.totalValue));
    return peak > 0 ? peak : 1;
  }, [analytics]);

  if (authLoading || !session) {
    return (
      <div className="flex min-h-screen bg-slate-50">
        <div className="hidden w-60 shrink-0 bg-slate-900 p-5 lg:block">
          <Skeleton className="h-7 w-28 bg-slate-800" />
          <Skeleton className="mt-8 h-8 w-full bg-slate-800" />
          <Skeleton className="mt-3 h-8 w-full bg-slate-800" />
        </div>
        <div className="flex-1 p-6">
          <Skeleton className="h-8 w-64" />
          <div className="mt-6 grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <Skeleton className="h-28 w-full rounded-xl" />
            <Skeleton className="h-28 w-full rounded-xl" />
            <Skeleton className="h-28 w-full rounded-xl" />
            <Skeleton className="h-28 w-full rounded-xl" />
          </div>
          <Skeleton className="mt-6 h-80 w-full rounded-xl" />
        </div>
      </div>
    );
  }

  const overview = analytics?.overview;

  return (
    <AppShell
      session={session}
      pageTitle="Analytics"
      onLogout={() => logout.mutate()}
      isLoggingOut={logout.isPending}
    >
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-xl font-bold tracking-tight text-slate-900">
            Advanced Analytics &amp; Revenue Forecast
          </h1>
          <p className="mt-1 text-sm text-slate-600">
            Dự báo doanh thu theo xác suất Pipeline, dòng tiền Milestone hợp đồng, phân tích Loss Reason và hiệu suất Sales.
          </p>
        </div>

        <div
          className="inline-flex items-center rounded-lg border border-slate-200 bg-white p-1"
          role="group"
          aria-label="Chọn khung thời gian dự báo"
        >
          {HORIZON_OPTIONS.map((option) => (
            <button
              key={option}
              type="button"
              onClick={() => setMonths(option)}
              className={cn(
                "rounded-md px-3 py-1.5 text-xs font-medium transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-500",
                months === option
                  ? "bg-slate-900 text-white"
                  : "text-slate-600 hover:bg-slate-100 hover:text-slate-900"
              )}
            >
              {option} tháng
            </button>
          ))}
        </div>
      </div>

      {analyticsError ? (
        <div className="mt-6 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
          Không thể tải dữ liệu phân tích. Vui lòng thử lại sau.
        </div>
      ) : null}

      {/* KPI Summary Strip */}
      <section
        aria-label="Chỉ số dự báo tài chính và hiệu suất"
        className="mt-6 grid gap-4 sm:grid-cols-2 lg:grid-cols-4"
      >
        <div className="rounded-xl border border-slate-200 bg-white p-4">
          <div className="flex items-center justify-between text-slate-500">
            <span className="text-xs font-medium">Weighted Pipeline</span>
            <TrendingUp className="h-4 w-4 text-blue-600" aria-hidden="true" />
          </div>
          <p className="mt-2 text-2xl font-bold tabular-nums text-slate-900">
            {analyticsLoading ? "..." : formatCurrency(overview?.weightedPipelineValue ?? 0)}
          </p>
          <p className="mt-1 text-xs text-slate-500">
            Tổng mở: {formatCurrency(overview?.unweightedPipelineValue ?? 0)} ({overview?.openDealsCount ?? 0} deals)
          </p>
        </div>

        <div className="rounded-xl border border-slate-200 bg-white p-4">
          <div className="flex items-center justify-between text-slate-500">
            <span className="text-xs font-medium">Doanh thu Hợp đồng</span>
            <DollarSign className="h-4 w-4 text-emerald-600" aria-hidden="true" />
          </div>
          <p className="mt-2 text-2xl font-bold tabular-nums text-slate-900">
            {analyticsLoading ? "..." : formatCurrency(overview?.collectedRevenue ?? 0)}
          </p>
          <p className="mt-1 text-xs text-slate-500">
            Đã ký: {formatCurrency(overview?.contractedValue ?? 0)} · Chờ thu:{" "}
            {formatCurrency(overview?.pendingMilestoneRevenue ?? 0)}
          </p>
        </div>

        <div className="rounded-xl border border-slate-200 bg-white p-4">
          <div className="flex items-center justify-between text-slate-500">
            <span className="text-xs font-medium">Win Rate &amp; Avg Deal</span>
            <Award className="h-4 w-4 text-amber-600" aria-hidden="true" />
          </div>
          <p className="mt-2 text-2xl font-bold tabular-nums text-slate-900">
            {analyticsLoading ? "..." : `${overview?.winRatePercent ?? 0}%`}
          </p>
          <p className="mt-1 text-xs text-slate-500">
            Avg Won: {formatCurrency(overview?.avgWonDealSize ?? 0)} ({overview?.wonDealsCount ?? 0}W /{" "}
            {overview?.lostDealsCount ?? 0}L)
          </p>
        </div>

        <div className="rounded-xl border border-slate-200 bg-white p-4">
          <div className="flex items-center justify-between text-slate-500">
            <span className="text-xs font-medium">Sales Cycle Trung bình</span>
            <Clock className="h-4 w-4 text-slate-600" aria-hidden="true" />
          </div>
          <p className="mt-2 text-2xl font-bold tabular-nums text-slate-900">
            {analyticsLoading ? "..." : `${overview?.avgSalesCycleDays ?? 0} ngày`}
          </p>
          <p className="mt-1 text-xs text-slate-500">
            Chưa gắn ngày chốt:{" "}
            {formatCurrency(overview?.unscheduledWeightedPipelineValue ?? 0)}
          </p>
        </div>
      </section>

      {/* Monthly Revenue Forecast Stacked Bar Chart */}
      <section className="mt-6 rounded-xl border border-slate-200 bg-white p-5">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h2 className="flex items-center gap-2 text-sm font-semibold text-slate-900">
              <BarChart3 className="h-4 w-4 text-blue-600" aria-hidden="true" />
              Dự báo doanh thu {months} tháng tới
            </h2>
            <p className="mt-0.5 text-xs text-slate-500">
              Kết hợp tiền đã thu (Paid), Milestone đã ký chờ thu (Committed) và Weighted Pipeline theo ngày dự kiến chốt.
            </p>
          </div>
          <div className="flex flex-wrap items-center gap-4 text-xs text-slate-600">
            <span className="inline-flex items-center gap-1.5">
              <span className="h-2.5 w-2.5 rounded-sm bg-emerald-600" aria-hidden="true" />
              Đã thu (Paid)
            </span>
            <span className="inline-flex items-center gap-1.5">
              <span className="h-2.5 w-2.5 rounded-sm bg-blue-600" aria-hidden="true" />
              Milestone chờ thu
            </span>
            <span className="inline-flex items-center gap-1.5">
              <span className="h-2.5 w-2.5 rounded-sm bg-sky-400" aria-hidden="true" />
              Weighted Pipeline
            </span>
          </div>
        </div>

        {analyticsLoading ? (
          <Skeleton className="mt-5 h-60 w-full rounded-lg" />
        ) : (
          <div className="mt-6">
            <div
              className="grid items-end gap-3 border-b border-slate-200 pb-3"
              style={{
                gridTemplateColumns: `repeat(${analytics?.monthlyForecast.length ?? 6}, minmax(0, 1fr))`,
                height: "240px",
              }}
            >
              {analytics?.monthlyForecast.map((item) => {
                const totalHeight =
                  item.collectedMilestones + item.committedMilestones + item.weightedPipeline;
                const collectedPct = Math.round((item.collectedMilestones / maxForecastMonthTotal) * 100);
                const committedPct = Math.round((item.committedMilestones / maxForecastMonthTotal) * 100);
                const weightedPct = Math.round((item.weightedPipeline / maxForecastMonthTotal) * 100);

                return (
                  <div
                    key={item.month}
                    className="group relative flex h-full flex-col items-center justify-end"
                  >
                    <span className="mb-1.5 text-[11px] font-semibold tabular-nums text-slate-700">
                      {totalHeight > 0 ? formatCompactCurrency(totalHeight) : "—"}
                    </span>
                    <div
                      className="flex w-full max-w-12 flex-col-reverse overflow-hidden rounded-t-md bg-slate-100"
                      style={{ height: "180px" }}
                      title={`${item.label}: Đã thu ${formatCurrency(item.collectedMilestones)} | Chờ thu ${formatCurrency(item.committedMilestones)} | Weighted ${formatCurrency(item.weightedPipeline)}`}
                    >
                      {collectedPct > 0 ? (
                        <div
                          className="w-full bg-emerald-600 transition-all"
                          style={{ height: `${collectedPct}%` }}
                        />
                      ) : null}
                      {committedPct > 0 ? (
                        <div
                          className="w-full bg-blue-600 transition-all"
                          style={{ height: `${committedPct}%` }}
                        />
                      ) : null}
                      {weightedPct > 0 ? (
                        <div
                          className="w-full bg-sky-400 transition-all"
                          style={{ height: `${weightedPct}%` }}
                        />
                      ) : null}
                    </div>
                  </div>
                );
              })}
            </div>
            <div
              className="mt-2 grid gap-3 text-center"
              style={{
                gridTemplateColumns: `repeat(${analytics?.monthlyForecast.length ?? 6}, minmax(0, 1fr))`,
              }}
            >
              {analytics?.monthlyForecast.map((item) => (
                <div key={item.month} className="text-xs font-medium text-slate-600">
                  {item.label}
                </div>
              ))}
            </div>
          </div>
        )}
      </section>

      {/* Stage Breakdown & Loss Reason Analysis */}
      <section className="mt-6 grid gap-6 lg:grid-cols-2">
        <div className="rounded-xl border border-slate-200 bg-white p-5">
          <div className="flex items-center justify-between">
            <h2 className="text-sm font-semibold text-slate-900">
              Phân bổ Pipeline theo Stage
            </h2>
            <Badge tone="neutral">{analytics?.stageBreakdown.length ?? 0} stages</Badge>
          </div>
          <div className="mt-4 space-y-3.5">
            {analyticsLoading ? (
              <Skeleton className="h-44 w-full" />
            ) : analytics?.stageBreakdown.length ? (
              analytics.stageBreakdown.map((stage) => {
                const widthPct = Math.max(
                  stage.totalValue > 0 ? 4 : 0,
                  Math.round((stage.totalValue / maxStageValue) * 100)
                );
                return (
                  <div key={stage.stageId} className="space-y-1.5">
                    <div className="flex items-center justify-between text-xs">
                      <span className="font-medium text-slate-800">
                        {stage.stageName}{" "}
                        <span className="text-slate-400">({stage.probability}%)</span>
                      </span>
                      <span className="tabular-nums text-slate-600">
                        {stage.dealCount} deals ·{" "}
                        <strong className="text-slate-900">{formatCurrency(stage.totalValue)}</strong>
                      </span>
                    </div>
                    <div className="h-2 w-full overflow-hidden rounded-full bg-slate-100">
                      <div
                        className="h-full rounded-full bg-blue-600 transition-all"
                        style={{ width: `${widthPct}%` }}
                      />
                    </div>
                  </div>
                );
              })
            ) : (
              <p className="text-sm text-slate-500">Chưa có dữ liệu Stage.</p>
            )}
          </div>
        </div>

        <div className="rounded-xl border border-slate-200 bg-white p-5">
          <div className="flex items-center justify-between">
            <h2 className="flex items-center gap-2 text-sm font-semibold text-slate-900">
              <AlertTriangle className="h-4 w-4 text-amber-600" aria-hidden="true" />
              Phân tích nguyên nhân mất Deal (Closed Lost)
            </h2>
            <Badge tone="neutral">{overview?.lostDealsCount ?? 0} lost</Badge>
          </div>
          <div className="mt-4 space-y-3">
            {analyticsLoading ? (
              <Skeleton className="h-44 w-full" />
            ) : analytics?.lossReasons.length ? (
              analytics.lossReasons.map((item) => (
                <div
                  key={item.reason}
                  className="rounded-lg border border-slate-100 bg-slate-50 px-3.5 py-2.5"
                >
                  <div className="flex items-center justify-between gap-2 text-xs">
                    <span className="font-medium text-slate-800">{item.reason}</span>
                    <span className="tabular-nums text-slate-600">
                      {item.count} deals ({item.percent}%) · {formatCurrency(item.lostValue)}
                    </span>
                  </div>
                  <div className="mt-2 h-1.5 w-full overflow-hidden rounded-full bg-slate-200">
                    <div
                      className="h-full rounded-full bg-rose-500"
                      style={{ width: `${item.percent}%` }}
                    />
                  </div>
                </div>
              ))
            ) : (
              <div className="rounded-lg border border-dashed border-slate-200 p-6 text-center text-sm text-slate-500">
                Chưa có deal nào ở trạng thái Closed Lost trong phạm vi dữ liệu hiện tại.
              </div>
            )}
          </div>
        </div>
      </section>

      {/* Sales Rep Leaderboard */}
      <section className="mt-6 rounded-xl border border-slate-200 bg-white p-5">
        <div className="flex items-center justify-between">
          <div>
            <h2 className="text-sm font-semibold text-slate-900">
              Hiệu suất theo Sales Representative
            </h2>
            <p className="mt-0.5 text-xs text-slate-500">
              Xếp hạng theo tổng giá trị Closed Won và Weighted Pipeline đang phụ trách.
            </p>
          </div>
        </div>

        <div className="mt-4 overflow-x-auto">
          <table className="w-full min-w-[640px] border-collapse text-left text-sm">
            <thead>
              <tr className="border-b border-slate-200 text-xs font-semibold uppercase tracking-wide text-slate-500">
                <th className="py-2.5 pr-4">Sales Rep</th>
                <th className="px-3 py-2.5 text-right">Open Deals</th>
                <th className="px-3 py-2.5 text-right">Won</th>
                <th className="px-3 py-2.5 text-right">Lost</th>
                <th className="px-3 py-2.5 text-right">Win Rate</th>
                <th className="px-3 py-2.5 text-right">Won Value</th>
                <th className="pl-3 py-2.5 text-right">Weighted Pipeline</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {analyticsLoading ? (
                <tr>
                  <td colSpan={7} className="py-6 text-center text-slate-500">
                    Đang tải dữ liệu...
                  </td>
                </tr>
              ) : analytics?.salesRepLeaderboard.length ? (
                analytics.salesRepLeaderboard.map((rep) => (
                  <tr key={rep.ownerId} className="hover:bg-slate-50">
                    <td className="py-3 pr-4 font-medium text-slate-900">{rep.ownerName}</td>
                    <td className="px-3 py-3 text-right tabular-nums text-slate-600">
                      {rep.openDealsCount}
                    </td>
                    <td className="px-3 py-3 text-right tabular-nums font-medium text-emerald-700">
                      {rep.wonDealsCount}
                    </td>
                    <td className="px-3 py-3 text-right tabular-nums text-rose-600">
                      {rep.lostDealsCount}
                    </td>
                    <td className="px-3 py-3 text-right tabular-nums text-slate-700">
                      {rep.winRatePercent}%
                    </td>
                    <td className="px-3 py-3 text-right tabular-nums font-semibold text-slate-900">
                      {formatCurrency(rep.wonValue)}
                    </td>
                    <td className="pl-3 py-3 text-right tabular-nums text-blue-700">
                      {formatCurrency(rep.weightedPipelineValue)}
                    </td>
                  </tr>
                ))
              ) : (
                <tr>
                  <td colSpan={7} className="py-6 text-center text-sm text-slate-500">
                    Chưa có Opportunity nào được gán Sales Rep.
                  </td>
                </tr>
              )}
            </tbody>
          </table>
        </div>
      </section>
    </AppShell>
  );
}
