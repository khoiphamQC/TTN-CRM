"use client";

import { useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { zodResolver } from "@hookform/resolvers/zod";
import { useForm } from "react-hook-form";
import { AlertCircle, Check, Copy, Link2, Shield, Trash2, Users } from "lucide-react";
import { ApiError } from "@/lib/api-client";
import { useCurrentUser, useLogout } from "@/features/auth/use-auth";
import {
  createInvitationFormSchema,
  type CreateInvitationFormValues,
  type RoleType,
} from "@/features/members/schemas";
import {
  useCreateInvitation,
  useMembers,
  usePendingInvitations,
  useRevokeInvitation,
  useUpdateMember,
} from "@/features/members/use-members";
import { AppShell } from "@/components/layout/app-shell";
import { RbacMatrixPanel } from "@/components/members/rbac-matrix-panel";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Skeleton } from "@/components/ui/skeleton";

const roleLabels: Record<RoleType, string> = {
  ORG_ADMIN: "Org Admin",
  SALES_MANAGER: "Sales Manager",
  SALES_REP: "Sales Rep",
  PRESALES: "Presales",
  DELIVERY: "Delivery",
};

export default function MembersPage() {
  const router = useRouter();
  const { data: session, isLoading: sessionLoading, isError: sessionError } =
    useCurrentUser();
  const logout = useLogout();

  const isOrgAdmin = session?.role === "ORG_ADMIN";
  const canViewRbac =
    session?.role === "ORG_ADMIN" || session?.role === "SALES_MANAGER";
  const membersQuery = useMembers(Boolean(session));
  const invitationsQuery = usePendingInvitations(Boolean(session && isOrgAdmin));
  const updateMember = useUpdateMember();
  const createInvitation = useCreateInvitation();
  const revokeInvitation = useRevokeInvitation();

  const [activeTab, setActiveTab] = useState<"members" | "rbac">("members");
  const [generatedLink, setGeneratedLink] = useState<string | null>(null);
  const [copied, setCopied] = useState(false);
  const [memberError, setMemberError] = useState<string | null>(null);

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors },
  } = useForm<CreateInvitationFormValues>({
    resolver: zodResolver(createInvitationFormSchema),
    defaultValues: { email: "", role: "SALES_REP" },
  });

  useEffect(() => {
    if (!sessionLoading && (sessionError || !session)) {
      router.replace("/login");
    }
  }, [sessionLoading, sessionError, session, router]);

  if (sessionLoading || !session) {
    return (
      <div className="min-h-screen bg-slate-50 p-6">
        <Skeleton className="h-8 w-56" />
        <Skeleton className="mt-6 h-72 w-full rounded-xl" />
      </div>
    );
  }

  const onCreateInvite = (values: CreateInvitationFormValues) => {
    setGeneratedLink(null);
    setCopied(false);
    createInvitation.mutate(values, {
      onSuccess: (created) => {
        const origin =
          typeof window !== "undefined" ? window.location.origin : "";
        setGeneratedLink(`${origin}/invite?token=${created.rawToken}`);
        reset({ email: "", role: values.role });
      },
    });
  };

  const handleRoleChange = (membershipId: string, role: RoleType) => {
    setMemberError(null);
    updateMember.mutate(
      { membershipId, role },
      {
        onError: (err) => {
          setMemberError(
            err instanceof ApiError
              ? err.message
              : "Không thể cập nhật vai trò thành viên."
          );
        },
      }
    );
  };

  const handleToggleStatus = (
    membershipId: string,
    currentStatus: "ACTIVE" | "INACTIVE"
  ) => {
    setMemberError(null);
    const nextStatus = currentStatus === "ACTIVE" ? "INACTIVE" : "ACTIVE";
    updateMember.mutate(
      { membershipId, status: nextStatus },
      {
        onError: (err) => {
          setMemberError(
            err instanceof ApiError
              ? err.message
              : "Không thể cập nhật trạng thái thành viên."
          );
        },
      }
    );
  };

  const handleCopyLink = async () => {
    if (!generatedLink) return;
    await navigator.clipboard.writeText(generatedLink);
    setCopied(true);
    setTimeout(() => setCopied(false), 2000);
  };

  const inviteError =
    createInvitation.error instanceof ApiError
      ? createInvitation.error.message
      : createInvitation.error
        ? "Không thể tạo lời mời."
        : null;

  return (
    <AppShell
      session={session}
      pageTitle="Thành viên & Invite"
      onLogout={() => logout.mutate()}
      isLoggingOut={logout.isPending}
    >
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-xl font-bold tracking-tight text-slate-900">
            Thành viên Organization
          </h1>
          <p className="mt-1 text-sm text-slate-600">
            Quản lý danh sách nhân sự và phân quyền theo 5 vai trò cố định trong{" "}
            {session.tenant.name}.
          </p>
        </div>
        <Badge tone="neutral">
          {membersQuery.data?.length ?? 0} thành viên
        </Badge>
      </div>

      {canViewRbac && (
        <div
          role="tablist"
          aria-label="Quản lý thành viên và phân quyền"
          className="mt-5 inline-flex rounded-lg border border-slate-200 bg-slate-100 p-1"
        >
          <button
            type="button"
            role="tab"
            aria-selected={activeTab === "members"}
            onClick={() => setActiveTab("members")}
            className={`inline-flex items-center gap-1.5 rounded-md px-3 py-1.5 text-xs font-medium transition-colors ${
              activeTab === "members"
                ? "bg-white text-slate-900 shadow-xs"
                : "text-slate-600 hover:text-slate-900"
            }`}
          >
            <Users className="h-3.5 w-3.5" aria-hidden="true" />
            Thành viên &amp; Invite
          </button>
          <button
            type="button"
            role="tab"
            aria-selected={activeTab === "rbac"}
            onClick={() => setActiveTab("rbac")}
            className={`inline-flex items-center gap-1.5 rounded-md px-3 py-1.5 text-xs font-medium transition-colors ${
              activeTab === "rbac"
                ? "bg-white text-slate-900 shadow-xs"
                : "text-slate-600 hover:text-slate-900"
            }`}
          >
            <Shield className="h-3.5 w-3.5" aria-hidden="true" />
            Phân quyền (RBAC Matrix)
          </button>
        </div>
      )}

      {activeTab === "rbac" && canViewRbac ? (
        <div className="mt-5">
          <RbacMatrixPanel canEdit={isOrgAdmin} />
        </div>
      ) : (
        <>
      {memberError && (
        <div
          role="alert"
          className="mt-4 flex items-start gap-2 rounded-lg border border-rose-200 bg-rose-50 px-3.5 py-2.5 text-sm text-rose-700"
        >
          <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
          <span>{memberError}</span>
        </div>
      )}

      <div className="mt-6 grid gap-6 lg:grid-cols-12">
        {/* Members Table */}
        <section
          className={`rounded-xl border border-slate-200 bg-white overflow-hidden ${
            isOrgAdmin ? "lg:col-span-7" : "lg:col-span-12"
          }`}
        >
          <div className="border-b border-slate-200 px-5 py-4">
            <h2 className="text-sm font-semibold text-slate-900">
              Danh sách thành viên
            </h2>
          </div>

          {membersQuery.isLoading ? (
            <div className="space-y-3 p-5">
              <Skeleton className="h-10 w-full" />
              <Skeleton className="h-10 w-full" />
              <Skeleton className="h-10 w-full" />
            </div>
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full text-left text-sm">
                <thead className="bg-slate-50 text-xs font-medium text-slate-500">
                  <tr>
                    <th className="px-5 py-3">Thành viên</th>
                    <th className="px-5 py-3">Vai trò</th>
                    <th className="px-5 py-3">Trạng thái</th>
                    {isOrgAdmin && (
                      <th className="px-5 py-3 text-right">Thao tác</th>
                    )}
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-200">
                  {membersQuery.data?.map((member) => (
                    <tr key={member.membershipId}>
                      <td className="px-5 py-3.5">
                        <p className="font-medium text-slate-900">
                          {member.fullName}
                        </p>
                        <p className="text-xs text-slate-500">{member.email}</p>
                      </td>
                      <td className="px-5 py-3.5">
                        {isOrgAdmin ? (
                          <select
                            aria-label={`Vai trò của ${member.fullName}`}
                            value={member.role}
                            onChange={(e) =>
                              handleRoleChange(
                                member.membershipId,
                                e.target.value as RoleType
                              )
                            }
                            disabled={updateMember.isPending}
                            className="h-8 rounded-md border border-slate-300 bg-white px-2 text-xs font-medium text-slate-800 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600"
                          >
                            {Object.entries(roleLabels).map(([val, lbl]) => (
                              <option key={val} value={val}>
                                {lbl}
                              </option>
                            ))}
                          </select>
                        ) : (
                          <Badge tone="brand">{roleLabels[member.role]}</Badge>
                        )}
                      </td>
                      <td className="px-5 py-3.5">
                        <Badge
                          tone={
                            member.status === "ACTIVE" ? "success" : "neutral"
                          }
                        >
                          {member.status}
                        </Badge>
                      </td>
                      {isOrgAdmin && (
                        <td className="px-5 py-3.5 text-right">
                          <Button
                            variant="ghost"
                            onClick={() =>
                              handleToggleStatus(
                                member.membershipId,
                                member.status
                              )
                            }
                            disabled={updateMember.isPending}
                            className="h-8 px-2.5 text-xs"
                          >
                            {member.status === "ACTIVE"
                              ? "Vô hiệu hóa"
                              : "Kích hoạt"}
                          </Button>
                        </td>
                      )}
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </section>

        {/* Invite Management (ORG_ADMIN only) */}
        {isOrgAdmin && (
          <div className="space-y-6 lg:col-span-5">
            <section className="rounded-xl border border-slate-200 bg-white p-5">
              <h2 className="text-sm font-semibold text-slate-900">
                Tạo Invite Link (hạn 7 ngày)
              </h2>
              <p className="mt-1 text-xs text-slate-500">
                Link mời chỉ sử dụng 1 lần. Sao chép và gửi nội bộ cho thành
                viên mới.
              </p>

              <form
                onSubmit={handleSubmit(onCreateInvite)}
                className="mt-4 space-y-3.5"
                noValidate
              >
                {inviteError && (
                  <div
                    role="alert"
                    className="rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-xs text-rose-700"
                  >
                    {inviteError}
                  </div>
                )}

                <div>
                  <label
                    htmlFor="invite-email"
                    className="mb-1 block text-xs font-medium text-slate-700"
                  >
                    Email người nhận
                  </label>
                  <Input
                    id="invite-email"
                    type="email"
                    placeholder="sales@company.com"
                    hasError={Boolean(errors.email)}
                    {...register("email")}
                  />
                  {errors.email && (
                    <p className="mt-1 text-xs text-rose-600">
                      {errors.email.message}
                    </p>
                  )}
                </div>

                <div>
                  <label
                    htmlFor="invite-role"
                    className="mb-1 block text-xs font-medium text-slate-700"
                  >
                    Vai trò trong Organization
                  </label>
                  <select
                    id="invite-role"
                    {...register("role")}
                    className="h-10 w-full rounded-lg border border-slate-300 bg-white px-3 text-sm text-slate-900 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600"
                  >
                    {Object.entries(roleLabels).map(([val, lbl]) => (
                      <option key={val} value={val}>
                        {lbl}
                      </option>
                    ))}
                  </select>
                </div>

                <Button
                  type="submit"
                  isLoading={createInvitation.isPending}
                  className="w-full"
                >
                  <Link2 className="h-4 w-4" aria-hidden="true" />
                  Tạo Invite Link
                </Button>
              </form>

              {generatedLink && (
                <div className="mt-4 rounded-lg border border-blue-200 bg-blue-50/70 p-3">
                  <p className="text-xs font-semibold text-blue-900">
                    Link mời sẵn sàng chia sẻ:
                  </p>
                  <p className="mt-1 break-all font-mono text-xs text-blue-800">
                    {generatedLink}
                  </p>
                  <Button
                    variant="secondary"
                    onClick={() => void handleCopyLink()}
                    className="mt-2.5 h-8 px-3 text-xs"
                  >
                    {copied ? (
                      <>
                        <Check className="h-3.5 w-3.5 text-emerald-600" />
                        Đã sao chép
                      </>
                    ) : (
                      <>
                        <Copy className="h-3.5 w-3.5" />
                        Sao chép link
                      </>
                    )}
                  </Button>
                </div>
              )}
            </section>

            <section className="rounded-xl border border-slate-200 bg-white overflow-hidden">
              <div className="border-b border-slate-200 px-5 py-3.5">
                <h2 className="text-sm font-semibold text-slate-900">
                  Lời mời đang chờ ({invitationsQuery.data?.length ?? 0})
                </h2>
              </div>

              {invitationsQuery.data && invitationsQuery.data.length > 0 ? (
                <ul className="divide-y divide-slate-200">
                  {invitationsQuery.data.map((inv) => (
                    <li
                      key={inv.id}
                      className="flex items-center justify-between gap-3 px-5 py-3"
                    >
                      <div className="min-w-0">
                        <p className="truncate text-sm font-medium text-slate-900">
                          {inv.email}
                        </p>
                        <p className="text-xs text-slate-500">
                          {roleLabels[inv.role]} • Hết hạn{" "}
                          {new Date(inv.expiresAt).toLocaleDateString("vi-VN")}
                        </p>
                      </div>
                      <Button
                        variant="ghost"
                        aria-label={`Thu hồi lời mời ${inv.email}`}
                        onClick={() => revokeInvitation.mutate(inv.id)}
                        disabled={revokeInvitation.isPending}
                        className="h-8 px-2 text-rose-600 hover:bg-rose-50 hover:text-rose-700"
                      >
                        <Trash2 className="h-4 w-4" aria-hidden="true" />
                      </Button>
                    </li>
                  ))}
                </ul>
              ) : (
                <p className="px-5 py-4 text-xs text-slate-500">
                  Chưa có lời mời nào đang chờ xác nhận.
                </p>
              )}
            </section>
          </div>
        )}
      </div>
        </>
      )}
    </AppShell>
  );
}
