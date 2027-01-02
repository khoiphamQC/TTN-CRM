import { z } from "zod";
import { roleEnum, type RoleType } from "@/features/members/schemas";

export const permissionMetaSchema = z.object({
  key: z.string(),
  category: z.string(),
  description: z.string(),
});

export type PermissionMeta = z.infer<typeof permissionMetaSchema>;

export const rolePermissionCellSchema = z.object({
  role: roleEnum,
  permissionKey: z.string(),
  allowed: z.boolean(),
  locked: z.boolean(),
});

export type RolePermissionCell = z.infer<typeof rolePermissionCellSchema>;

export const rbacMatrixResponseSchema = z.object({
  roles: z.array(roleEnum),
  permissions: z.array(permissionMetaSchema),
  matrix: z.array(rolePermissionCellSchema),
});

export type RbacMatrixResponse = z.infer<typeof rbacMatrixResponseSchema>;

export const myPermissionsResponseSchema = z.object({
  role: roleEnum,
  permissions: z.array(z.string()),
});

export type UpdateRbacEntryInput = {
  role: RoleType;
  permissionKey: string;
  allowed: boolean;
};
