"use client";

import { useQuery } from "@tanstack/react-query";
import { apiFetch } from "@/lib/api-client";
import { advancedAnalyticsSchema } from "./schemas";

export function useAdvancedAnalytics(months: number, enabled = true) {
  return useQuery({
    queryKey: ["advanced-analytics", months],
    enabled,
    queryFn: async () => {
      const data = await apiFetch<unknown>(`/api/v1/reports/analytics?months=${months}`);
      return advancedAnalyticsSchema.parse(data);
    },
  });
}
