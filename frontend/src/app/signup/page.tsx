"use client";

import Link from "next/link";
import { zodResolver } from "@hookform/resolvers/zod";
import { useForm } from "react-hook-form";
import { AlertCircle } from "lucide-react";
import { ApiError } from "@/lib/api-client";
import { signupSchema, type SignupFormValues } from "@/features/auth/schemas";
import { useSignup } from "@/features/auth/use-auth";
import { AuthShell } from "@/components/layout/auth-shell";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";

export default function SignupPage() {
  const signup = useSignup();
  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<SignupFormValues>({
    resolver: zodResolver(signupSchema),
  });

  const onSubmit = (values: SignupFormValues) => {
    signup.mutate(values);
  };

  const apiErrorMessage =
    signup.error instanceof ApiError
      ? signup.error.message
      : signup.error
        ? "Không thể tạo Organization lúc này. Vui lòng thử lại."
        : null;

  return (
    <AuthShell
      title="Tạo Organization mới"
      subtitle="Khởi tạo workspace riêng và tài khoản Org Admin cho công ty của bạn"
    >
      <form onSubmit={handleSubmit(onSubmit)} className="space-y-4" noValidate>
        {apiErrorMessage && (
          <div
            role="alert"
            className="flex items-start gap-2 rounded-lg border border-rose-200 bg-rose-50 px-3 py-2.5 text-sm text-rose-700"
          >
            <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
            <span>{apiErrorMessage}</span>
          </div>
        )}

        <div>
          <label
            htmlFor="organizationName"
            className="mb-1.5 block text-sm font-medium text-slate-800"
          >
            Tên Organization / Công ty
          </label>
          <Input
            id="organizationName"
            type="text"
            autoComplete="organization"
            placeholder="Ví dụ: Alpha Software"
            hasError={Boolean(errors.organizationName)}
            aria-describedby={
              errors.organizationName ? "org-error" : undefined
            }
            {...register("organizationName")}
          />
          {errors.organizationName && (
            <p id="org-error" className="mt-1.5 text-xs text-rose-600">
              {errors.organizationName.message}
            </p>
          )}
        </div>

        <div>
          <label
            htmlFor="fullName"
            className="mb-1.5 block text-sm font-medium text-slate-800"
          >
            Họ và tên (Org Admin)
          </label>
          <Input
            id="fullName"
            type="text"
            autoComplete="name"
            placeholder="Nguyễn Văn A"
            hasError={Boolean(errors.fullName)}
            aria-describedby={errors.fullName ? "fullname-error" : undefined}
            {...register("fullName")}
          />
          {errors.fullName && (
            <p id="fullname-error" className="mt-1.5 text-xs text-rose-600">
              {errors.fullName.message}
            </p>
          )}
        </div>

        <div>
          <label
            htmlFor="email"
            className="mb-1.5 block text-sm font-medium text-slate-800"
          >
            Email công việc
          </label>
          <Input
            id="email"
            type="email"
            autoComplete="email"
            placeholder="admin@company.com"
            hasError={Boolean(errors.email)}
            aria-describedby={errors.email ? "email-error" : undefined}
            {...register("email")}
          />
          {errors.email && (
            <p id="email-error" className="mt-1.5 text-xs text-rose-600">
              {errors.email.message}
            </p>
          )}
        </div>

        <div>
          <label
            htmlFor="password"
            className="mb-1.5 block text-sm font-medium text-slate-800"
          >
            Mật khẩu
          </label>
          <Input
            id="password"
            type="password"
            autoComplete="new-password"
            placeholder="Tối thiểu 8 ký tự"
            hasError={Boolean(errors.password)}
            aria-describedby={errors.password ? "password-error" : "password-help"}
            {...register("password")}
          />
          {errors.password ? (
            <p id="password-error" className="mt-1.5 text-xs text-rose-600">
              {errors.password.message}
            </p>
          ) : (
            <p id="password-help" className="mt-1.5 text-xs text-slate-500">
              Ít nhất 8 ký tự. Tài khoản mặc định nhận quyền ORG_ADMIN.
            </p>
          )}
        </div>

        <Button
          type="submit"
          isLoading={signup.isPending}
          className="h-10 w-full"
        >
          Đăng ký Organization
        </Button>
      </form>

      <p className="mt-5 text-center text-sm text-slate-600">
        Đã có tài khoản?{" "}
        <Link
          href="/login"
          className="font-semibold text-blue-600 hover:text-blue-700 focus-visible:outline-none focus-visible:underline"
        >
          Đăng nhập
        </Link>
      </p>
    </AuthShell>
  );
}
