"use client";

import { Suspense } from "react";
import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { zodResolver } from "@hookform/resolvers/zod";
import { useForm } from "react-hook-form";
import { AlertCircle } from "lucide-react";
import { ApiError } from "@/lib/api-client";
import {
  acceptInvitationFormSchema,
  type AcceptInvitationFormValues,
} from "@/features/members/schemas";
import {
  useAcceptInvitation,
  useInvitationPreview,
} from "@/features/members/use-members";
import { AuthShell } from "@/components/layout/auth-shell";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Skeleton } from "@/components/ui/skeleton";

function InviteAcceptContent() {
  const searchParams = useSearchParams();
  const token = searchParams.get("token") ?? "";
  const previewQuery = useInvitationPreview(token);
  const acceptMutation = useAcceptInvitation();

  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<AcceptInvitationFormValues>({
    resolver: zodResolver(acceptInvitationFormSchema),
  });

  if (!token) {
    return (
      <AuthShell
        title="Thiếu mã lời mời"
        subtitle="Vui lòng kiểm tra lại đường dẫn mời từ Org Admin."
      >
        <Link
          href="/login"
          className="text-sm font-semibold text-blue-600 hover:text-blue-700"
        >
          Quay lại trang Đăng nhập
        </Link>
      </AuthShell>
    );
  }

  if (previewQuery.isLoading) {
    return (
      <AuthShell
        title="Đang kiểm tra lời mời"
        subtitle="Vui lòng chờ trong giây lát..."
      >
        <div className="space-y-3">
          <Skeleton className="h-10 w-full" />
          <Skeleton className="h-10 w-full" />
          <Skeleton className="h-10 w-full" />
        </div>
      </AuthShell>
    );
  }

  if (previewQuery.isError || !previewQuery.data) {
    const errMsg =
      previewQuery.error instanceof ApiError
        ? previewQuery.error.message
        : "Lời mời không hợp lệ hoặc đã hết hạn.";
    return (
      <AuthShell
        title="Không thể sử dụng lời mời"
        subtitle="Liên hệ Org Admin để được cấp lại link mời mới."
      >
        <div
          role="alert"
          className="flex items-start gap-2 rounded-lg border border-rose-200 bg-rose-50 px-3 py-2.5 text-sm text-rose-700"
        >
          <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
          <span>{errMsg}</span>
        </div>
        <div className="mt-4">
          <Link
            href="/login"
            className="text-sm font-semibold text-blue-600 hover:text-blue-700"
          >
            Đi tới trang Đăng nhập
          </Link>
        </div>
      </AuthShell>
    );
  }

  const preview = previewQuery.data;
  const acceptError =
    acceptMutation.error instanceof ApiError
      ? acceptMutation.error.message
      : acceptMutation.error
        ? "Không thể tham gia Organization lúc này."
        : null;

  const onSubmit = (values: AcceptInvitationFormValues) => {
    acceptMutation.mutate({
      token,
      fullName: preview.userExists ? undefined : values.fullName,
      password: values.password,
    });
  };

  return (
    <AuthShell
      title={`Tham gia ${preview.tenantName}`}
      subtitle={`Bạn được mời với email ${preview.email}`}
    >
      <div className="mb-5 flex items-center justify-between rounded-lg border border-slate-200 bg-slate-50 px-3.5 py-2.5">
        <span className="text-xs font-medium text-slate-600">
          Vai trò được cấp
        </span>
        <Badge tone="brand">{preview.role}</Badge>
      </div>

      <form onSubmit={handleSubmit(onSubmit)} className="space-y-4" noValidate>
        {acceptError && (
          <div
            role="alert"
            className="flex items-start gap-2 rounded-lg border border-rose-200 bg-rose-50 px-3 py-2.5 text-sm text-rose-700"
          >
            <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
            <span>{acceptError}</span>
          </div>
        )}

        {!preview.userExists && (
          <div>
            <label
              htmlFor="fullName"
              className="mb-1.5 block text-sm font-medium text-slate-800"
            >
              Họ và tên
            </label>
            <Input
              id="fullName"
              type="text"
              placeholder="Nguyễn Văn B"
              hasError={Boolean(errors.fullName)}
              {...register("fullName", {
                required: "Vui lòng nhập họ và tên",
                minLength: { value: 2, message: "Họ tên tối thiểu 2 ký tự" },
              })}
            />
            {errors.fullName && (
              <p className="mt-1.5 text-xs text-rose-600">
                {errors.fullName.message}
              </p>
            )}
          </div>
        )}

        <div>
          <label
            htmlFor="password"
            className="mb-1.5 block text-sm font-medium text-slate-800"
          >
            {preview.userExists ? "Mật khẩu tài khoản hiện tại" : "Tạo mật khẩu"}
          </label>
          <Input
            id="password"
            type="password"
            placeholder="Tối thiểu 8 ký tự"
            hasError={Boolean(errors.password)}
            {...register("password")}
          />
          {errors.password && (
            <p className="mt-1.5 text-xs text-rose-600">
              {errors.password.message}
            </p>
          )}
        </div>

        <Button
          type="submit"
          isLoading={acceptMutation.isPending}
          className="h-10 w-full"
        >
          Chấp nhận &amp; Vào Workspace
        </Button>
      </form>
    </AuthShell>
  );
}

export default function InvitePage() {
  return (
    <Suspense
      fallback={
        <div className="flex min-h-screen items-center justify-center bg-slate-50 p-6">
          <Skeleton className="h-64 w-full max-w-md rounded-xl" />
        </div>
      }
    >
      <InviteAcceptContent />
    </Suspense>
  );
}
