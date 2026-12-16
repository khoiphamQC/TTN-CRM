"use client";

import { useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { zodResolver } from "@hookform/resolvers/zod";
import { useForm } from "react-hook-form";
import { AlertCircle, Building2, Plus, X } from "lucide-react";
import { ApiError } from "@/lib/api-client";
import { useCurrentUser, useLogout } from "@/features/auth/use-auth";
import {
  createAccountFormSchema,
  createContactFormSchema,
  type CreateAccountFormValues,
  type CreateContactFormValues,
} from "@/features/crm/schemas";
import {
  useAccountDetail,
  useAccounts,
  useAddContact,
  useCreateAccount,
} from "@/features/crm/use-crm";
import { AppShell } from "@/components/layout/app-shell";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Skeleton } from "@/components/ui/skeleton";

export default function AccountsPage() {
  const router = useRouter();
  const { data: session, isLoading: sessionLoading, isError: sessionError } =
    useCurrentUser();
  const logout = useLogout();

  const [selectedAccountId, setSelectedAccountId] = useState<string | null>(null);
  const [showCreateDrawer, setShowCreateDrawer] = useState(false);
  const [actionError, setActionError] = useState<string | null>(null);

  const accountsQuery = useAccounts(Boolean(session));
  const detailQuery = useAccountDetail(selectedAccountId);
  const createAccount = useCreateAccount();
  const addContact = useAddContact();

  const canWrite =
    session?.role === "ORG_ADMIN" ||
    session?.role === "SALES_MANAGER" ||
    session?.role === "SALES_REP";

  const accountForm = useForm<CreateAccountFormValues>({
    resolver: zodResolver(createAccountFormSchema),
  });
  const contactForm = useForm<CreateContactFormValues>({
    resolver: zodResolver(createContactFormSchema),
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

  const handleCreateAccount = (values: CreateAccountFormValues) => {
    setActionError(null);
    createAccount.mutate(values, {
      onSuccess: () => {
        accountForm.reset();
        setShowCreateDrawer(false);
      },
      onError: (err) => {
        setActionError(
          err instanceof ApiError ? err.message : "Không thể tạo Account."
        );
      },
    });
  };

  const handleAddContact = (values: CreateContactFormValues) => {
    if (!selectedAccountId) return;
    setActionError(null);
    addContact.mutate(
      { accountId: selectedAccountId, values },
      {
        onSuccess: () => contactForm.reset(),
        onError: (err) => {
          setActionError(
            err instanceof ApiError ? err.message : "Không thể thêm Contact."
          );
        },
      }
    );
  };

  return (
    <AppShell
      session={session}
      pageTitle="Accounts & Contacts"
      onLogout={() => logout.mutate()}
      isLoggingOut={logout.isPending}
    >
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-xl font-bold tracking-tight text-slate-900">
            Accounts &amp; Contacts
          </h1>
          <p className="mt-0.5 text-sm text-slate-600">
            Quản lý công ty khách hàng và các đầu mối liên hệ kỹ thuật / kinh doanh.
          </p>
        </div>
        {canWrite && (
          <Button onClick={() => setShowCreateDrawer(true)}>
            <Plus className="h-4 w-4" aria-hidden="true" />
            Tạo Account
          </Button>
        )}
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

      <div className="mt-5 overflow-hidden rounded-xl border border-slate-200 bg-white">
        {accountsQuery.isLoading ? (
          <div className="space-y-3 p-5">
            <Skeleton className="h-10 w-full" />
            <Skeleton className="h-10 w-full" />
          </div>
        ) : accountsQuery.data && accountsQuery.data.length > 0 ? (
          <table className="w-full text-left text-sm">
            <thead className="border-b border-slate-200 bg-slate-50 text-xs font-medium text-slate-500">
              <tr>
                <th className="px-4 py-2.5">Công ty</th>
                <th className="px-4 py-2.5">Ngành</th>
                <th className="px-4 py-2.5">Website</th>
                <th className="px-4 py-2.5 text-right">Chi tiết</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-200">
              {accountsQuery.data.map((acc) => (
                <tr key={acc.id} className="hover:bg-slate-50/70">
                  <td className="px-4 py-3 font-medium text-slate-900">
                    <span className="inline-flex items-center gap-2">
                      <Building2 className="h-4 w-4 text-slate-400" aria-hidden="true" />
                      {acc.name}
                    </span>
                  </td>
                  <td className="px-4 py-3 text-slate-600">
                    {acc.industry ?? "—"}
                  </td>
                  <td className="px-4 py-3 text-slate-600">
                    {acc.website ?? "—"}
                  </td>
                  <td className="px-4 py-3 text-right">
                    <button
                      type="button"
                      onClick={() => setSelectedAccountId(acc.id)}
                      className="cursor-pointer text-xs font-semibold text-blue-600 hover:text-blue-700"
                    >
                      Contacts →
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        ) : (
          <div className="p-10 text-center">
            <p className="text-sm font-medium text-slate-900">
              Chưa có Account nào
            </p>
            <p className="mt-1 text-xs text-slate-500">
              Convert một Lead hoặc tạo mới Account để bắt đầu quản lý Contacts.
            </p>
          </div>
        )}
      </div>

      {/* Create Account Drawer */}
      {showCreateDrawer && (
        <div className="fixed inset-0 z-50 flex justify-end">
          <div
            className="fixed inset-0 bg-slate-900/35"
            onClick={() => setShowCreateDrawer(false)}
            aria-hidden="true"
          />
          <aside className="relative z-10 flex h-full w-full max-w-md flex-col border-l border-slate-200 bg-white">
            <div className="flex items-center justify-between border-b border-slate-200 px-6 py-4">
              <h2 className="text-base font-semibold text-slate-900">
                Tạo Account mới
              </h2>
              <button
                type="button"
                onClick={() => setShowCreateDrawer(false)}
                className="cursor-pointer rounded-md p-1 text-slate-400 hover:bg-slate-100"
              >
                <X className="h-5 w-5" aria-hidden="true" />
              </button>
            </div>
            <form
              onSubmit={accountForm.handleSubmit(handleCreateAccount)}
              className="space-y-4 p-6"
            >
              <div>
                <label className="mb-1 block text-xs font-medium text-slate-700">
                  Tên công ty *
                </label>
                <Input
                  placeholder="Acme Corp"
                  hasError={Boolean(accountForm.formState.errors.name)}
                  {...accountForm.register("name")}
                />
              </div>
              <div>
                <label className="mb-1 block text-xs font-medium text-slate-700">
                  Ngành nghề
                </label>
                <Input placeholder="FinTech / SaaS" {...accountForm.register("industry")} />
              </div>
              <div>
                <label className="mb-1 block text-xs font-medium text-slate-700">
                  Website
                </label>
                <Input placeholder="https://acme.io" {...accountForm.register("website")} />
              </div>
              <div className="flex justify-end gap-2 pt-3">
                <Button variant="secondary" onClick={() => setShowCreateDrawer(false)}>
                  Hủy
                </Button>
                <Button type="submit" isLoading={createAccount.isPending}>
                  Lưu Account
                </Button>
              </div>
            </form>
          </aside>
        </div>
      )}

      {/* Account Contacts Drawer */}
      {selectedAccountId && (
        <div className="fixed inset-0 z-50 flex justify-end">
          <div
            className="fixed inset-0 bg-slate-900/35"
            onClick={() => setSelectedAccountId(null)}
            aria-hidden="true"
          />
          <aside className="relative z-10 flex h-full w-full max-w-md flex-col border-l border-slate-200 bg-white">
            <div className="flex items-center justify-between border-b border-slate-200 px-6 py-4">
              <h2 className="text-base font-semibold text-slate-900">
                {detailQuery.data?.account.name ?? "Account Contacts"}
              </h2>
              <button
                type="button"
                onClick={() => setSelectedAccountId(null)}
                className="cursor-pointer rounded-md p-1 text-slate-400 hover:bg-slate-100"
              >
                <X className="h-5 w-5" aria-hidden="true" />
              </button>
            </div>

            <div className="flex-1 space-y-6 overflow-y-auto p-6">
              <div>
                <h3 className="text-xs font-semibold uppercase tracking-wider text-slate-500">
                  Danh sách Contacts
                </h3>
                <ul className="mt-3 divide-y divide-slate-200 rounded-lg border border-slate-200">
                  {detailQuery.data?.contacts.map((c) => (
                    <li key={c.id} className="px-4 py-3">
                      <div className="flex items-center justify-between">
                        <span className="text-sm font-medium text-slate-900">
                          {c.fullName}
                        </span>
                        {c.primary && <Badge tone="brand">Primary</Badge>}
                      </div>
                      <p className="mt-0.5 text-xs text-slate-500">
                        {[c.jobTitle, c.email, c.phone].filter(Boolean).join(" • ") || "Chưa có thông tin thêm"}
                      </p>
                    </li>
                  ))}
                  {detailQuery.data?.contacts.length === 0 && (
                    <li className="px-4 py-4 text-xs text-slate-500">
                      Chưa có Contact nào.
                    </li>
                  )}
                </ul>
              </div>

              {canWrite && (
                <form
                  onSubmit={contactForm.handleSubmit(handleAddContact)}
                  className="space-y-3 border-t border-slate-200 pt-5"
                >
                  <h3 className="text-xs font-semibold uppercase tracking-wider text-slate-500">
                    Thêm Contact mới
                  </h3>
                  <Input
                    placeholder="Họ và tên *"
                    hasError={Boolean(contactForm.formState.errors.fullName)}
                    {...contactForm.register("fullName")}
                  />
                  <Input placeholder="Email" type="email" {...contactForm.register("email")} />
                  <Input placeholder="Chức vụ (VD: CTO)" {...contactForm.register("jobTitle")} />
                  <Button type="submit" isLoading={addContact.isPending} className="w-full">
                    Thêm Contact
                  </Button>
                </form>
              )}
            </div>
          </aside>
        </div>
      )}
    </AppShell>
  );
}
