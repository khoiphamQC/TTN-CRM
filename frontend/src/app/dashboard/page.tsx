"use client";

import { useEffect } from "react";
import { useRouter } from "next/navigation";
import { Building2, LogOut, ShieldCheck, User } from "lucide-react";
import { useCurrentUser, useLogout } from "@/features/auth/use-auth";

export default function DashboardPage() {
  const router = useRouter();
  const { data, isLoading, isError } = useCurrentUser();
  const logout = useLogout();

  useEffect(() => {
    if (!isLoading && (isError || !data)) {
      router.replace("/login");
    }
  }, [isLoading, isError, data, router]);

  if (isLoading || !data) {
    return (
      <main className="flex flex-1 items-center justify-center p-6">
        <p className="text-sm text-slate-500">Đang tải phiên làm việc...</p>
      </main>
    );
  }

  return (
    <main className="mx-auto w-full max-w-5xl flex-1 p-6">
      <header className="flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
        <div className="flex items-center gap-3">
          <div className="flex h-11 w-11 items-center justify-center rounded-xl bg-indigo-600 text-white">
            <Building2 className="h-5 w-5" />
          </div>
          <div>
            <div className="flex items-center gap-2">
              <h1 className="text-lg font-bold text-slate-900">
                {data.tenant.name}
              </h1>
              <span className="rounded-full bg-slate-100 px-2.5 py-0.5 text-xs font-medium text-slate-600">
                {data.tenant.slug}
              </span>
            </div>
            <div className="mt-1 flex flex-wrap items-center gap-3 text-xs text-slate-500">
              <span className="inline-flex items-center gap-1">
                <User className="h-3.5 w-3.5" />
                {data.user.fullName} ({data.user.email})
              </span>
              <span className="inline-flex items-center gap-1 rounded-md bg-emerald-50 px-2 py-0.5 font-semibold text-emerald-700">
                <ShieldCheck className="h-3.5 w-3.5" />
                {data.role}
              </span>
            </div>
          </div>
        </div>

        <button
          type="button"
          onClick={() => logout.mutate()}
          disabled={logout.isPending}
          className="inline-flex items-center gap-2 rounded-lg border border-slate-200 bg-white px-3.5 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50 disabled:opacity-50"
        >
          <LogOut className="h-4 w-4" />
          Đăng xuất
        </button>
      </header>

      <section className="mt-6 grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
        <div className="rounded-xl border border-indigo-200 bg-indigo-50/50 p-5">
          <span className="text-xs font-semibold uppercase tracking-wider text-indigo-700">
            Slice 1 — Active
          </span>
          <h2 className="mt-1 text-base font-semibold text-slate-900">
            Auth &amp; Multi-Tenancy RLS
          </h2>
          <p className="mt-1 text-sm text-slate-600">
            Phiên đăng nhập HTTP-only Cookie và cô lập dữ liệu theo{" "}
            <code className="text-xs">tenant_id</code> đã hoạt động.
          </p>
        </div>

        <div className="rounded-xl border border-slate-200 bg-white p-5">
          <span className="text-xs font-semibold uppercase tracking-wider text-slate-400">
            Slice 2 — Next
          </span>
          <h2 className="mt-1 text-base font-semibold text-slate-900">
            Thành viên &amp; Invite Link
          </h2>
          <p className="mt-1 text-sm text-slate-600">
            Mời Sales Manager, Sales Rep, Presales và Delivery vào Organization.
          </p>
        </div>

        <div className="rounded-xl border border-slate-200 bg-white p-5">
          <span className="text-xs font-semibold uppercase tracking-wider text-slate-400">
            Slice 3–5 — Upcoming
          </span>
          <h2 className="mt-1 text-base font-semibold text-slate-900">
            Lead, Pipeline &amp; Handover
          </h2>
          <p className="mt-1 text-sm text-slate-600">
            Quản lý Lead, Convert sang Opportunity, Requirement Brief &amp; Delivery
            Handover.
          </p>
        </div>
      </section>
    </main>
  );
}
