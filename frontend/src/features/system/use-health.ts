"use client";

import { useQuery } from "@tanstack/react-query";
import { z } from "zod";
import { apiFetch } from "@/lib/api-client";

const healthSchema = z.object({
  status: z.string(),
  service: z.string(),
  timestamp: z.string(),
});

export type HealthResponse = z.infer<typeof healthSchema>;

export function useHealth() {
  return useQuery({
    queryKey: ["system", "health"],
    queryFn: async () => {
      const data = await apiFetch<unknown>("/api/v1/health");
      return healthSchema.parse(data);
    },
  });
}
