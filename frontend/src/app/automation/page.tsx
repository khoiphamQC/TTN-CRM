"use client";

import { useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import {
  Copy,
  KeyRound,
  Plus,
  Send,
  SlidersHorizontal,
  Trash2,
  Webhook,
  Zap,
} from "lucide-react";
import { useCurrentUser, useLogout } from "@/features/auth/use-auth";
import {
  useCreateCustomField,
  useCreateWebhookEndpoint,
  useCreateWorkflowRule,
  useCustomFieldDefinitions,
  useDeleteCustomField,
  useDeleteWebhookEndpoint,
  useDeleteWorkflowRule,
  useTestWebhookEndpoint,
  useToggleWebhookEndpoint,
  useToggleWorkflowRule,
  useWebhookDeliveries,
  useWebhookEndpoints,
  useWorkflowExecutions,
  useWorkflowRules,
} from "@/features/automation/use-automation";
import type {
  CustomFieldEntityType,
  CustomFieldType,
  WorkflowActionType,
  WorkflowTriggerEvent,
} from "@/features/automation/schemas";
import { AppShell } from "@/components/layout/app-shell";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Skeleton } from "@/components/ui/skeleton";
import { cn } from "@/lib/utils";

type TabKey = "FIELDS" | "WORKFLOWS" | "WEBHOOKS";

const WEBHOOK_EVENTS = [
  "LEAD_CREATED",
  "OPPORTUNITY_WON",
  "OPPORTUNITY_LOST",
] as const;

export default function AutomationPage() {
  const router = useRouter();
  const [tab, setTab] = useState<TabKey>("FIELDS");
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [newSecret, setNewSecret] = useState<string | null>(null);

  // Custom field form
  const [cfEntity, setCfEntity] = useState<CustomFieldEntityType>("OPPORTUNITY");
  const [cfKey, setCfKey] = useState("");
  const [cfLabel, setCfLabel] = useState("");
  const [cfType, setCfType] = useState<CustomFieldType>("TEXT");
  const [cfOptions, setCfOptions] = useState("");
  const [cfRequired, setCfRequired] = useState(false);

  // Workflow rule form
  const [wfName, setWfName] = useState("");
  const [wfTrigger, setWfTrigger] = useState<WorkflowTriggerEvent>("LEAD_CREATED");
  const [wfAction, setWfAction] = useState<WorkflowActionType>("CREATE_TASK");
  const [wfTemplate, setWfTemplate] = useState("Follow up: {{title}}");
  const [wfEndpointId, setWfEndpointId] = useState("");

  // Webhook form
  const [whName, setWhName] = useState("");
  const [whUrl, setWhUrl] = useState("");
  const [whEvents, setWhEvents] = useState<string[]>(["OPPORTUNITY_WON"]);

  const { data: session, isLoading: authLoading, isError: authError } = useCurrentUser();
  const logout = useLogout();
  const isAdmin = session?.role === "ORG_ADMIN";
  const canViewAutomation =
    session?.role === "ORG_ADMIN" || session?.role === "SALES_MANAGER";

  const { data: customFields = [], isLoading: cfLoading } = useCustomFieldDefinitions(
    undefined,
    Boolean(session)
  );
  const createCustomField = useCreateCustomField();
  const deleteCustomField = useDeleteCustomField();

  const { data: rules = [], isLoading: rulesLoading } = useWorkflowRules(
    Boolean(session) && canViewAutomation
  );
  const { data: executions = [] } = useWorkflowExecutions(
    Boolean(session) && canViewAutomation
  );
  const createRule = useCreateWorkflowRule();
  const toggleRule = useToggleWorkflowRule();
  const deleteRule = useDeleteWorkflowRule();

  const { data: endpoints = [], isLoading: endpointsLoading } = useWebhookEndpoints(
    Boolean(session) && canViewAutomation
  );
  const { data: deliveries = [] } = useWebhookDeliveries(
    Boolean(session) && canViewAutomation
  );
  const createEndpoint = useCreateWebhookEndpoint();
  const toggleEndpoint = useToggleWebhookEndpoint();
  const deleteEndpoint = useDeleteWebhookEndpoint();
  const testEndpoint = useTestWebhookEndpoint();

  useEffect(() => {
    if (!authLoading && (authError || !session)) {
      router.replace("/login");
    }
  }, [authLoading, authError, session, router]);

  if (authLoading || !session) {
    return (
      <div className="flex min-h-screen bg-slate-50 p-6">
        <Skeleton className="h-64 w-full rounded-xl" />
      </div>
    );
  }

  const handleCreateCustomField = async (e: React.FormEvent) => {
    e.preventDefault();
    setErrorMsg(null);
    const options =
      cfType === "SELECT"
        ? cfOptions
            .split(",")
            .map((s) => s.trim())
            .filter(Boolean)
        : [];
    try {
      await createCustomField.mutateAsync({
        entityType: cfEntity,
        fieldKey: cfKey.trim(),
        label: cfLabel.trim(),
        fieldType: cfType,
        options,
        required: cfRequired,
        displayOrder: customFields.length + 1,
      });
      setCfKey("");
      setCfLabel("");
      setCfOptions("");
      setCfRequired(false);
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : "Không thể tạo Custom Field");
    }
  };

  const handleCreateRule = async (e: React.FormEvent) => {
    e.preventDefault();
    setErrorMsg(null);
    const actionConfig: Record<string, unknown> =
      wfAction === "CREATE_TASK"
        ? { titleTemplate: wfTemplate.trim() || "Follow up: {{title}}", dueDays: 2 }
        : wfAction === "SEND_NOTIFICATION"
          ? { messageTemplate: wfTemplate.trim() || "Workflow triggered: {{title}}" }
          : { webhookEndpointId: wfEndpointId };

    try {
      await createRule.mutateAsync({
        name: wfName.trim(),
        triggerEvent: wfTrigger,
        actionType: wfAction,
        actionConfig,
      });
      setWfName("");
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : "Không thể tạo Workflow Rule");
    }
  };

  const handleCreateWebhook = async (e: React.FormEvent) => {
    e.preventDefault();
    setErrorMsg(null);
    setNewSecret(null);
    try {
      const created = await createEndpoint.mutateAsync({
        name: whName.trim(),
        targetUrl: whUrl.trim(),
        subscribedEvents: whEvents,
      });
      setNewSecret(created.signingSecret);
      setWhName("");
      setWhUrl("");
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : "Không thể tạo Webhook Endpoint");
    }
  };

  const toggleEventCheckbox = (eventName: string) => {
    setWhEvents((prev) =>
      prev.includes(eventName) ? prev.filter((e) => e !== eventName) : [...prev, eventName]
    );
  };

  return (
    <AppShell
      session={session}
      pageTitle="Automation & Custom Fields"
      onLogout={() => logout.mutate()}
      isLoggingOut={logout.isPending}
    >
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-xl font-bold tracking-tight text-slate-900">
            Custom Fields, Workflow Automation &amp; Webhooks
          </h1>
          <p className="mt-1 text-sm text-slate-600">
            Tự định nghĩa trường dữ liệu động, tạo rule tự động hóa và bắn Webhook ký HMAC-SHA256.
          </p>
        </div>

        <div className="inline-flex rounded-lg border border-slate-200 bg-white p-1">
          {(
            [
              ["FIELDS", "Custom Fields", SlidersHorizontal],
              ["WORKFLOWS", "Workflow Rules", Zap],
              ["WEBHOOKS", "Webhooks", Webhook],
            ] as const
          ).map(([key, label, Icon]) => (
            <button
              key={key}
              type="button"
              onClick={() => {
                setTab(key);
                setErrorMsg(null);
              }}
              className={cn(
                "inline-flex items-center gap-1.5 rounded-md px-3 py-1.5 text-xs font-medium transition-colors",
                tab === key
                  ? "bg-slate-900 text-white"
                  : "text-slate-600 hover:bg-slate-100 hover:text-slate-900"
              )}
            >
              <Icon className="h-3.5 w-3.5" aria-hidden="true" />
              {label}
            </button>
          ))}
        </div>
      </div>

      {!isAdmin && (
        <div className="mt-4 rounded-lg border border-amber-200 bg-amber-50 px-4 py-2.5 text-xs text-amber-800">
          Bạn đang xem ở chế độ chỉ đọc. Chỉ <strong>ORG_ADMIN</strong> mới có quyền tạo, bật/tắt hoặc xóa cấu hình.
        </div>
      )}

      {errorMsg && (
        <div className="mt-4 rounded-lg border border-rose-200 bg-rose-50 px-4 py-2.5 text-xs text-rose-700">
          {errorMsg}
        </div>
      )}

      {tab === "FIELDS" && (
        <div className="mt-6 space-y-6">
          {isAdmin && (
            <form
              onSubmit={handleCreateCustomField}
              className="rounded-xl border border-slate-200 bg-white p-5"
            >
              <h2 className="text-sm font-semibold text-slate-900">Thêm Custom Field mới</h2>
              <div className="mt-4 grid gap-3 sm:grid-cols-2 lg:grid-cols-5">
                <div>
                  <label className="mb-1 block text-xs font-medium text-slate-600">Đối tượng</label>
                  <select
                    value={cfEntity}
                    onChange={(e) => setCfEntity(e.target.value as CustomFieldEntityType)}
                    className="h-10 w-full rounded-lg border border-slate-300 bg-white px-3 text-sm"
                  >
                    <option value="OPPORTUNITY">OPPORTUNITY</option>
                    <option value="LEAD">LEAD</option>
                  </select>
                </div>
                <div>
                  <label className="mb-1 block text-xs font-medium text-slate-600">Field Key</label>
                  <Input
                    placeholder="delivery_model"
                    value={cfKey}
                    onChange={(e) => setCfKey(e.target.value)}
                    required
                  />
                </div>
                <div>
                  <label className="mb-1 block text-xs font-medium text-slate-600">Tên hiển thị</label>
                  <Input
                    placeholder="Mô hình triển khai"
                    value={cfLabel}
                    onChange={(e) => setCfLabel(e.target.value)}
                    required
                  />
                </div>
                <div>
                  <label className="mb-1 block text-xs font-medium text-slate-600">Kiểu dữ liệu</label>
                  <select
                    value={cfType}
                    onChange={(e) => setCfType(e.target.value as CustomFieldType)}
                    className="h-10 w-full rounded-lg border border-slate-300 bg-white px-3 text-sm"
                  >
                    <option value="TEXT">TEXT</option>
                    <option value="NUMBER">NUMBER</option>
                    <option value="DATE">DATE</option>
                    <option value="SELECT">SELECT</option>
                  </select>
                </div>
                <div className="flex items-end gap-2">
                  <label className="flex h-10 items-center gap-1.5 text-xs text-slate-700">
                    <input
                      type="checkbox"
                      checked={cfRequired}
                      onChange={(e) => setCfRequired(e.target.checked)}
                    />
                    Bắt buộc
                  </label>
                  <Button type="submit" isLoading={createCustomField.isPending}>
                    <Plus className="mr-1 h-4 w-4" />
                    Tạo
                  </Button>
                </div>
              </div>
              {cfType === "SELECT" && (
                <div className="mt-3">
                  <label className="mb-1 block text-xs font-medium text-slate-600">
                    Options (ngăn cách bằng dấu phẩy)
                  </label>
                  <Input
                    placeholder="DEDICATED_TEAM, FIXED_PRICE, T_AND_M"
                    value={cfOptions}
                    onChange={(e) => setCfOptions(e.target.value)}
                    required
                  />
                </div>
              )}
            </form>
          )}

          <section className="rounded-xl border border-slate-200 bg-white p-5">
            <h2 className="text-sm font-semibold text-slate-900">
              Danh sách Custom Fields ({customFields.length})
            </h2>
            {cfLoading ? (
              <Skeleton className="mt-4 h-28 w-full" />
            ) : customFields.length === 0 ? (
              <p className="mt-4 text-sm text-slate-500">Chưa có Custom Field nào.</p>
            ) : (
              <div className="mt-4 overflow-x-auto">
                <table className="w-full min-w-[640px] border-collapse text-left text-sm">
                  <thead>
                    <tr className="border-b border-slate-200 text-xs font-semibold uppercase text-slate-500">
                      <th className="py-2 pr-3">Entity</th>
                      <th className="px-3 py-2">Key</th>
                      <th className="px-3 py-2">Label</th>
                      <th className="px-3 py-2">Kiểu</th>
                      <th className="px-3 py-2">Bắt buộc</th>
                      <th className="pl-3 py-2 text-right">Xóa</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {customFields.map((def) => (
                      <tr key={def.id}>
                        <td className="py-2.5 pr-3">
                          <Badge tone="brand">{def.entityType}</Badge>
                        </td>
                        <td className="px-3 py-2.5 font-mono text-xs text-slate-700">
                          {def.fieldKey}
                        </td>
                        <td className="px-3 py-2.5 font-medium text-slate-900">{def.label}</td>
                        <td className="px-3 py-2.5 text-xs text-slate-600">
                          {def.fieldType}
                          {def.options.length > 0 ? ` (${def.options.join(", ")})` : ""}
                        </td>
                        <td className="px-3 py-2.5 text-xs">
                          {def.required ? <Badge tone="warning">Required</Badge> : "—"}
                        </td>
                        <td className="pl-3 py-2.5 text-right">
                          {isAdmin && (
                            <button
                              type="button"
                              aria-label={`Xóa ${def.fieldKey}`}
                              onClick={() => deleteCustomField.mutate(def.id)}
                              className="rounded p-1 text-slate-400 hover:bg-rose-50 hover:text-rose-600"
                            >
                              <Trash2 className="h-4 w-4" />
                            </button>
                          )}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </section>
        </div>
      )}

      {tab === "WORKFLOWS" && !canViewAutomation && (
        <div className="mt-6 rounded-xl border border-amber-200 bg-amber-50 p-5 text-sm text-amber-800">
          Chỉ <strong>ORG_ADMIN</strong> hoặc <strong>SALES_MANAGER</strong> mới có quyền xem Workflow Rules và lịch sử thực thi.
        </div>
      )}

      {tab === "WORKFLOWS" && canViewAutomation && (
        <div className="mt-6 space-y-6">
          {isAdmin && (
            <form
              onSubmit={handleCreateRule}
              className="rounded-xl border border-slate-200 bg-white p-5"
            >
              <h2 className="text-sm font-semibold text-slate-900">Tạo Workflow Rule</h2>
              <div className="mt-4 grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
                <div>
                  <label className="mb-1 block text-xs font-medium text-slate-600">Tên Rule</label>
                  <Input
                    placeholder="Auto follow-up Lead mới"
                    value={wfName}
                    onChange={(e) => setWfName(e.target.value)}
                    required
                  />
                </div>
                <div>
                  <label className="mb-1 block text-xs font-medium text-slate-600">Trigger Event</label>
                  <select
                    value={wfTrigger}
                    onChange={(e) => setWfTrigger(e.target.value as WorkflowTriggerEvent)}
                    className="h-10 w-full rounded-lg border border-slate-300 bg-white px-3 text-sm"
                  >
                    <option value="LEAD_CREATED">LEAD_CREATED</option>
                    <option value="OPPORTUNITY_WON">OPPORTUNITY_WON</option>
                    <option value="OPPORTUNITY_LOST">OPPORTUNITY_LOST</option>
                  </select>
                </div>
                <div>
                  <label className="mb-1 block text-xs font-medium text-slate-600">Action</label>
                  <select
                    value={wfAction}
                    onChange={(e) => setWfAction(e.target.value as WorkflowActionType)}
                    className="h-10 w-full rounded-lg border border-slate-300 bg-white px-3 text-sm"
                  >
                    <option value="CREATE_TASK">CREATE_TASK</option>
                    <option value="SEND_NOTIFICATION">SEND_NOTIFICATION</option>
                    <option value="DISPATCH_WEBHOOK">DISPATCH_WEBHOOK</option>
                  </select>
                </div>
                <div className="flex items-end">
                  <Button type="submit" className="w-full" isLoading={createRule.isPending}>
                    <Plus className="mr-1 h-4 w-4" />
                    Tạo Rule
                  </Button>
                </div>
              </div>
              <div className="mt-3">
                {wfAction === "DISPATCH_WEBHOOK" ? (
                  <select
                    value={wfEndpointId}
                    onChange={(e) => setWfEndpointId(e.target.value)}
                    required
                    className="h-10 w-full rounded-lg border border-slate-300 bg-white px-3 text-sm"
                  >
                    <option value="">-- Chọn Webhook Endpoint --</option>
                    {endpoints.map((ep) => (
                      <option key={ep.id} value={ep.id}>
                        {ep.name} ({ep.targetUrl})
                      </option>
                    ))}
                  </select>
                ) : (
                  <Input
                    placeholder="Mẫu nội dung (dùng {{title}})"
                    value={wfTemplate}
                    onChange={(e) => setWfTemplate(e.target.value)}
                  />
                )}
              </div>
            </form>
          )}

          <section className="rounded-xl border border-slate-200 bg-white p-5">
            <h2 className="text-sm font-semibold text-slate-900">
              Workflow Rules ({rules.length})
            </h2>
            {rulesLoading ? (
              <Skeleton className="mt-4 h-28 w-full" />
            ) : rules.length === 0 ? (
              <p className="mt-4 text-sm text-slate-500">Chưa có Workflow Rule nào.</p>
            ) : (
              <div className="mt-4 space-y-2.5">
                {rules.map((rule) => (
                  <div
                    key={rule.id}
                    className="flex flex-wrap items-center justify-between gap-3 rounded-lg border border-slate-200 px-4 py-3"
                  >
                    <div>
                      <p className="text-sm font-medium text-slate-900">{rule.name}</p>
                      <p className="mt-0.5 text-xs text-slate-500">
                        Khi <strong className="text-slate-700">{rule.triggerEvent}</strong> →{" "}
                        <strong className="text-blue-700">{rule.actionType}</strong>
                      </p>
                    </div>
                    <div className="flex items-center gap-2">
                      <Badge tone={rule.active ? "success" : "neutral"}>
                        {rule.active ? "ACTIVE" : "PAUSED"}
                      </Badge>
                      {isAdmin && (
                        <>
                          <Button
                            variant="secondary"
                            className="h-8 px-2.5 text-xs"
                            onClick={() =>
                              toggleRule.mutate({ ruleId: rule.id, active: !rule.active })
                            }
                          >
                            {rule.active ? "Tạm dừng" : "Bật"}
                          </Button>
                          <button
                            type="button"
                            aria-label={`Xóa ${rule.name}`}
                            onClick={() => deleteRule.mutate(rule.id)}
                            className="rounded p-1 text-slate-400 hover:bg-rose-50 hover:text-rose-600"
                          >
                            <Trash2 className="h-4 w-4" />
                          </button>
                        </>
                      )}
                    </div>
                  </div>
                ))}
              </div>
            )}
          </section>

          <section className="rounded-xl border border-slate-200 bg-white p-5">
            <h2 className="text-sm font-semibold text-slate-900">
              Lịch sử thực thi gần đây ({executions.length})
            </h2>
            {executions.length === 0 ? (
              <p className="mt-3 text-sm text-slate-500">Chưa có bản ghi thực thi nào.</p>
            ) : (
              <div className="mt-3 overflow-x-auto">
                <table className="w-full min-w-[640px] border-collapse text-left text-xs">
                  <thead>
                    <tr className="border-b border-slate-200 text-slate-500">
                      <th className="py-2 pr-3">Event</th>
                      <th className="px-3 py-2">Trạng thái</th>
                      <th className="px-3 py-2">Chi tiết</th>
                      <th className="pl-3 py-2 text-right">Thời gian</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {executions.map((ex) => (
                      <tr key={ex.id}>
                        <td className="py-2 pr-3 font-medium text-slate-800">{ex.triggerEvent}</td>
                        <td className="px-3 py-2">
                          <Badge tone={ex.status === "SUCCESS" ? "success" : "danger"}>
                            {ex.status}
                          </Badge>
                        </td>
                        <td className="px-3 py-2 text-slate-600">{ex.detail ?? "—"}</td>
                        <td className="pl-3 py-2 text-right tabular-nums text-slate-500">
                          {new Date(ex.executedAt).toLocaleString("vi-VN")}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </section>
        </div>
      )}

      {tab === "WEBHOOKS" && !canViewAutomation && (
        <div className="mt-6 rounded-xl border border-amber-200 bg-amber-50 p-5 text-sm text-amber-800">
          Chỉ <strong>ORG_ADMIN</strong> hoặc <strong>SALES_MANAGER</strong> mới có quyền xem Webhook Endpoints và lịch sử gửi.
        </div>
      )}

      {tab === "WEBHOOKS" && canViewAutomation && (
        <div className="mt-6 space-y-6">
          {newSecret && (
            <div className="rounded-xl border border-emerald-200 bg-emerald-50 p-4">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div className="flex items-center gap-2 text-xs font-semibold text-emerald-800">
                  <KeyRound className="h-4 w-4" />
                  Signing Secret (chỉ hiển thị 1 lần duy nhất)
                </div>
                <Button
                  type="button"
                  variant="secondary"
                  className="h-7 px-2.5 text-xs"
                  onClick={() => navigator.clipboard.writeText(newSecret)}
                >
                  <Copy className="mr-1 h-3.5 w-3.5" />
                  Sao chép
                </Button>
              </div>
              <p className="mt-2 break-all font-mono text-xs text-emerald-900">{newSecret}</p>
            </div>
          )}

          {isAdmin && (
            <form
              onSubmit={handleCreateWebhook}
              className="rounded-xl border border-slate-200 bg-white p-5"
            >
              <h2 className="text-sm font-semibold text-slate-900">Đăng ký Webhook Endpoint</h2>
              <div className="mt-4 grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
                <div>
                  <label className="mb-1 block text-xs font-medium text-slate-600">Tên</label>
                  <Input
                    placeholder="ERP Integration"
                    value={whName}
                    onChange={(e) => setWhName(e.target.value)}
                    required
                  />
                </div>
                <div>
                  <label className="mb-1 block text-xs font-medium text-slate-600">
                    Target URL (HTTPS công khai)
                  </label>
                  <Input
                    placeholder="https://hooks.example.com/crm"
                    value={whUrl}
                    onChange={(e) => setWhUrl(e.target.value)}
                    required
                  />
                </div>
                <div className="flex items-end">
                  <Button
                    type="submit"
                    className="w-full"
                    disabled={whEvents.length === 0}
                    isLoading={createEndpoint.isPending}
                  >
                    <Plus className="mr-1 h-4 w-4" />
                    Tạo Webhook
                  </Button>
                </div>
              </div>
              <div className="mt-3 flex flex-wrap gap-4 text-xs text-slate-700">
                {WEBHOOK_EVENTS.map((ev) => (
                  <label key={ev} className="inline-flex items-center gap-1.5">
                    <input
                      type="checkbox"
                      checked={whEvents.includes(ev)}
                      onChange={() => toggleEventCheckbox(ev)}
                    />
                    {ev}
                  </label>
                ))}
              </div>
            </form>
          )}

          <section className="rounded-xl border border-slate-200 bg-white p-5">
            <h2 className="text-sm font-semibold text-slate-900">
              Webhook Endpoints ({endpoints.length})
            </h2>
            {endpointsLoading ? (
              <Skeleton className="mt-4 h-28 w-full" />
            ) : endpoints.length === 0 ? (
              <p className="mt-4 text-sm text-slate-500">Chưa có Webhook Endpoint nào.</p>
            ) : (
              <div className="mt-4 space-y-2.5">
                {endpoints.map((ep) => (
                  <div
                    key={ep.id}
                    className="flex flex-wrap items-center justify-between gap-3 rounded-lg border border-slate-200 px-4 py-3"
                  >
                    <div className="min-w-0">
                      <p className="text-sm font-medium text-slate-900">{ep.name}</p>
                      <p className="truncate font-mono text-xs text-slate-500">{ep.targetUrl}</p>
                      <p className="mt-1 text-[11px] text-slate-500">
                        Secret: <span className="font-mono">{ep.secretPreview}</span> · Events:{" "}
                        {ep.subscribedEvents.join(", ")}
                      </p>
                    </div>
                    <div className="flex items-center gap-2">
                      <Badge tone={ep.active ? "success" : "neutral"}>
                        {ep.active ? "ACTIVE" : "PAUSED"}
                      </Badge>
                      {isAdmin && (
                        <>
                          <Button
                            variant="secondary"
                            className="h-8 px-2.5 text-xs"
                            isLoading={testEndpoint.isPending}
                            onClick={() => testEndpoint.mutate(ep.id)}
                          >
                            <Send className="mr-1 h-3.5 w-3.5" />
                            Test Ping
                          </Button>
                          <Button
                            variant="secondary"
                            className="h-8 px-2.5 text-xs"
                            onClick={() =>
                              toggleEndpoint.mutate({ endpointId: ep.id, active: !ep.active })
                            }
                          >
                            {ep.active ? "Tạm dừng" : "Bật"}
                          </Button>
                          <button
                            type="button"
                            aria-label={`Xóa ${ep.name}`}
                            onClick={() => deleteEndpoint.mutate(ep.id)}
                            className="rounded p-1 text-slate-400 hover:bg-rose-50 hover:text-rose-600"
                          >
                            <Trash2 className="h-4 w-4" />
                          </button>
                        </>
                      )}
                    </div>
                  </div>
                ))}
              </div>
            )}
          </section>

          <section className="rounded-xl border border-slate-200 bg-white p-5">
            <h2 className="text-sm font-semibold text-slate-900">
              Lịch sử gửi Webhook ({deliveries.length})
            </h2>
            {deliveries.length === 0 ? (
              <p className="mt-3 text-sm text-slate-500">Chưa có bản ghi gửi Webhook nào.</p>
            ) : (
              <div className="mt-3 overflow-x-auto">
                <table className="w-full min-w-[680px] border-collapse text-left text-xs">
                  <thead>
                    <tr className="border-b border-slate-200 text-slate-500">
                      <th className="py-2 pr-3">Event</th>
                      <th className="px-3 py-2">Trạng thái</th>
                      <th className="px-3 py-2">HTTP</th>
                      <th className="px-3 py-2">Chữ ký HMAC</th>
                      <th className="pl-3 py-2 text-right">Thời gian</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {deliveries.map((d) => (
                      <tr key={d.id}>
                        <td className="py-2 pr-3 font-medium text-slate-800">{d.eventType}</td>
                        <td className="px-3 py-2">
                          <Badge tone={d.status === "SUCCESS" ? "success" : "danger"}>
                            {d.status}
                          </Badge>
                        </td>
                        <td className="px-3 py-2 tabular-nums text-slate-600">
                          {d.httpStatus ?? "—"}
                        </td>
                        <td className="px-3 py-2 font-mono text-[11px] text-slate-500">
                          {d.signature.slice(0, 22)}...
                        </td>
                        <td className="pl-3 py-2 text-right tabular-nums text-slate-500">
                          {new Date(d.deliveredAt).toLocaleString("vi-VN")}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </section>
        </div>
      )}
    </AppShell>
  );
}
