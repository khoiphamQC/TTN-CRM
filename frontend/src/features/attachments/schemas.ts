import { z } from "zod";

export const AttachmentEntityTypeSchema = z.enum([
  "REQUIREMENT_BRIEF",
  "QUOTATION",
  "CONTRACT",
]);

export type AttachmentEntityType = z.infer<typeof AttachmentEntityTypeSchema>;

export const AttachmentSchema = z.object({
  id: z.string().uuid(),
  entityType: AttachmentEntityTypeSchema,
  entityId: z.string().uuid(),
  originalFilename: z.string(),
  contentType: z.string(),
  fileSize: z.number(),
  uploadedBy: z.string().uuid(),
  createdAt: z.string(),
});

export type FileAttachment = z.infer<typeof AttachmentSchema>;
