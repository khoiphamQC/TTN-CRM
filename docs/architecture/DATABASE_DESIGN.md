# DATABASE_DESIGN.md — TTNCRM

> **Phiên bản:** 2.0 | **Trạng thái:** Synchronized with `V1`–`V12` | **Hệ quản trị:** PostgreSQL 16+ | **Migration:** Flyway  
> Thiết kế cơ sở dữ liệu thực tế cho toàn bộ phạm vi **Phase 1 → Phase 3 Đợt 3** (chi tiết lộ trình `V13` xem tại [FEATURE_ROADMAP.md](../product/FEATURE_ROADMAP.md)).

---

## 1. Quy ước thiết kế chung

- **Primary Key:** `UUID` (tạo từ ứng dụng bằng UUIDv7 để tối ưu B-Tree index locality, hoặc `gen_random_uuid()` làm default).
- **Timestamps:** Mọi cột thời gian dùng `TIMESTAMPTZ` lưu theo **UTC** (`created_at`, `updated_at`).
- **Tiền tệ & Số liệu tài chính:** Dùng `DECIMAL(15, 2)` (tuyệt đối không dùng `FLOAT`/`DOUBLE`) kèm cột `currency VARCHAR(3)` (mặc định `'USD'` hoặc `'VND'`).
- **Tenant Isolation:** Mọi bảng nghiệp vụ thuộc về Organization đều có cột `tenant_id UUID NOT NULL REFERENCES tenants(id)` và bật **PostgreSQL Row-Level Security (RLS)**.
- **Tenant-scoped Uniqueness:** Các ràng buộc `UNIQUE` trên dữ liệu nghiệp vụ phải gắn kèm `tenant_id` (ví dụ `UNIQUE (tenant_id, email)`), tránh xung đột giữa các tenant khác nhau.
- **Soft Delete:** Chỉ áp dụng `deleted_at TIMESTAMPTZ` cho các thực thể cần giữ tham chiếu lịch sử (`accounts`, `contacts`, `opportunities`); bảng log (`audit_logs`) chỉ append, không sửa/xóa.

---

## 2. Sơ đồ quan hệ tổng quan (ERD)

```mermaid
erDiagram
    tenants ||--o{ tenant_memberships : has
    users ||--o{ tenant_memberships : belongs_to
    tenants ||--o{ tenant_invitations : issues

    tenants ||--o{ pipeline_stages : defines
    tenants ||--o{ leads : owns
    tenants ||--o{ accounts : owns
    accounts ||--o{ contacts : has
    accounts ||--o{ opportunities : has
    pipeline_stages ||--o{ opportunities : categorizes

    opportunities ||--o| requirement_briefs : has
    opportunities ||--o| delivery_handovers : triggers
    delivery_handovers ||--o{ handover_checklist_items : contains
    opportunities ||--o{ resource_estimations : estimates
    opportunities ||--o{ quotations : quotes
    opportunities ||--o| contracts : signs
    contracts ||--o{ contract_milestones : bills
    contracts ||--o| customer_health_profiles : tracks
    workflow_rules ||--o{ workflow_executions : logs
    webhook_endpoints ||--o{ webhook_deliveries : delivers

    tenants ||--o{ activities : logs
    tenants ||--o{ tasks : tracks
    tenants ||--o{ notifications : sends
    tenants ||--o{ email_outbox : queues
    tenants ||--o{ file_attachments : stores
    tenants ||--o{ audit_logs : records
```

---

## 3. Chi tiết Schema theo Module

### 3.1. Identity & Tenancy (Global / Bridge Tables)

> Các bảng `users` và `tenants` nằm ở tầng nền tảng; `tenant_memberships` và `tenant_invitations` là cầu nối xác thực quyền vào tenant.

| Bảng | Cột chính | Ghi chú & Constraints |
|---|---|---|
| `users` | `id` (PK), `email` (UNIQUE), `password_hash`, `full_name`, `avatar_url`, `status` (`ACTIVE`/`LOCKED`), `created_at`, `updated_at` | Tài khoản đăng nhập toàn cục |
| `tenants` | `id` (PK), `name`, `slug` (UNIQUE), `status` (`ACTIVE`/`SUSPENDED`), `plan_tier` (`SHARED_TIER_1`), `created_at`, `updated_at` | Đại diện cho 1 Organization |
| `tenant_memberships` | `id` (PK), `tenant_id` (FK), `user_id` (FK), `role` (`ORG_ADMIN`/`SALES_MANAGER`/`SALES_REP`/`PRESALES`/`DELIVERY`), `status` (`ACTIVE`/`INACTIVE`), `created_at`, `updated_at` | `UNIQUE (tenant_id, user_id)` |
| `tenant_invitations` | `id` (PK), `tenant_id` (FK), `email`, `role`, `token_hash` (UNIQUE), `invited_by` (FK → `users`), `expires_at`, `accepted_at`, `created_at` | Dùng cho invite link/code ở MVP |
| `refresh_tokens` | `id` (PK), `user_id` (FK), `tenant_id` (FK), `token_hash` (UNIQUE), `expires_at`, `revoked_at`, `created_at` | Quản lý session/rotate token |

---

### 3.2. CRM (`leads`, `accounts`, `contacts`)

| Bảng | Cột chính | Ghi chú & Constraints |
|---|---|---|
| `leads` | `id` (PK), `tenant_id` (FK), `full_name`, `company_name`, `email`, `phone`, `source`, `status` (`NEW`/`CONTACTED`/`QUALIFIED`/`CONVERTED`/`DISQUALIFIED`), `owner_id` (FK → `users`), `converted_account_id`, `converted_contact_id`, `converted_opportunity_id`, `converted_at`, `created_by`, `created_at`, `updated_at` | Index: `(tenant_id, status)`, `(tenant_id, owner_id)` |
| `accounts` | `id` (PK), `tenant_id` (FK), `name`, `industry`, `website`, `country`, `company_size`, `owner_id` (FK → `users`), `notes`, `deleted_at`, `created_at`, `updated_at` | `UNIQUE (tenant_id, name)` (partial `WHERE deleted_at IS NULL`) |
| `contacts` | `id` (PK), `tenant_id` (FK), `account_id` (FK → `accounts`), `full_name`, `email`, `phone`, `job_title`, `is_primary`, `deleted_at`, `created_at`, `updated_at` | Index: `(tenant_id, account_id)` |

---

### 3.3. Sales (`pipeline_stages`, `opportunities`)

| Bảng | Cột chính | Ghi chú & Constraints |
|---|---|---|
| `pipeline_stages` | `id` (PK), `tenant_id` (FK), `name`, `code`, `position` (INT), `probability` (INT 0–100), `is_closed_won` (BOOL), `is_closed_lost` (BOOL), `created_at` | Seed mặc định 6 stages khi tạo Tenant mới. `UNIQUE (tenant_id, code)`, `UNIQUE (tenant_id, position)` |
| `opportunities` | `id` (PK), `tenant_id` (FK), `account_id` (FK), `primary_contact_id` (FK → `contacts`), `stage_id` (FK → `pipeline_stages`), `title`, `estimated_value` (`DECIMAL(15,2)`), `currency`, `expected_close_date` (`DATE`), `owner_id` (FK → `users`), `presales_id` (FK → `users`, nullable), `lost_reason`, `closed_at`, `deleted_at`, `created_at`, `updated_at` | Index: `(tenant_id, stage_id)`, `(tenant_id, owner_id)`, `(tenant_id, presales_id)` |

> **Lý do tạo bảng `pipeline_stages` theo `tenant_id` ngay từ MVP:** Dù MVP chỉ dùng bộ stage cố định (seed tự động lúc đăng ký Org), việc lưu thành bảng theo `tenant_id` giúp Phase 2 mở tính năng *Custom Pipeline* mà không cần đập sửa schema `opportunities`.

---

### 3.4. IT Outsourcing Core (`requirement_briefs`, `delivery_handovers`)

| Bảng | Cột chính | Ghi chú & Constraints |
|---|---|---|
| `requirement_briefs` | `id` (PK), `tenant_id` (FK), `opportunity_id` (FK → `opportunities`), `project_type` (`WEB`/`MOBILE`/`SYSTEM`/`DEDICATED_TEAM`/`OTHER`), `summary`, `scope_description`, `proposed_tech_stack`, `target_timeline`, `budget_min` (`DECIMAL(15,2)`), `budget_max` (`DECIMAL(15,2)`), `currency`, `presales_notes`, `updated_by` (FK → `users`), `created_at`, `updated_at` | `UNIQUE (tenant_id, opportunity_id)` (1-1 ở MVP) |
| `delivery_handovers` | `id` (PK), `tenant_id` (FK), `opportunity_id` (FK → `opportunities`), `requirement_brief_id` (FK → `requirement_briefs`), `delivery_manager_id` (FK → `users`), `handed_over_by` (FK → `users`), `status` (`PENDING`/`IN_REVIEW`/`ACCEPTED`/`REJECTED`), `project_summary`, `key_commitments`, `risks_and_notes`, `accepted_at`, `created_at`, `updated_at` | `UNIQUE (tenant_id, opportunity_id)`. Chỉ tạo khi Opportunity đạt `is_closed_won = true` |
| `handover_checklist_items` | `id` (PK), `tenant_id` (FK), `handover_id` (FK → `delivery_handovers`), `title`, `is_completed` (BOOL), `completed_by` (FK → `users`), `completed_at`, `position` | Danh sách checklist bàn giao cơ bản |

---

### 3.5. Activities & Tasks (`activities`, `tasks`)

| Bảng | Cột chính | Ghi chú & Constraints |
|---|---|---|
| `activities` | `id` (PK), `tenant_id` (FK), `entity_type` (`LEAD`/`ACCOUNT`/`OPPORTUNITY`), `entity_id` (`UUID`), `activity_type` (`CALL`/`MEETING`/`NOTE`), `subject`, `description`, `occurred_at`, `created_by` (FK → `users`), `created_at` | Index: `(tenant_id, entity_type, entity_id, occurred_at DESC)` |
| `tasks` | `id` (PK), `tenant_id` (FK), `entity_type` (`LEAD`/`OPPORTUNITY`/`HANDOVER`, nullable), `entity_id` (`UUID`, nullable), `title`, `description`, `due_at`, `priority` (`LOW`/`MEDIUM`/`HIGH`), `status` (`TODO`/`IN_PROGRESS`/`DONE`), `assignee_id` (FK → `users`), `created_by` (FK → `users`), `completed_at`, `created_at`, `updated_at` | Index: `(tenant_id, assignee_id, status, due_at)` |

---

### 3.6. Notifications & Audit Logs (`notifications`, `audit_logs`)

| Bảng | Cột chính | Ghi chú & Constraints |
|---|---|---|
| `notifications` | `id` (PK), `tenant_id` (FK), `recipient_id` (FK → `users`), `type`, `title`, `message`, `reference_type`, `reference_id`, `is_read` (BOOL), `read_at`, `created_at` | Index: `(tenant_id, recipient_id, is_read, created_at DESC)` |
| `audit_logs` | `id` (PK), `tenant_id` (FK), `actor_id` (FK → `users`), `action`, `entity_type`, `entity_id`, `metadata` (`JSONB`), `ip_address`, `created_at` | Append-only. Không lưu PII nhạy cảm hay token trong `metadata`. Index: `(tenant_id, entity_type, entity_id, created_at DESC)` |

### 3.7. Commercial Core (`V8` — `resource_estimations`, `quotations`, `contracts`)

| Bảng | Cột chính | Ghi chú & Constraints |
|---|---|---|
| `resource_estimations` & `estimation_items` | `id`, `tenant_id`, `opportunity_id`, `title`, `total_man_days`, `total_cost` (`DECIMAL(15,2)`) | Ước lượng nguồn lực chi tiết theo vị trí/cấp bậc |
| `quotations` & `quotation_items` | `id`, `tenant_id`, `opportunity_id`, `estimation_id`, `version_number`, `status` (`DRAFT`/`SENT`/`APPROVED`/`REJECTED`), `subtotal`, `discount_pct`, `total_amount` | `UNIQUE (tenant_id, opportunity_id, version_number)` |
| `contracts` & `contract_milestones` | `id`, `tenant_id`, `opportunity_id`, `quotation_id`, `contract_number`, `status` (`DRAFT`/`ACTIVE`/`COMPLETED`/`TERMINATED`), `contract_value`, `end_date`; milestones: `amount`, `due_date`, `status` (`PLANNED`/`INVOICED`/`PAID`) | `UNIQUE (tenant_id, opportunity_id)`, `UNIQUE (tenant_id, contract_number)` |

### 3.8. File Attachments, Email Outbox & Customer Success (`V9`–`V11`)

| Bảng | Cột chính | Ghi chú & Constraints |
|---|---|---|
| `file_attachments` (`V9`) | `id`, `tenant_id`, `entity_type`, `entity_id`, `original_filename`, `content_type`, `file_size`, `storage_key` (UNIQUE), `uploaded_by` | `storage_key` bắt đầu bằng `{tenantId}/{entityType}/{entityId}/...` |
| `email_outbox` (`V10`) | `id`, `tenant_id`, `event_type`, `dedup_key`, `recipient_email`, `subject`, `body_html`, `status`, `attempts`, `next_retry_at`, `sent_at` | `UNIQUE (tenant_id, dedup_key)` + `list_tenant_ids_for_worker()` |
| `customer_health_profiles` (`V11`) | `id`, `tenant_id`, `contract_id`, `health_score` (0–100), `health_status` (`HEALTHY`/`AT_RISK`/`CRITICAL`), `renewal_status`, `renewal_target_date`, `upsell_opportunity_id`, `notes` | `UNIQUE (tenant_id, contract_id)` |

### 3.9. Custom Fields, Workflow Automation & Webhooks (`V12`)

| Bảng | Cột chính | Ghi chú & Constraints |
|---|---|---|
| `custom_field_definitions` | `id`, `tenant_id`, `entity_type` (`LEAD`/`OPPORTUNITY`), `field_key`, `label`, `field_type` (`TEXT`/`NUMBER`/`DATE`/`SELECT`), `options` (`JSONB`), `required`, `display_order` | `UNIQUE (tenant_id, entity_type, field_key)` |
| `custom_field_values` | `id`, `tenant_id`, `entity_type`, `entity_id`, `field_values` (`JSONB`), `updated_by` | `UNIQUE (tenant_id, entity_type, entity_id)` |
| `workflow_rules` & `workflow_executions` | `trigger_event` (`LEAD_CREATED`/`OPPORTUNITY_WON`/`OPPORTUNITY_LOST`), `action_type` (`CREATE_TASK`/`SEND_NOTIFICATION`/`DISPATCH_WEBHOOK`), `action_config` (`JSONB`), `active`; logs: `status`, `detail`, `executed_at` | Event-driven qua `ApplicationEventPublisher` |
| `webhook_endpoints` & `webhook_deliveries` | `target_url`, `signing_secret`, `subscribed_events` (`JSONB`), `active`; deliveries: `payload` (`JSONB`), `signature`, `http_status`, `status`, `response_excerpt` | SSRF guard + chữ ký `HMAC-SHA256` |

---

## 4. Chiến lược Migration (Flyway)

- Đặt migration tại `backend/src/main/resources/db/migration/`:
  - `V1__init_identity_and_tenancy.sql`
  - `V2__init_crm_and_sales.sql`
  - `V3__init_outsourcing_core.sql`
  - `V4__init_activities_notifications_audit.sql`
  - `V5__enable_rls_policies.sql`
  - `V6__auth_lookup_functions.sql`
  - `V7__invitation_lookup_functions.sql`
  - `V8__init_commercial_core.sql`
  - `V9__init_file_attachments.sql`
  - `V10__init_email_outbox.sql`
  - `V11__init_customer_success.sql`
  - `V12__init_custom_fields_workflows_webhooks.sql`
- **Toàn bộ bảng có `tenant_id` (từ `V1` đến `V12`) đều bật `ENABLE` và `FORCE ROW LEVEL SECURITY`.**
- Tuyệt đối không sửa file migration đã chạy trên môi trường chung; mọi thay đổi tiếp theo tạo file `V13__...` mới.
