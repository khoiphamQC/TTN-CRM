import Link from "next/link";
import type { ReactNode } from "react";
import { Check, Layers } from "lucide-react";

const highlights = [
  "Quản lý trọn vòng đời Lead, Account, Contact và Sales Pipeline.",
  "Chuẩn hóa Requirement Brief và bàn giao Sales-to-Delivery Handover.",
  "Cô lập dữ liệu đa tổ chức (Multi-tenant) với PostgreSQL RLS.",
];

export function AuthShell({
  title,
  subtitle,
  children,
}: {
  title: string;
  subtitle: string;
  children: ReactNode;
}) {
  return (
    <div className="grid min-h-screen lg:grid-cols-12">
      <aside className="hidden flex-col justify-between bg-slate-900 p-10 text-slate-100 lg:col-span-5 lg:flex">
        <div>
          <Link
            href="/"
            className="inline-flex items-center gap-2.5 text-base font-bold tracking-tight text-white focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-500 rounded-md"
          >
            <span className="flex h-8 w-8 items-center justify-center rounded-lg bg-blue-600 text-white">
              <Layers className="h-4 w-4" aria-hidden="true" />
            </span>
            TTNCRM
          </Link>

          <h2 className="mt-12 text-2xl font-bold leading-snug tracking-tight text-white">
            Nền tảng CRM cho doanh nghiệp IT Outsourcing &amp; Software House.
          </h2>
          <p className="mt-3 max-w-md text-sm leading-relaxed text-slate-300">
            Đồng bộ quy trình từ tiếp nhận khách hàng tiềm năng, ước lượng yêu cầu đến bàn giao dự án cho đội Delivery.
          </p>

          <ul className="mt-8 space-y-3.5 text-sm text-slate-200">
            {highlights.map((item) => (
              <li key={item} className="flex items-start gap-2.5">
                <Check
                  className="mt-0.5 h-4 w-4 shrink-0 text-blue-400"
                  aria-hidden="true"
                />
                <span>{item}</span>
              </li>
            ))}
          </ul>
        </div>

        <p className="text-xs text-slate-400">
          TTNCRM Enterprise Hybrid SaaS
        </p>
      </aside>

      <main className="flex flex-col items-center justify-center bg-slate-50 px-6 py-12 lg:col-span-7">
        <div className="w-full max-w-[420px]">
          <div className="mb-6 lg:hidden">
            <Link
              href="/"
              className="inline-flex items-center gap-2 text-base font-bold text-slate-900"
            >
              <span className="flex h-7 w-7 items-center justify-center rounded-lg bg-blue-600 text-white">
                <Layers className="h-4 w-4" aria-hidden="true" />
              </span>
              TTNCRM
            </Link>
          </div>

          <div className="rounded-xl border border-slate-200 bg-white p-7 sm:p-8">
            <h1 className="text-xl font-bold tracking-tight text-slate-900">
              {title}
            </h1>
            <p className="mt-1.5 text-sm text-slate-600">{subtitle}</p>
            <div className="mt-6">{children}</div>
          </div>
        </div>
      </main>
    </div>
  );
}
