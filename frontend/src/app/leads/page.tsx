"use client";

import { useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { zodResolver } from "@hookform/resolvers/zod";
import { useForm } from "react-hook-form";
import { AlertCircle, ArrowRight, Plus, Search, X } from "lucide-react";
import { ApiError } from "@/lib/api-client";
import { useCurrentUser, useLogout } from "@/features/auth/use-auth";
import {
  convertLeadFormSchema,
  createLeadFormSchema,
  type ConvertLeadFormValues,
  type CreateLeadFormValues,
  type LeadItem,
  type LeadStatusType,
} from "@/features/crm/schemas";
import {
  useAccounts,
  useConvertLead,
  useCreateLead,
  useLeads,
  useUpdateLeadStatus,
} from "@/features/crm/use-crm";
import { AppShell } from "@/components/layout/app-shell";
import { EmailMeetingComposer } from "@/components/activities/email-meeting-composer";
import { CustomFieldsPanel } from "@/components/custom-fields/custom-fields-panel";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Skeleton } from "@/components/ui/skeleton";

const statusTabs: { value: LeadStatusType | "ALL"; label: string }[] = [
  { value: "ALL", label: "Tất cả" },
  { value: "NEW", label: "New" },
  { value: "CONTACTED", label: "Contacted" },
  { value: "QUALIFIED", label: "Qualified" },
  { value: "CONVERTED", label: "Converted" },
  { value: "DISQUALIFIED", label: "Disqualified" },
];

const statusTone: Record<
  LeadStatusType,
  "brand" | "warning" | "success" | "danger" | "neutral"
> = {
  NEW: "brand",
  CONTACTED: "warning",
  QUALIFIED: "brand",
  CONVERTED: "success",
  DISQUALIFIED: "danger",
};

export default function LeadsPage() {
  const router = useRouter();
  const { data: session, isLoading: sessionLoading, isError: sessionError } =
    useCurrentUser();
  const logout = useLogout();

  const [statusFilter, setStatusFilter] = useState<LeadStatusType | "ALL">("ALL");
  const [search, setSearch] = useState("");
  const [drawerMode, setDrawerMode] = useState<"create" | "convert" | null>(null);
  const [selectedLead, setSelectedLead] = useState<LeadItem | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);

  const canAccessLeads =
    session?.role === "ORG_ADMIN" ||
    session?.role === "SALES_MANAGER" ||
    session?.role === "SALES_REP";

  const leadsQuery = useLeads(
    statusFilter,
    search,
    Boolean(session && canAccessLeads)
  );
  const accountsQuery = useAccounts(Boolean(session && drawerMode === "convert"));
  const createLead = useCreateLead();
  const updateStatus = useUpdateLeadStatus();
  const convertLead = useConvertLead();

  const createForm = useForm<CreateLeadFormValues>({
    resolver: zodResolver(createLeadFormSchema),
    defaultValues: { fullName: "", companyName: "", email: "", phone: "", source: "Website" },
  });

  const convertForm = useForm<ConvertLeadFormValues>({
    resolver: zodResolver(convertLeadFormSchema),
  });

  useEffect(() => {
    if (!sessionLoading && (sessionError || !session)) {
      router.replace("/login");
    }
  }, [sessionLoading, sessionError, session, router]);

  if (sessionLoading || !session) {
    return (
      <div className="min-h-screen bg-slate-50 p-6">
        <Skeleton className="h-8 w-48" />
        <Skeleton className="mt-6 h-80 w-full rounded-xl" />
      </div>
    );
  }

  const openConvertDrawer = (lead: LeadItem) => {
    setSelectedLead(lead);
    setActionError(null);
    convertForm.reset({
      existingAccountId: "",
      accountName: lead.companyName ?? `${lead.fullName} Company`,
      contactFullName: lead.fullName,
      contactEmail: lead.email ?? "",
      contactPhone: lead.phone ?? "",
      contactJobTitle: "",
      opportunityTitle: `${lead.companyName || lead.fullName} — Project`,
      estimatedValue: "",
    });
    setDrawerMode("convert");
  };

  const handleCreateLead = (values: CreateLeadFormValues) => {
    setActionError(null);
    createLead.mutate(values, {
      onSuccess: () => {
        createForm.reset();
        setDrawerMode(null);
      },
      onError: (err) => {
        setActionError(err instanceof ApiError ? err.message : "Không thể tạo Lead.");
      },
    });
  };

  const handleConvertLead = (values: ConvertLeadFormValues) => {
    if (!selectedLead) return;
    setActionError(null);
    convertLead.mutate(
      { leadId: selectedLead.id, values },
      {
        onSuccess: () => {
          setDrawerMode(null);
          setSelectedLead(null);
        },
        onError: (err) => {
          setActionError(err instanceof ApiError ? err.message : "Không thể convert Lead.");
        },
      }
    );
  };

  return (
    <AppShell
      session={session}
      pageTitle="Leads"
      onLogout={() => logout.mutate()}
      isLoggingOut={logout.isPending}
    >
      {!canAccessLeads ? (
        <div className="rounded-xl border border-slate-200 bg-white p-8 text-center">
          <h1 className="text-base font-semibold text-slate-900">
            Không có quyền truy cập Leads
          </h1>
          <p className="mt-1 text-sm text-slate-500">
            Vai trò {session.role} không nằm trong phạm vi quản lý Lead.
          </p>
        </div>
      ) : (
        <>
          <div className="flex flex-wrap items-center justify-between gap-4">
            <div>
              <h1 className="text-xl font-bold tracking-tight text-slate-900">
                Leads
              </h1>
              <p className="mt-0.5 text-sm text-slate-600">
                Tiếp nhận, phân loại và chuyển đổi Lead thành Account, Contact &amp; Opportunity.
              </p>
            </div>
            <Button onClick={() => { setActionError(null); setDrawerMode("create"); }}>
              <Plus className="h-4 w-4" aria-hidden="true" />
              Tạo Lead
            </Button>
          </div>

          {actionError && (
            <div
              role="alert"
              className="mt-4 flex items-start gap-2 rounded-lg border border-rose-200 bg-rose-50 px-3.5 py-2.5 text-sm text-rose-700"
            >
              <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
              <span>{actionError}</span>
            </div>
          )}

          {/* Filter Toolbar (Twenty-style clean bar) */}
          <div className="mt-5 flex flex-wrap items-center justify-between gap-3">
            <div className="flex flex-wrap gap-1.5">
              {statusTabs.map((tab) => (
                <button
                  key={tab.value}
                  type="button"
                  onClick={() => setStatusFilter(tab.value)}
                  className={`cursor-pointer rounded-md px-2.5 py-1.5 text-xs font-medium transition-colors ${statusFilter === tab.value
                      ? "bg-slate-900 text-white"
                      : "bg-white text-slate-600 border border-slate-200 hover:bg-slate-50"
                    }`}
                >
                  {tab.label}
                </button>
              ))}
            </div>

            <div className="relative w-full sm:w-64">
              <Search
                className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400"
                aria-hidden="true"
              />
              <input
                type="search"
                value={search}
                onChange={(e) => setSearch(e.target.value)}
                placeholder="Tìm tên, công ty, email..."
                className="h-9 w-full rounded-lg border border-slate-300 bg-white pl-9 pr-3 text-sm text-slate-900 placeholder:text-slate-400 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600"
              />
            </div>
          </div>

          {/* High-Density Data Table */}
          <div className="mt-4 overflow-hidden rounded-xl border border-slate-200 bg-white">
            {leadsQuery.isLoading ? (
              <div className="space-y-3 p-5">
                <Skeleton className="h-10 w-full" />
                <Skeleton className="h-10 w-full" />
                <Skeleton className="h-10 w-full" />
              </div>
            ) : leadsQuery.data && leadsQuery.data.length > 0 ? (
              <div className="overflow-x-auto">
                <table className="w-full text-left text-sm">
                  <thead className="border-b border-slate-200 bg-slate-50 text-xs font-medium text-slate-500">
                    <tr>
                      <th className="px-4 py-2.5">Lead</th>
                      <th className="px-4 py-2.5">Công ty</th>
                      <th className="px-4 py-2.5">Liên hệ</th>
                      <th className="px-4 py-2.5">Nguồn</th>
                      <th className="px-4 py-2.5">Trạng thái</th>
                      <th className="px-4 py-2.5 text-right">Thao tác</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-200">
                    {leadsQuery.data.map((lead) => {
                      const editable =
                        lead.status !== "CONVERTED" &&
                        lead.status !== "DISQUALIFIED";
                      return (
                        <tr key={lead.id} className="hover:bg-slate-50/70">
                          <td className="px-4 py-3">
                            <div className="flex items-center gap-2.5">
                              <span className="flex h-7 w-7 shrink-0 items-center justify-center rounded-md bg-blue-50 text-xs font-semibold text-blue-700">
                                {lead.fullName.charAt(0).toUpperCase()}
                              </span>
                              <span className="font-medium text-slate-900">
                                {lead.fullName}
                              </span>
                            </div>
                          </td>
                          <td className="px-4 py-3 text-slate-700">
                            {lead.companyName ?? "—"}
                          </td>
                          <td className="px-4 py-3 text-xs text-slate-600">
                            <div>{lead.email ?? "—"}</div>
                            {lead.phone && (
                              <div className="text-slate-400">{lead.phone}</div>
                            )}
                          </td>
                          <td className="px-4 py-3 text-xs text-slate-600">
                            {lead.source ?? "—"}
                          </td>
                          <td className="px-4 py-3">
                            {editable ? (
                              <select
                                aria-label={`Trạng thái của ${lead.fullName}`}
                                value={lead.status}
                                onChange={(e) =>
                                  updateStatus.mutate({
                                    leadId: lead.id,
                                    status: e.target.value as LeadStatusType,
                                  })
                                }
                                className="h-7 rounded-md border border-slate-200 bg-white px-2 text-xs font-medium text-slate-800"
                              >
                                <option value="NEW">NEW</option>
                                <option value="CONTACTED">CONTACTED</option>
                                <option value="QUALIFIED">QUALIFIED</option>
                                <option value="DISQUALIFIED">DISQUALIFIED</option>
                              </select>
                            ) : (
                              <Badge tone={statusTone[lead.status]}>
                                {lead.status}
                              </Badge>
                            )}
                          </td>
                          <td className="px-4 py-3 text-right">
                            {editable ? (
                              <button
                                type="button"
                                onClick={() => openConvertDrawer(lead)}
                                className="inline-flex cursor-pointer items-center gap-1 rounded-md px-2.5 py-1 text-xs font-semibold text-blue-600 hover:bg-blue-50"
                              >
                                Convert
                                <ArrowRight className="h-3.5 w-3.5" aria-hidden="true" />
                              </button>
                            ) : (
                              <span className="text-xs text-slate-400">
                                Read-only
                              </span>
                            )}
                          </td>
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
              </div>
            ) : (
              <div className="p-10 text-center">
                <p className="text-sm font-medium text-slate-900">
                  Chưa có Lead nào phù hợp
                </p>
                <p className="mt-1 text-xs text-slate-500">
                  Tạo Lead mới để bắt đầu quy trình bán hàng và chuyển đổi sang Opportunity.
                </p>
              </div>
            )}
          </div>
        </>
      )}

      {/* Side Drawer (Create / Atomic Convert) */}
      {drawerMode && (
        <div className="fixed inset-0 z-50 flex justify-end">
          <div
            className="fixed inset-0 bg-slate-900/35"
            onClick={() => setDrawerMode(null)}
            aria-hidden="true"
          />
          <aside className="relative z-10 flex h-full w-full max-w-md flex-col border-l border-slate-200 bg-white">
            <div className="flex items-center justify-between border-b border-slate-200 px-6 py-4">
              <h2 className="text-base font-semibold text-slate-900">
                {drawerMode === "create"
                  ? "Tạo Lead mới"
                  : `Convert Lead: ${selectedLead?.fullName}`}
              </h2>
              <button
                type="button"
                aria-label="Đóng bảng"
                onClick={() => setDrawerMode(null)}
                className="cursor-pointer rounded-md p-1 text-slate-400 hover:bg-slate-100 hover:text-slate-700"
              >
                <X className="h-5 w-5" aria-hidden="true" />
              </button>
            </div>

            {drawerMode === "create" ? (
              <form
                onSubmit={createForm.handleSubmit(handleCreateLead)}
                className="flex-1 space-y-4 overflow-y-auto p-6"
              >
                <div>
                  <label className="mb-1 block text-xs font-medium text-slate-700">
                    Họ tên *
                  </label>
                  <Input
                    placeholder="John Doe"
                    hasError={Boolean(createForm.formState.errors.fullName)}
                    {...createForm.register("fullName")}
                  />
                  {createForm.formState.errors.fullName && (
                    <p className="mt-1 text-xs text-rose-600">
                      {createForm.formState.errors.fullName.message}
                    </p>
                  )}
                </div>
                <div>
                  <label className="mb-1 block text-xs font-medium text-slate-700">
                    Công ty
                  </label>
                  <Input placeholder="Acme Corp" {...createForm.register("companyName")} />
                </div>
                <div>
                  <label className="mb-1 block text-xs font-medium text-slate-700">
                    Email
                  </label>
                  <Input
                    type="email"
                    placeholder="cto@acme.io"
                    hasError={Boolean(createForm.formState.errors.email)}
                    {...createForm.register("email")}
                  />
                </div>
                <div>
                  <label className="mb-1 block text-xs font-medium text-slate-700">
                    Số điện thoại
                  </label>
                  <Input placeholder="+84 901 234 567" {...createForm.register("phone")} />
                </div>
                <div>
                  <label className="mb-1 block text-xs font-medium text-slate-700">
                    Nguồn
                  </label>
                  <Input placeholder="Website / Referral" {...createForm.register("source")} />
                </div>
                <div className="flex justify-end gap-2 pt-4">
                  <Button variant="secondary" onClick={() => setDrawerMode(null)}>
                    Hủy
                  </Button>
                  <Button type="submit" isLoading={createLead.isPending}>
                    Lưu Lead
                  </Button>
                </div>
              </form>
            ) : (
              <form
                onSubmit={convertForm.handleSubmit(handleConvertLead)}
                className="flex-1 space-y-4 overflow-y-auto p-6"
              >
                <p className="text-xs text-slate-500">
                  Tạo đồng thời Account, Contact chính và Opportunity (Stage NEW) trong 1 transaction.
                </p>

                <div>
                  <label className="mb-1 block text-xs font-medium text-slate-700">
                    Chọn Account có sẵn (tùy chọn)
                  </label>
                  <select
                    {...convertForm.register("existingAccountId")}
                    className="h-10 w-full rounded-lg border border-slate-300 bg-white px-3 text-sm text-slate-900"
                  >
                    <option value="">— Tạo Account mới bên dưới —</option>
                    {accountsQuery.data?.map((acc) => (
                      <option key={acc.id} value={acc.id}>
                        {acc.name}
                      </option>
                    ))}
                  </select>
                </div>

                <div>
                  <label className="mb-1 block text-xs font-medium text-slate-700">
                    Tên Account mới
                  </label>
                  <Input {...convertForm.register("accountName")} />
                </div>

                <div>
                  <label className="mb-1 block text-xs font-medium text-slate-700">
                    Tên Contact chính *
                  </label>
                  <Input
                    hasError={Boolean(convertForm.formState.errors.contactFullName)}
                    {...convertForm.register("contactFullName")}
                  />
                </div>

                <div>
                  <label className="mb-1 block text-xs font-medium text-slate-700">
                    Tên Opportunity *
                  </label>
                  <Input
                    hasError={Boolean(convertForm.formState.errors.opportunityTitle)}
                    {...convertForm.register("opportunityTitle")}
                  />
                </div>

                <div>
                  <label className="mb-1 block text-xs font-medium text-slate-700">
                    Giá trị dự kiến (USD)
                  </label>
                  <Input
                    type="number"
                    min="0"
                    step="0.01"
                    placeholder="45000"
                    {...convertForm.register("estimatedValue")}
                  />
                </div>

                <div className="flex justify-end gap-2 pt-4">
                  <Button variant="secondary" onClick={() => setDrawerMode(null)}>
                    Hủy
                  </Button>
                  <Button type="submit" isLoading={convertLead.isPending}>
                    Xác nhận Convert
                  </Button>
                </div>

                {selectedLead && (
                  <>
                    <CustomFieldsPanel
                      entityType="LEAD"
                      entityId={selectedLead.id}
                      readOnly={
                        selectedLead.status === "CONVERTED" ||
                        selectedLead.status === "DISQUALIFIED"
                      }
                    />
                    <div className="mt-4 border-t border-slate-200 pt-4">
                      <p className="mb-2 text-xs font-semibold text-slate-800">
                        Liên hệ nhanh &amp; Lịch họp
                      </p>
                      <EmailMeetingComposer
                        entityType="LEAD"
                        entityId={selectedLead.id}
                        defaultRecipientEmail={selectedLead.email}
                      />
                    </div>
                  </>
                )}
              </form>
            )}
          </aside>
        </div>
      )}
    </AppShell>
  );
}
