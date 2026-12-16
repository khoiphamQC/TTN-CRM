import { z } from "zod";

export const leadStatusEnum = z.enum([
  "NEW",
  "CONTACTED",
  "QUALIFIED",
  "CONVERTED",
  "DISQUALIFIED",
]);

export type LeadStatusType = z.infer<typeof leadStatusEnum>;

export const leadSchema = z.object({
  id: z.string().uuid(),
  fullName: z.string(),
  companyName: z.string().nullable(),
  email: z.string().nullable(),
  phone: z.string().nullable(),
  source: z.string().nullable(),
  status: leadStatusEnum,
  ownerId: z.string().uuid().nullable(),
  convertedAccountId: z.string().uuid().nullable(),
  convertedContactId: z.string().uuid().nullable(),
  convertedOpportunityId: z.string().uuid().nullable(),
  convertedAt: z.string().nullable(),
  createdAt: z.string(),
  updatedAt: z.string(),
});

export type LeadItem = z.infer<typeof leadSchema>;

export const createLeadFormSchema = z.object({
  fullName: z.string().trim().min(1, "Vui lòng nhập họ tên Lead").max(255),
  companyName: z.string().trim().max(255).optional(),
  email: z.string().trim().email("Email không hợp lệ").or(z.literal("")).optional(),
  phone: z.string().trim().max(64).optional(),
  source: z.string().trim().max(64).optional(),
});

export type CreateLeadFormValues = z.infer<typeof createLeadFormSchema>;

export const convertLeadFormSchema = z.object({
  existingAccountId: z.string().optional(),
  accountName: z.string().trim().max(255).optional(),
  contactFullName: z.string().trim().min(1, "Vui lòng nhập tên liên hệ").max(255),
  contactEmail: z.string().trim().email("Email không hợp lệ").or(z.literal("")).optional(),
  contactPhone: z.string().trim().max(64).optional(),
  contactJobTitle: z.string().trim().max(128).optional(),
  opportunityTitle: z.string().trim().min(1, "Vui lòng nhập tên Opportunity").max(255),
  estimatedValue: z.string().optional(),
});

export type ConvertLeadFormValues = z.infer<typeof convertLeadFormSchema>;

export const accountSchema = z.object({
  id: z.string().uuid(),
  name: z.string(),
  industry: z.string().nullable(),
  website: z.string().nullable(),
  country: z.string().nullable(),
  ownerId: z.string().uuid().nullable(),
  createdAt: z.string(),
});

export type AccountItem = z.infer<typeof accountSchema>;

export const contactSchema = z.object({
  id: z.string().uuid(),
  accountId: z.string().uuid(),
  fullName: z.string(),
  email: z.string().nullable(),
  phone: z.string().nullable(),
  jobTitle: z.string().nullable(),
  primary: z.boolean(),
});

export const accountDetailSchema = z.object({
  account: accountSchema,
  contacts: z.array(contactSchema),
});

export const createAccountFormSchema = z.object({
  name: z.string().trim().min(1, "Vui lòng nhập tên công ty").max(255),
  industry: z.string().trim().max(128).optional(),
  website: z.string().trim().max(255).optional(),
  country: z.string().trim().max(100).optional(),
});

export type CreateAccountFormValues = z.infer<typeof createAccountFormSchema>;

export const createContactFormSchema = z.object({
  fullName: z.string().trim().min(1, "Vui lòng nhập họ tên").max(255),
  email: z.string().trim().email("Email không hợp lệ").or(z.literal("")).optional(),
  phone: z.string().trim().max(64).optional(),
  jobTitle: z.string().trim().max(128).optional(),
});

export type CreateContactFormValues = z.infer<typeof createContactFormSchema>;
