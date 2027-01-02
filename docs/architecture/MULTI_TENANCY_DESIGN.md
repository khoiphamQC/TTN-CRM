# MULTI_TENANCY_DESIGN.md — TTNCRM

> **Phiên bản:** 2.0 | **Trạng thái:** Synchronized with `V1`–`V12` | **Phạm vi hiện tại:** Tier 1 — Shared SaaS (Tier 2 dự kiến Tuần 1 `v3.0`)  
> Thiết kế cô lập dữ liệu đa tổ chức (Multi-Tenancy) tuân thủ [AGENTS.md](../../AGENTS.md#L68-L82).

---

## 1. Mô hình triển khai & Nguyên tắc bất biến

MVP triển khai theo **Tier 1 — Shared SaaS**: nhiều Organization (`tenants`) dùng chung một Spring Boot Modular Monolith và một cụm PostgreSQL.

**3 nguyên tắc bất biến:**
1. **Không bao giờ tin `tenant_id` từ client** (header, query param, request body) nếu chưa xác thực.
2. **Defense-in-Depth (Bảo vệ nhiều lớp):** Cô lập đồng thời ở **Security Context** (Application) + **JPA/Query Scope** + **PostgreSQL Row-Level Security (RLS)**.
3. **Fail-Closed:** Nếu vì lỗi nào đó mà `tenant_id` chưa được gán vào DB session, PostgreSQL RLS phải trả về **0 dòng** (hoặc từ chối ghi), tuyệt đối không trả dữ liệu của tenant khác.

---

## 2. Cơ chế Auth & Xác định Tenant Context

### 2.1. Token & Cookie Strategy (Next.js ↔ Spring Boot)
- Sử dụng **JWT Access Token** (thời hạn ngắn, vd 15 phút) + **Opaque Refresh Token** lưu trong **HTTP-only, Secure, SameSite=Lax Cookie** (tránh lưu credential nhạy cảm vào `localStorage`).
- **Claims trong Access Token:** `sub` (`user_id`), `tid` (`tenant_id`), `role` (role trong tenant hiện tại), `jti`, `exp`.
- Khi gọi API nghiệp vụ, `TenantContextFilter` (chạy ngay sau `JwtAuthenticationFilter`) đọc `user_id` và `tenant_id` từ `Authentication` đã xác thực, kiểm tra trạng thái `ACTIVE` của `tenant` và `tenant_membership` (có thể cache ngắn trong request/memory), rồi gán vào `TenantContext`.

### 2.2. Vòng đời `TenantContext` trên Request Thread
```text
HTTP Request
  → JwtAuthenticationFilter (verify chữ ký JWT, set SecurityContext)
  → TenantContextFilter (set TenantContext = {tenantId, userId, role})
  → Controller → Service (@Transactional)
       └── Set PostgreSQL: app.current_tenant_id = tenantId (SET LOCAL)
  → finally block trong TenantContextFilter:
       └── BẮT BUỘC gọi TenantContext.clear() (tránh rò rỉ giữa các servlet thread)
```

---

## 3. Cô lập tầng Database (PostgreSQL RLS & HikariCP)

### 3.1. Nguyên tắc tài khoản Database (Bắt buộc)
- PostgreSQL mặc định **bỏ qua RLS** đối với `SUPERUSER` và role có thuộc tính `BYPASSRLS`, hoặc chính **table owner** nếu không bật `FORCE`.
- Do đó, phân tách 2 DB roles:
  1. `ttncrm_migrator` (table owner, dùng riêng cho **Flyway** chạy migration).
  2. `ttncrm_app` (application runtime user của Spring Boot/HikariCP — **không có `SUPERUSER`, không có `BYPASSRLS`**).
- Bật đồng thời cả hai lệnh trên mọi bảng có `tenant_id`:
  ```sql
  ALTER TABLE leads ENABLE ROW LEVEL SECURITY;
  ALTER TABLE leads FORCE ROW LEVEL SECURITY;
  ```

### 3.2. Chính sách RLS chuẩn (Fail-Closed)
Áp dụng cho **toàn bộ bảng tenant-scoped (`V1`–`V12`)**:
- Core (`V1`–`V5`): `tenant_memberships`, `tenant_invitations`, `leads`, `accounts`, `contacts`, `pipeline_stages`, `opportunities`, `requirement_briefs`, `delivery_handovers`, `handover_checklist_items`, `activities`, `tasks`, `notifications`, `audit_logs`.
- Commercial, Storage & Async (`V8`–`V10`): `resource_estimations`, `estimation_items`, `quotations`, `quotation_items`, `contracts`, `contract_milestones`, `file_attachments`, `email_outbox`.
- Post-Delivery & Automation (`V11`–`V12`): `customer_health_profiles`, `custom_field_definitions`, `custom_field_values`, `workflow_rules`, `workflow_executions`, `webhook_endpoints`, `webhook_deliveries`.

- Ngoài RLS, **Object Storage (MinIO/S3)** bắt buộc cô lập key theo prefix `{tenantId}/{entityType}/{entityId}/...` và **tải file** bắt buộc kiểm tra thêm quyền đọc đối tượng cha (**intra-tenant IDOR protection**).
- Background workers dùng hàm `SECURITY DEFINER` `list_tenant_ids_for_worker()` để lấy danh sách tenant rồi bind `set_config('app.current_tenant_id', :tenantId, true)` riêng cho từng tenant.
- **Multi-org Switcher (`POST /api/v1/auth/switch-tenant`):** Xác thực membership `ACTIVE` trong tenant đích rồi cấp lại cặp JWT Access/Refresh cookie mới; từ chối `403 TENANT_ACCESS_DENIED` nếu không thuộc tổ chức.
- **Fail-Fast JWT Secret:** `JwtService` từ chối khởi động nếu secret `< 32 bytes`, hoặc dùng secret mặc định `dev-only` khi bật profile `prod`/`production` hoặc `cookie.secure=true`.

```sql
CREATE POLICY tenant_isolation_policy ON leads
    USING (
        tenant_id = NULLIF(current_setting('app.current_tenant_id', true), '')::uuid
    )
    WITH CHECK (
        tenant_id = NULLIF(current_setting('app.current_tenant_id', true), '')::uuid
    );
```
- `current_setting('app.current_tenant_id', true)`: tham số `true` giúp không văng lỗi khi biến chưa được set; `NULLIF(..., '')` trả `NULL` → so sánh `tenant_id = NULL` luôn là `FALSE` (**Fail-Closed**).
- `WITH CHECK` chặn việc `INSERT`/`UPDATE` bản ghi mang `tenant_id` của tenant khác.

### 3.3. An toàn Connection Pool (HikariCP)
- Tuyệt đối **không dùng `SET app.current_tenant_id`** ở mức session, vì HikariCP tái sử dụng connection giữa các request khác tenant.
- Luôn dùng **`SET LOCAL`** (hoặc `set_config('app.current_tenant_id', :tenantId, true)` với `is_local = true`) **bên trong ranh giới `@Transactional`**. PostgreSQL tự động xóa biến `SET LOCAL` ngay khi transaction `COMMIT` hoặc `ROLLBACK`.
- Thực thi tự động qua **`TenantRlsAspect`** bọc quanh `@Transactional` và gọi **`TenantRlsService.bindTenantToTransaction(tenantId)`** (`SELECT set_config('app.current_tenant_id', :tenantId, true)`).
  - Nếu `TenantContext.getTenantId()` có giá trị → gọi `SELECT set_config('app.current_tenant_id', ?, true)`.
  - Nếu là luồng hệ thống trước khi có tenant (Signup, Login, Accept Invite) → dùng `TenantContext` rỗng và chỉ thao tác qua các hàm/policy được phép rõ ràng.

---

## 4. Xử lý các luồng đặc biệt (Pre-Tenant & Async)

| Luồng đặc biệt | Cách xử lý an toàn |
|---|---|
| **Self-service Signup** | Tạo `user` (bảng global) → tạo `tenant` → dùng `set_config(..., newTenantId, true)` trong cùng transaction để tạo `tenant_membership` (`ORG_ADMIN`) và seed 6 `pipeline_stages` mặc định. |
| **Login** | Tra cứu `users` theo email (global) → kiểm tra `tenant_memberships` (`ACTIVE`) của user để cấp JWT chứa `tid` và `role`. |
| **Accept Invitation** | Tra cứu `tenant_invitations` theo `token_hash` thông qua một `SECURITY DEFINER` function hoặc policy đọc có kiểm soát theo `token_hash`, xác thực hạn dùng → gán `set_config(..., invitation.tenant_id, true)` trước khi tạo `tenant_membership`. |
| **Spring `@Async` / `ApplicationEvent`** | Không tự kế thừa `ThreadLocal` của HTTP request. Mọi event/async job **bắt buộc mang theo `tenantId` & `actorId` trong payload**, thiết lập lại `TenantContext` trong worker thread và `clear()` trong `finally`. |
| **In-memory / Cache (nếu dùng sau này)** | Mọi cache key phải có prefix `tenant:{tenantId}:...`. |

---

## 5. Lộ trình mở rộng sang Tier 2 & Tier 3 (Sau MVP)

Nhờ tách `TenantContext` và `DataSource` routing rõ ràng từ đầu:
- **Tier 2 (Dedicated DB):** Chỉ cần bổ sung `TenantDataSourceRouter` (`AbstractRoutingDataSource`) ánh xạ `tenant_id → DataSource` riêng cho các Enterprise Tenant mà không phải sửa code nghiệp vụ ở các module CRM/Sales.
- **Tier 3 (Dedicated Deployment):** Đóng gói cùng image Docker + PostgreSQL riêng cho khách hàng.

---

## 6. Kiểm thử bắt buộc (Cross-Tenant Test Matrix)

Mọi module có dữ liệu tenant **bắt buộc có Integration Tests chạy trên PostgreSQL thật (Testcontainers)** kiểm chứng ít nhất các case sau:
1. **Cross-tenant Read:** User thuộc Tenant A gọi `GET /api/.../{id_cua_tenant_B}` → phải nhận `404` hoặc `403`, không trả dữ liệu.
2. **Cross-tenant Write/Delete:** User thuộc Tenant A thử `PUT/PATCH/DELETE` hoặc truyền `tenant_id` của Tenant B trong JSON body → bị chặn hoặc bỏ qua field client gửi, DB của Tenant B không đổi.
3. **Fail-closed DB check:** Thực thi query trực tiếp bằng `ttncrm_app` khi không set `app.current_tenant_id` → phải trả 0 rows.
4. **Connection Pool Reuse:** Chạy liên tiếp 2 request của Tenant A rồi Tenant B trên pool kích thước `maximumPoolSize = 1` → không rò rỉ dữ liệu từ Tenant A sang Tenant B.
