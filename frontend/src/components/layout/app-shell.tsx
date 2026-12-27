"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { useState, type ReactNode } from "react";
import {
  BarChart3,
  Bell,
  Briefcase,
  Building2,
  Check,
  ChevronsUpDown,
  ClipboardCheck,
  FileText,
  HeartHandshake,
  Kanban,
  Layers,
  LayoutDashboard,
  LogOut,
  Menu,
  Users,
  X,
  Zap,
} from "lucide-react";
import type { AuthResponse } from "@/features/auth/schemas";
import { useOrganizations, useSwitchTenant } from "@/features/auth/use-auth";
import {
  useMarkNotificationRead,
  useNotifications,
} from "@/features/notifications/use-notifications";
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
    items: [
      { label: "Dashboard", href: "/dashboard", icon: LayoutDashboard },
      { label: "Analytics", href: "/analytics", icon: BarChart3 },
    ],
  },
  {
    title: "CRM & Sales",
    items: [
      { label: "Leads", href: "/leads", icon: Users },
      { label: "Accounts", href: "/accounts", icon: Building2 },
      { label: "Pipeline & Deals", href: "/pipeline", icon: Kanban },
    ],
  },
  {
    title: "IT Outsourcing",
    items: [
      { label: "Delivery Handovers", href: "/handovers", icon: ClipboardCheck },
      { label: "Contracts", href: "/contracts", icon: FileText },
      { label: "Customer Success", href: "/customer-success", icon: HeartHandshake },
    ],
  },
  {
    title: "Tổ chức",
    items: [
      { label: "Thành viên & Invite", href: "/members", icon: Briefcase },
      { label: "Automation & Fields", href: "/automation", icon: Zap },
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
  const [orgMenuOpen, setOrgMenuOpen] = useState(false);
  const { data: organizations = [] } = useOrganizations(true);
  const switchTenant = useSwitchTenant();
  const hasMultipleOrgs = organizations.length > 1;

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

        <div className="relative mt-4">
          <button
            type="button"
            disabled={!hasMultipleOrgs || switchTenant.isPending}
            onClick={() => hasMultipleOrgs && setOrgMenuOpen((prev) => !prev)}
            className={cn(
              "flex w-full items-center justify-between gap-2 rounded-lg bg-slate-800/90 px-3 py-2 text-left transition-colors",
              hasMultipleOrgs && "cursor-pointer hover:bg-slate-800"
            )}
            aria-label="Chuyển đổi Organization"
            aria-expanded={orgMenuOpen}
          >
            <span className="truncate text-xs font-semibold text-slate-100">
              {session.tenant.name}
            </span>
            <div className="flex shrink-0 items-center gap-1">
              <span className="rounded bg-slate-700 px-1.5 py-0.5 text-[10px] font-medium text-slate-300">
                {session.role}
              </span>
              {hasMultipleOrgs && (
                <ChevronsUpDown className="h-3.5 w-3.5 text-slate-400" aria-hidden="true" />
              )}
            </div>
          </button>

          {orgMenuOpen && hasMultipleOrgs && (
            <div className="absolute left-0 right-0 z-40 mt-1.5 rounded-lg border border-slate-700 bg-slate-900 p-1 shadow-xl">
              <p className="px-2 py-1 text-[10px] font-semibold uppercase tracking-wider text-slate-400">
                Chuyển Organization
              </p>
              {organizations.map((org) => (
                <button
                  key={org.tenantId}
                  type="button"
                  disabled={org.current || switchTenant.isPending}
                  onClick={() => {
                    setOrgMenuOpen(false);
                    if (!org.current) {
                      switchTenant.mutate(org.tenantId);
                    }
                  }}
                  className={cn(
                    "flex w-full items-center justify-between gap-2 rounded-md px-2 py-1.5 text-left text-xs transition-colors",
                    org.current
                      ? "bg-slate-800 text-white"
                      : "text-slate-300 hover:bg-slate-800/70 hover:text-white"
                  )}
                >
                  <div className="min-w-0">
                    <p className="truncate font-medium">{org.tenantName}</p>
                    <p className="text-[10px] text-slate-400">{org.role}</p>
                  </div>
                  {org.current && <Check className="h-3.5 w-3.5 shrink-0 text-blue-400" />}
                </button>
              ))}
            </div>
          )}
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
            <NotificationBell />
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

function NotificationBell() {
  const [open, setOpen] = useState(false);
  const { data: notifications = [] } = useNotifications(true);
  const markRead = useMarkNotificationRead();
  const unreadCount = notifications.filter((n) => !n.read).length;

  return (
    <div className="relative">
      <button
        type="button"
        onClick={() => setOpen((prev) => !prev)}
        aria-label="Thông báo"
        className="relative inline-flex h-9 w-9 cursor-pointer items-center justify-center rounded-lg border border-slate-200 bg-white text-slate-600 hover:bg-slate-50 hover:text-slate-900"
      >
        <Bell className="h-4 w-4" aria-hidden="true" />
        {unreadCount > 0 && (
          <span className="absolute -right-1 -top-1 inline-flex min-w-[18px] items-center justify-center rounded-full bg-blue-600 px-1 text-[10px] font-semibold tabular-nums text-white">
            {unreadCount}
          </span>
        )}
      </button>

      {open && (
        <div className="absolute right-0 z-50 mt-2 w-80 rounded-xl border border-slate-200 bg-white shadow-lg">
          <div className="flex items-center justify-between border-b border-slate-200 px-3.5 py-2.5">
            <span className="text-xs font-semibold text-slate-900">
              Thông báo ({unreadCount} chưa đọc)
            </span>
            <button
              type="button"
              onClick={() => setOpen(false)}
              aria-label="Đóng thông báo"
              className="text-slate-400 hover:text-slate-700"
            >
              <X className="h-3.5 w-3.5" />
            </button>
          </div>
          <div className="max-h-72 overflow-y-auto divide-y divide-slate-100">
            {notifications.length === 0 ? (
              <p className="px-3.5 py-6 text-center text-xs text-slate-500">
                Chưa có thông báo nào.
              </p>
            ) : (
              notifications.slice(0, 10).map((item) => (
                <button
                  key={item.id}
                  type="button"
                  onClick={() => {
                    if (!item.read) markRead.mutate(item.id);
                  }}
                  className={cn(
                    "w-full px-3.5 py-2.5 text-left transition-colors hover:bg-slate-50",
                    !item.read && "bg-blue-50/40"
                  )}
                >
                  <div className="flex items-start justify-between gap-2">
                    <p className="text-xs font-medium text-slate-900">{item.title}</p>
                    {!item.read && (
                      <span className="mt-1 h-2 w-2 shrink-0 rounded-full bg-blue-600" />
                    )}
                  </div>
                  {item.message && (
                    <p className="mt-0.5 text-[11px] text-slate-500">{item.message}</p>
                  )}
                </button>
              ))
            )}
          </div>
        </div>
      )}
    </div>
  );
}
