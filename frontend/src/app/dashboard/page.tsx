"use client";

import { useEffect } from "react";
import { useRouter } from "next/navigation";
import { CheckCircle2, Clock } from "lucide-react";
import { useCurrentUser, useLogout } from "@/features/auth/use-auth";
import { useDashboardSummary } from "@/features/outsourcing/use-outsourcing";
import { AppShell } from "@/components/layout/app-shell";
import { Badge } from "@/components/ui/badge";
import { Skeleton } from "@/components/ui/skeleton";

const defaultPipelineStages = [
  { name: "New", probability: "10%" },
  { name: "Discovery", probability: "25%" },
  { name: "Proposal & Estimation", probability: "50%" },
  { name: "Negotiation", probability: "75%" },
  { name: "Closed Won", probability: "100%" },
  { name: "Closed Lost", probability: "0%" },
];

const workspaceChecklist = [
  {
    step: "Khởi tạo Organization & PostgreSQL RLS",
    detail: "Cô lập dữ liệu theo tenant_id ở tầng ứng dụng và cơ sở dữ liệu.",
    done: true,
  },
  {
    step: "Seed 6 Pipeline Stages mặc định",
    detail: "Sẵn sàng cho quy trình bán hàng từ New đến Closed Won / Lost.",
    done: true,
  },
  {
    step: "Mời thành viên Sales, Presales & Delivery",
    detail: "Đã kích hoạt qua Invite Link 7 ngày và phân quyền 5 roles.",
    done: true,
  },
  {
    step: "Tiếp nhận Lead & tạo Requirement Brief",
    detail: "Đã mở khóa toàn bộ luồng CRM, Pipeline Kanban và Delivery Handover.",
    done: true,
  },
];

function formatCurrency(value: number) {
  return new Intl.NumberFormat("en-US", {
    style: "currency",
    currency: "USD",
    maximumFractionDigits: 2,
  }).format(value);
}

export default function DashboardPage() {
  const router = useRouter();
  const { data, isLoading, isError } = useCurrentUser();
  const { data: summary, isLoading: summaryLoading } = useDashboardSummary(Boolean(data));
  const logout = useLogout();

  useEffect(() => {
    if (!isLoading && (isError || !data)) {
      router.replace("/login");
    }
  }, [isLoading, isError, data, router]);

  if (isLoading || !data) {
    return (
      <div className="flex min-h-screen bg-slate-50">
        <div className="hidden w-60 shrink-0 bg-slate-900 p-5 lg:block">
          <Skeleton className="h-7 w-28 bg-slate-800" />
          <Skeleton className="mt-5 h-10 w-full bg-slate-800" />
          <div className="mt-8 space-y-3">
            <Skeleton className="h-8 w-full bg-slate-800" />
            <Skeleton className="h-8 w-full bg-slate-800" />
            <Skeleton className="h-8 w-full bg-slate-800" />
          </div>
        </div>
        <div className="flex-1 p-6">
          <Skeleton className="h-8 w-64" />
          <div className="mt-6 grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <Skeleton className="h-24 w-full rounded-xl" />
            <Skeleton className="h-24 w-full rounded-xl" />
            <Skeleton className="h-24 w-full rounded-xl" />
            <Skeleton className="h-24 w-full rounded-xl" />
          </div>
          <Skeleton className="mt-6 h-64 w-full rounded-xl" />
        </div>
      </div>
    );
  }

  return (
    <AppShell
      session={data}
      pageTitle="Dashboard"
      onLogout={() => logout.mutate()}
      isLoggingOut={logout.isPending}
    >
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-xl font-bold tracking-tight text-slate-900">
            {data.tenant.name}
          </h1>
          <p className="mt-1 text-sm text-slate-600">
            Tổng quan trạng thái workspace và cấu hình mặc định của Organization.
          </p>
        </div>
        <Badge tone="success">Tier 1 Shared SaaS • RLS Active</Badge>
      </div>

      {/* Restrained KPI Strip (tabular numerals, single border elevation) */}
      <section
        aria-label="Chỉ số tổng quan"
        className="mt-6 grid gap-4 sm:grid-cols-2 lg:grid-cols-4"
      >
        <div className="rounded-xl border border-slate-200 bg-white p-4">
          <p className="text-xs font-medium text-slate-500">Giá trị Pipeline mở</p>
          <p className="mt-2 text-2xl font-bold tabular-nums text-slate-900">
            {summaryLoading ? "..." : formatCurrency(summary?.openPipelineValue ?? 0)}
          </p>
          <p className="mt-1 text-xs text-slate-500">
            {summary?.openDealsCount ?? 0} deals đang mở · Win rate {summary?.winRatePercent ?? 0}%
          </p>
        </div>

        <div className="rounded-xl border border-slate-200 bg-white p-4">
          <p className="text-xs font-medium text-slate-500">Leads đang xử lý</p>
          <p className="mt-2 text-2xl font-bold tabular-nums text-slate-900">
            {summaryLoading ? "..." : summary?.openLeadsCount ?? 0}
          </p>
          <p className="mt-1 text-xs text-slate-500">
            Closed Won: {formatCurrency(summary?.wonDealsValue ?? 0)} ({summary?.wonDealsCount ?? 0} deals)
          </p>
        </div>

        <div className="rounded-xl border border-slate-200 bg-white p-4">
          <p className="text-xs font-medium text-slate-500">Pipeline Stages</p>
          <p className="mt-2 text-2xl font-bold tabular-nums text-slate-900">
            {summary?.pipelineStagesCount ?? 6}
          </p>
          <p className="mt-1 text-xs text-slate-500">Đã seed mặc định</p>
        </div>

        <div className="rounded-xl border border-slate-200 bg-white p-4">
          <p className="text-xs font-medium text-slate-500">Delivery Handovers</p>
          <p className="mt-2 text-2xl font-bold tabular-nums text-slate-900">
            {summaryLoading ? "..." : (summary?.activeHandoversCount ?? 0) + (summary?.acceptedHandoversCount ?? 0)}
          </p>
          <p className="mt-1 text-xs text-slate-500">
            {summary?.activeHandoversCount ?? 0} đang chờ · {summary?.acceptedHandoversCount ?? 0} đã nhận
          </p>
        </div>
      </section>

      {/* Operational Split Layout */}
      <div className="mt-6 grid gap-6 lg:grid-cols-12">
        <section className="rounded-xl border border-slate-200 bg-white lg:col-span-7">
          <div className="border-b border-slate-200 px-5 py-4">
            <h2 className="text-sm font-semibold text-slate-900">
              Lộ trình thiết lập Workspace
            </h2>
          </div>
          <ul className="divide-y divide-slate-200">
            {workspaceChecklist.map((item) => (
              <li
                key={item.step}
                className="flex items-start justify-between gap-4 px-5 py-3.5"
              >
                <div className="flex items-start gap-3">
                  {item.done ? (
                    <CheckCircle2
                      className="mt-0.5 h-4 w-4 shrink-0 text-emerald-600"
                      aria-hidden="true"
                    />
                  ) : (
                    <Clock
                      className="mt-0.5 h-4 w-4 shrink-0 text-slate-400"
                      aria-hidden="true"
                    />
                  )}
                  <div>
                    <p className="text-sm font-medium text-slate-900">
                      {item.step}
                    </p>
                    <p className="mt-0.5 text-xs text-slate-500">
                      {item.detail}
                    </p>
                  </div>
                </div>
                <Badge tone={item.done ? "success" : "neutral"}>
                  {item.done ? "Hoàn tất" : "Sắp tới"}
                </Badge>
              </li>
            ))}
          </ul>
        </section>

        <section className="rounded-xl border border-slate-200 bg-white lg:col-span-5">
          <div className="border-b border-slate-200 px-5 py-4">
            <h2 className="text-sm font-semibold text-slate-900">
              Sales Pipeline Stages (Mặc định)
            </h2>
          </div>
          <table className="w-full text-left text-sm">
            <thead className="bg-slate-50 text-xs font-medium text-slate-500">
              <tr>
                <th className="px-5 py-2.5">Stage</th>
                <th className="px-5 py-2.5 text-right">Xác suất</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-200">
              {defaultPipelineStages.map((stage) => (
                <tr key={stage.name}>
                  <td className="px-5 py-2.5 font-medium text-slate-800">
                    {stage.name}
                  </td>
                  <td className="px-5 py-2.5 text-right tabular-nums text-slate-600">
                    {stage.probability}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </section>
      </div>
    </AppShell>
  );
}
