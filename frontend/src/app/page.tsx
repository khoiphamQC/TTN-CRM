"use client";

import Link from "next/link";
import { Layers, RefreshCw } from "lucide-react";
import { useHealth } from "@/features/system/use-health";
import { Badge } from "@/components/ui/badge";

export default function HomePage() {
  const { data, isLoading, isError, refetch, isFetching } = useHealth();

  return (
    <main className="flex flex-1 flex-col items-center justify-center bg-slate-50 px-6 py-12">
      <div className="w-full max-w-lg rounded-xl border border-slate-200 bg-white p-8">
        <div className="flex items-center gap-2.5">
          <span className="flex h-8 w-8 items-center justify-center rounded-lg bg-blue-600 text-white">
            <Layers className="h-4 w-4" aria-hidden="true" />
          </span>
          <h1 className="text-xl font-bold tracking-tight text-slate-900">
            TTNCRM
          </h1>
        </div>

        <p className="mt-3 text-sm leading-relaxed text-slate-600">
          Hệ thống CRM cho doanh nghiệp IT Outsourcing &amp; Software House, quản lý trọn vòng đời từ Lead, Opportunity, Requirement Brief đến Delivery Handover.
        </p>

        <div className="mt-6 flex flex-wrap gap-3">
          <Link
            href="/login"
            className="inline-flex h-9 items-center justify-center rounded-lg bg-blue-600 px-4 text-sm font-medium text-white transition-colors hover:bg-blue-700 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600 focus-visible:ring-offset-2"
          >
            Đăng nhập
          </Link>
          <Link
            href="/signup"
            className="inline-flex h-9 items-center justify-center rounded-lg border border-slate-300 bg-white px-4 text-sm font-medium text-slate-800 transition-colors hover:bg-slate-50 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600 focus-visible:ring-offset-2"
          >
            Đăng ký Organization
          </Link>
          <Link
            href="/dashboard"
            className="inline-flex h-9 items-center justify-center rounded-lg px-3.5 text-sm font-medium text-slate-600 transition-colors hover:bg-slate-100 hover:text-slate-900 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600 focus-visible:ring-offset-2"
          >
            Vào Dashboard
          </Link>
        </div>

        <div className="mt-7 flex items-center justify-between border-t border-slate-200 pt-4">
          <div className="flex items-center gap-2.5 text-xs">
            <span className="font-medium text-slate-500">Backend API:</span>
            {isLoading && <Badge tone="neutral">Đang kiểm tra...</Badge>}
            {isError && <Badge tone="danger">Chưa kết nối</Badge>}
            {data && (
              <Badge tone="success">
                {data.service} ({data.status})
              </Badge>
            )}
          </div>

          <button
            type="button"
            onClick={() => void refetch()}
            disabled={isFetching}
            aria-label="Kiểm tra lại kết nối Backend"
            className="inline-flex cursor-pointer items-center gap-1.5 rounded-md px-2 py-1 text-xs font-medium text-slate-600 hover:bg-slate-100 hover:text-slate-900 disabled:opacity-50"
          >
            <RefreshCw
              className={`h-3.5 w-3.5 ${isFetching ? "animate-spin" : ""}`}
              aria-hidden="true"
            />
            Kiểm tra lại
          </button>
        </div>
      </div>
    </main>
  );
}
