"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { useState, type ReactNode } from "react";
import {
  Briefcase,
  Building2,
  ClipboardCheck,
  Kanban,
  Layers,
  LayoutDashboard,
  LogOut,
  Menu,
  Users,
  X,
} from "lucide-react";
import type { AuthResponse } from "@/features/auth/schemas";
import { Button } from "@/components/ui/button";
import { Badge } from "@/components/ui/badge";
import { cn } from "@/lib/utils";

interface NavItem {
  label: string;
  href: string;
  icon: typeof LayoutDashboard;
  upcoming?: boolean;
}

const navGroups: { title: string; items: NavItem[] }[] = [
  {
    title: "Tổng quan",
    items: [{ label: "Dashboard", href: "/dashboard", icon: LayoutDashboard }],
  },
  {
    title: "CRM & Sales",
    items: [
      { label: "Leads", href: "/leads", icon: Users, upcoming: true },
      { label: "Accounts", href: "/accounts", icon: Building2, upcoming: true },
      { label: "Pipeline & Deals", href: "/pipeline", icon: Kanban, upcoming: true },
    ],
  },
  {
    title: "IT Outsourcing",
    items: [
      { label: "Delivery Handovers", href: "/handovers", icon: ClipboardCheck, upcoming: true },
    ],
  },
  {
    title: "Tổ chức",
    items: [
      { label: "Thành viên & Invite", href: "/members", icon: Briefcase, upcoming: true },
    ],
  },
];

export function AppShell({
  session,
  pageTitle,
  onLogout,
  isLoggingOut,
  children,
}: {
  session: AuthResponse;
  pageTitle: string;
  onLogout: () => void;
  isLoggingOut: boolean;
  children: ReactNode;
}) {
  const pathname = usePathname();
  const [mobileOpen, setMobileOpen] = useState(false);

  const sidebarContent = (
    <div className="flex h-full flex-col bg-slate-900 px-3.5 py-5 text-slate-100">
      <div className="px-2">
        <Link
          href="/dashboard"
          className="inline-flex items-center gap-2.5 text-base font-bold tracking-tight text-white focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-500 rounded-md"
        >
          <span className="flex h-7 w-7 items-center justify-center rounded-lg bg-blue-600 text-white">
            <Layers className="h-4 w-4" aria-hidden="true" />
          </span>
          TTNCRM
        </Link>

        <div className="mt-4 flex items-center justify-between gap-2 rounded-lg bg-slate-800/90 px-3 py-2">
          <span className="truncate text-xs font-semibold text-slate-100">
            {session.tenant.name}
          </span>
          <span className="shrink-0 rounded bg-slate-700 px-1.5 py-0.5 text-[10px] font-medium text-slate-300">
            {session.role}
          </span>
        </div>
      </div>

      <nav aria-label="Điều hướng chính" className="mt-6 flex-1 space-y-5 overflow-y-auto">
        {navGroups.map((group) => (
          <div key={group.title}>
            <p className="px-2.5 text-[11px] font-semibold uppercase tracking-wider text-slate-400">
              {group.title}
            </p>
            <ul className="mt-1.5 space-y-0.5">
              {group.items.map((item) => {
                const Icon = item.icon;
                const isActive = pathname === item.href;

                if (item.upcoming) {
                  return (
                    <li key={item.href}>
                      <span
                        aria-disabled="true"
                        className="flex items-center justify-between rounded-lg px-2.5 py-2 text-sm text-slate-400/80 cursor-not-allowed"
                      >
                        <span className="flex items-center gap-2.5">
                          <Icon className="h-4 w-4 shrink-0" aria-hidden="true" />
                          {item.label}
                        </span>
                        <span className="text-[10px] font-medium text-slate-500">
                          Sắp có
                        </span>
                      </span>
                    </li>
                  );
                }

                return (
                  <li key={item.href}>
                    <Link
                      href={item.href}
                      onClick={() => setMobileOpen(false)}
                      className={cn(
                        "flex items-center gap-2.5 rounded-lg px-2.5 py-2 text-sm font-medium transition-colors duration-150 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-500",
                        isActive
                          ? "bg-blue-600 text-white"
                          : "text-slate-300 hover:bg-slate-800 hover:text-white"
                      )}
                    >
                      <Icon className="h-4 w-4 shrink-0" aria-hidden="true" />
                      {item.label}
                    </Link>
                  </li>
                );
              })}
            </ul>
          </div>
        ))}
      </nav>

      <div className="mt-4 border-t border-slate-800 pt-4 px-2">
        <p className="truncate text-sm font-medium text-slate-100">
          {session.user.fullName}
        </p>
        <p className="truncate text-xs text-slate-400">{session.user.email}</p>
      </div>
    </div>
  );

  return (
    <div className="flex min-h-screen bg-slate-50">
      {/* Desktop Sidebar */}
      <aside className="hidden w-60 shrink-0 lg:block">{sidebarContent}</aside>

      {/* Mobile Drawer */}
      {mobileOpen && (
        <div className="fixed inset-0 z-50 flex lg:hidden">
          <div
            className="fixed inset-0 bg-slate-900/50"
            onClick={() => setMobileOpen(false)}
            aria-hidden="true"
          />
          <aside className="relative z-10 w-64 max-w-[80vw]">
            <button
              type="button"
              onClick={() => setMobileOpen(false)}
              aria-label="Đóng menu"
              className="absolute right-3 top-4 rounded-md p-1 text-slate-300 hover:bg-slate-800 hover:text-white"
            >
              <X className="h-5 w-5" aria-hidden="true" />
            </button>
            {sidebarContent}
          </aside>
        </div>
      )}

      {/* Main Content Column */}
      <div className="flex min-w-0 flex-1 flex-col">
        <header className="flex h-14 shrink-0 items-center justify-between border-b border-slate-200 bg-white px-4 sm:px-6">
          <div className="flex items-center gap-3">
            <button
              type="button"
              onClick={() => setMobileOpen(true)}
              aria-label="Mở menu điều hướng"
              className="inline-flex h-9 w-9 cursor-pointer items-center justify-center rounded-lg border border-slate-200 text-slate-700 hover:bg-slate-50 lg:hidden"
            >
              <Menu className="h-4 w-4" aria-hidden="true" />
            </button>
            <span className="text-sm font-semibold text-slate-900">
              {pageTitle}
            </span>
          </div>

          <div className="flex items-center gap-3">
            <Badge tone="brand" className="hidden sm:inline-flex">
              {session.tenant.slug}
            </Badge>
            <Button
              variant="secondary"
              onClick={onLogout}
              isLoading={isLoggingOut}
            >
              <LogOut className="h-4 w-4" aria-hidden="true" />
              <span className="hidden sm:inline">Đăng xuất</span>
            </Button>
          </div>
        </header>

        <main className="mx-auto w-full max-w-6xl flex-1 px-4 py-6 sm:px-6">
          {children}
        </main>
      </div>
    </div>
  );
}
