"use client";

import Link from "next/link";
import { Activity, CheckCircle2, AlertCircle, RefreshCw } from "lucide-react";
import { useHealth } from "@/features/system/use-health";

export default function HomePage() {
  const { data, isLoading, isError, error, refetch, isFetching } = useHealth();

  return (
    <main className="flex flex-1 flex-col items-center justify-center p-6">
      <div className="w-full max-w-lg rounded-2xl border border-slate-200 bg-white p-8 shadow-sm">
        <div className="flex items-center justify-between">
          <div>
            <span className="inline-flex items-center rounded-full bg-indigo-50 px-2.5 py-0.5 text-xs font-medium text-indigo-700">
              MVP Phase 1
            </span>
            <h1 className="mt-2 text-2xl font-bold tracking-tight text-slate-900">
              TTNCRM
            </h1>
            <p className="mt-1 text-sm text-slate-600">
              Enterprise Hybrid SaaS CRM cho IT Outsourcing &amp; Software House
            </p>
          </div>
          <Activity className="h-8 w-8 text-indigo-600" />
        </div>

        <div className="mt-6 flex flex-wrap gap-3">
          <Link
            href="/login"
            className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700"
          >
            Đăng nhập
          </Link>
          <Link
            href="/signup"
            className="rounded-lg border border-slate-300 bg-white px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50"
          >
            Đăng ký Organization
          </Link>
          <Link
            href="/dashboard"
            className="rounded-lg border border-slate-200 bg-slate-50 px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-100"
          >
            Dashboard
          </Link>
        </div>

        <div className="mt-6 rounded-xl border border-slate-200 bg-slate-50 p-4">
          <div className="flex items-center justify-between">
            <span className="text-xs font-semibold uppercase tracking-wider text-slate-500">
              Backend Connection
            </span>
            <button
              type="button"
              onClick={() => void refetch()}
              disabled={isFetching}
              className="inline-flex items-center gap-1.5 rounded-lg border border-slate-200 bg-white px-2.5 py-1 text-xs font-medium text-slate-700 hover:bg-slate-100 disabled:opacity-50"
            >
              <RefreshCw
                className={`h-3.5 w-3.5 ${isFetching ? "animate-spin" : ""}`}
              />
              Kiểm tra lại
            </button>
          </div>

          <div className="mt-3">
            {isLoading && (
              <p className="text-sm text-slate-500">
                Đang kết nối tới Spring Boot Backend...
              </p>
            )}

            {isError && (
              <div className="flex items-start gap-2 text-sm text-rose-700">
                <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
                <div>
                  <p className="font-medium">Chưa kết nối được Backend</p>
                  <p className="mt-0.5 text-xs text-rose-600">
                    {error instanceof Error ? error.message : "Unknown error"}
                  </p>
                </div>
              </div>
            )}

            {data && (
              <div className="flex items-start gap-2 text-sm text-emerald-700">
                <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0" />
                <div>
                  <p className="font-medium">
                    {data.service}: {data.status}
                  </p>
                  <p className="mt-0.5 text-xs text-slate-500">
                    UTC: {data.timestamp}
                  </p>
                </div>
              </div>
            )}
          </div>
        </div>
      </div>
    </main>
  );
}
