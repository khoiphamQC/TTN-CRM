import { z } from "zod";

export const roleEnum = z.enum([
  "ORG_ADMIN",
  "SALES_MANAGER",
  "SALES_REP",
  "PRESALES",
  "DELIVERY",
]);

export type RoleType = z.infer<typeof roleEnum>;

export const memberSchema = z.object({
  membershipId: z.string().uuid(),
  userId: z.string().uuid(),
  fullName: z.string(),
  email: z.string().email(),
  role: roleEnum,
  status: z.enum(["ACTIVE", "INACTIVE"]),
  createdAt: z.string(),
});

export type MemberItem = z.infer<typeof memberSchema>;

export const pendingInvitationSchema = z.object({
  id: z.string().uuid(),
  email: z.string().email(),
  role: roleEnum,
  expiresAt: z.string(),
  createdAt: z.string(),
});

export type PendingInvitationItem = z.infer<typeof pendingInvitationSchema>;

export const createdInvitationSchema = z.object({
  id: z.string().uuid(),
  email: z.string().email(),
  role: roleEnum,
  expiresAt: z.string(),
  rawToken: z.string(),
});

export type CreatedInvitationItem = z.infer<typeof createdInvitationSchema>;

export const invitationPreviewSchema = z.object({
  tenantName: z.string(),
  email: z.string().email(),
  role: roleEnum,
  expiresAt: z.string(),
  userExists: z.boolean(),
});

export const createInvitationFormSchema = z.object({
  email: z.string().trim().email("Email không hợp lệ"),
  role: roleEnum,
});

export type CreateInvitationFormValues = z.infer<
  typeof createInvitationFormSchema
>;

export const acceptInvitationFormSchema = z.object({
  fullName: z.string().trim().optional(),
  password: z.string().min(8, "Mật khẩu phải có ít nhất 8 ký tự"),
});

export type AcceptInvitationFormValues = z.infer<
  typeof acceptInvitationFormSchema
>;
