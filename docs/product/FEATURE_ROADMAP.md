# FEATURE_ROADMAP.md — TTNCRM (Lộ trình tới `v3.0.0`)

> **Phiên bản:** 1.0 | **Cập nhật:** 2027-01-02 | **Mục tiêu:** Hoàn thiện **TTNCRM v3.0.0** trong **2 tuần tới** (100% open-source / \$0)  
> Tài liệu kim chỉ nam cho cả **Product Owner** lẫn **AI Agent** bám sát để đi từ bản hiện tại (`v2.3` trên `main`) đến sản phẩm hoàn chỉnh cuối cùng.

---

## 1. Sản phẩm cuối cùng (`TTNCRM v3.0`) là gì & Giúp ích được gì?

Các CRM phổ thông (như HubSpot/Pipedrive bản cơ bản) thường **đứt gãy ngay sau khi chốt deal**, khiến công ty **IT Outsourcing / Software House** bị thất lạc thông tin giữa đội **Sales → Presales → Finance → Delivery → Customer Success**.

**TTNCRM** giải quyết trọn vẹn 1 vòng đời khép kín trên **một nền tảng Multi-Tenant SaaS bảo mật cao (`FORCE RLS`, \$0 vận hành nội bộ)**:

```mermaid
flowchart LR
    A["1. Lead & Account\n(Tiếp nhận khách)"] --> B["2. Pipeline & Brief\n(Sales + Presales)"]
    B --> C["3. Estimation & Quotation\n(Báo giá + Duyệt + File S3)"]
    C --> D["4. Contract & Milestones\n(Hợp đồng & Thu tiền)"]
    D --> E["5. Delivery Handover\n(Checklist bàn giao Dev)"]
    E --> F["6. Customer Success\n(Health Score, Renewal, Upsell)"]
    F -.->|Tạo Deal mở rộng| B
    G["Automation, Webhooks,\nEmail Outbox & Calendar .ics"] -.-> B
    H["Dashboard & Revenue Forecast\n(Analytics)"] -.-> D
```

### Giá trị thực tế cho từng nhóm người dùng
- **Sales Rep & Sales Manager:** Biết chính xác deal nào sắp chốt, doanh thu dự báo theo xác suất (`Weighted Pipeline`), lý do mất deal, gửi email & đặt lịch họp `.ics` ngay trong CRM, không bỏ sót khách hàng nhờ Workflow tự tạo Task.
- **Presales Engineer:** Có `Requirement Brief` & bảng `Resource Estimation` (man-day) ngay trên từng Opportunity, đính kèm tài liệu kỹ thuật an toàn trên MinIO/S3.
- **Delivery Manager:** Chỉ nhận dự án đã `Closed Won` kèm đầy đủ Brief, cam kết, rủi ro và checklist bàn giao rõ ràng (`PENDING → IN_REVIEW → ACCEPTED`).
- **Ban Giám đốc / Org Admin:** Kiểm soát cô lập dữ liệu tuyệt đối giữa nhiều công ty (`Multi-org Switcher`), phân quyền chi tiết (`Custom RBAC`), theo dõi Health Score & hợp đồng sắp hết hạn (`Renewal Alerts`), tích hợp hệ thống ngoài qua Webhooks ký `HMAC-SHA256`.

---

## 2. Hiện trạng tiến độ trên `main` (Đã hoàn thành ~80% — `v2.3`)

| Giai đoạn | Hạng mục chính | Trạng thái |
|---|---|---|
| **Phase 1 — MVP Core** | Auth/JWT/HttpOnly Cookie, Self-service Signup, Invite 7 ngày, RBAC 5 roles, `FORCE RLS` (`V1`–`V7`), Lead/Convert/Account/Contact, Pipeline Kanban, Brief, Handover, Activities/Tasks, In-app Notifications, Audit Log, Dashboard KPI | ✅ Đã merge `main` |
| **Phase 2 — Commercial & Platform** | Resource Estimation, Quotation (auto-version + duyệt), Contract & Milestones (`V8`), File Attachments S3/MinIO (`V9`), Email Worker RabbitMQ + Outbox + Mailpit (`V10`), Multi-org Switcher & Custom Pipeline Stages, Advanced Analytics & Revenue Forecast, Full-Stack Docker (6 containers) | ✅ Đã merge `main` |
| **Phase 3 — Đợt 1** | Customer Success, Health Score, Renewal Alerts (`≤30 ngày`) & tạo nhanh Upsell Opportunity (`V11`, PR #27) | ✅ Đã merge `main` |
| **Phase 3 — Đợt 2** | Custom Fields (`JSONB`), Workflow Automation (`CREATE_TASK` / `SEND_NOTIFICATION` / `DISPATCH_WEBHOOK`), Webhooks ký `HMAC-SHA256` + SSRF Guard (`V12`, PR #29) | ✅ Đã merge `main` |
| **Phase 3 — Đợt 3 + Security Audit** | Calendar iCalendar (`.ics` RFC 5545), Outbound CRM Email qua Outbox, vá Intra-Tenant IDOR (`AttachmentService.download`), RBAC cho Webhook/Workflow reads, fail-fast JWT Secret, CGNAT SSRF guard (PR #30) | ✅ Đã merge `main` |

**Baseline kiểm thử hiện tại:** `30/30` JUnit 5 + Live PostgreSQL RLS tests PASS · `11/11` Playwright E2E tests PASS · `57` Test Cases (`docs/testing/TEST_CASES.csv` đồng bộ Google Sheets) · `17` Next.js routes build sạch.

### Chủ động KHÔNG đưa vào `v3.0.0` (Giữ chi phí \$0 & an toàn)
- **AI tích hợp API ngoài (Gemini/OpenAI/Anthropic):** Tránh rủi ro lộ API key và phát sinh phí billing.
- **Google/Microsoft OAuth Sync 2 chiều:** Yêu cầu domain thương mại và kiểm định bảo mật CASA (đã thay thế hoàn toàn miễn phí bằng chuẩn **`.ics` iCalendar + Outbound Email Outbox**).
- **Tier 3 Dedicated Deployment / Kubernetes:** Chỉ triển khai khi có khách Enterprise thuê hạ tầng riêng thật.

---

## 3. Lộ trình 2 tuần cuối để chốt `TTNCRM v3.0.0` (AI Execution Playbook)

Mỗi mốc dưới đây tương ứng **1 nhánh feature riêng + 1 Pull Request gọn** vào `main`.

### Tuần 1 — Hoàn thiện Enterprise Architecture & Nâng tầm UI/UX

- [x] **W1-1 (Ngày 1–2): Custom RBAC Matrix, Redis Rate-Limiting & CSRF Hardening**
  - **Hạ tầng (\$0):** Thêm `redis:7-alpine` vào `compose.yml` (tùy chọn bật bằng env flag để unit test vẫn chạy không cần Redis).
  - **Bảo mật:** Rate-limit các endpoint public (`/api/v1/auth/login`, `/signup`, `/invitations/preview`, `/invitations/accept`); kiểm tra `Origin`/`Referer` cho request thay đổi trạng thái dùng Cookie (CSRF defense-in-depth).
  - **Nghiệp vụ (`V13`):** Bảng `tenant_role_permissions` (`FORCE RLS`) cho phép `ORG_ADMIN` bật/tắt quyền chi tiết theo role trong Organization (khóa cứng chống tự gỡ quyền admin của chính `ORG_ADMIN`).
  - **Exit Criteria:** Integration tests pass cho rate-limit, cross-tenant RBAC matrix và chống tự khóa `ORG_ADMIN`.

- [ ] **W1-2 (Ngày 3–4): Tier 2 Dedicated Database Routing**
  - **Kiến trúc:** Triển khai `TenantDataSourceRouter` (`AbstractRoutingDataSource`) + cấu hình registry ánh xạ Enterprise Tenant sang DB PostgreSQL riêng + chạy Flyway migration tự động cho từng tenant DB.
  - **Kiểm chứng (\$0):** Dựng thử 2 database PostgreSQL (`ttncrm` cho Tier 1 + `ttncrm_ent_demo` cho Tier 2) ngay trong Docker compose để chứng minh routing thật, không rò rỉ dữ liệu giữa 2 DB.
  - **Exit Criteria:** Integration test xác nhận Tenant Tier 1 và Tenant Tier 2 ghi/đọc tách biệt 100% ở 2 DB khác nhau.

- [ ] **W1-3 (Ngày 5–7): UI/UX Polish `v3.0` & Xuất Báo giá/Hợp đồng Print/PDF**
  - **Design System (Crisp Light High-Density, không gradient nặng):**
    - Collapsible Left Sidebar (`232px` ↔ icon rail `64px`, lưu trạng thái người dùng).
    - Full-width fluid workspace (tận dụng màn hình `1440px`, mật độ dữ liệu gọn sắc nét, bo góc `6px–8px`, viền mảnh `1px`, `tabular-nums`).
    - Cải thiện trang **Print/PDF View** (`@media print` sạch đẹp) cho **Quotation** và **Contract** để Sales xuất gửi khách hàng trực tiếp miễn phí (\$0).
    - Cập nhật lại ảnh chụp màn hình mới vào `docs/assets/` cho `README.md`.
  - **Exit Criteria:** `tsc --noEmit`, `npm run lint`, `npm run build` pass 0 lỗi; duyệt hình ảnh thực tế của các màn hình chính.

### Tuần 2 — QA Toàn diện, Vận hành & Phát hành `v3.0.0`

- [ ] **W2-1 (Ngày 8–10): Full-Coverage Playwright E2E & Performance Audit**
  - Viết bổ sung Playwright E2E specs cho toàn bộ luồng mới:
    - `customer-success.spec.ts` (Health Score, Renewal alert, Upsell).
    - `automation-fields-webhooks.spec.ts` (Custom Fields trên Deal/Lead, Workflow rule trigger, Webhook SSRF & Test Ping).
    - `calendar-email.spec.ts` (Gửi Email từ CRM, đặt lịch họp & tải `.ics`).
    - `custom-rbac.spec.ts` (Phân quyền tùy chỉnh & rate-limit).
  - Rà soát truy vấn Backend tránh N+1, kiểm tra index PostgreSQL trên các truy vấn Dashboard/Analytics.
  - Đồng bộ đầy đủ `docs/testing/TEST_CASES.csv` lên Google Sheets (`MVP Test Cases`).
  - **Exit Criteria:** Toàn bộ Playwright E2E suite pass 100%, không có regression.

- [ ] **W2-2 (Ngày 11–12): Vận hành, Production Profile & Demo Seed 1 lệnh**
  - Tạo profile `application-prod.yml` tắt Swagger UI (`/swagger-ui/**`, `/v3/api-docs/**`), bật `cookie.secure=true` và bắt buộc biến môi trường bí mật.
  - Tạo tài liệu vận hành gọn thực chiến:
    - `docs/operations/DEPLOYMENT.md` (hướng dẫn deploy Docker/VPS, cấu hình env, checklist bảo mật trước go-live).
    - `docs/operations/BACKUP_RECOVERY.md` (backup & restore PostgreSQL + MinIO).
  - Đưa script seed dữ liệu mẫu vào `infra/scripts/seed-demo.mjs` để ai clone repo về cũng nạp dữ liệu demo trải nghiệm ngay trong 5 giây.

- [ ] **W2-3 (Ngày 13–14): Final Full-Stack Docker Freeze & Release `v3.0.0`**
  - Chạy **1 lần cuối** `podman compose up -d --build`, kiểm chứng toàn bộ container healthy.
  - Chạy full JUnit + Live PostgreSQL RLS + Playwright E2E trực tiếp trên stack Docker.
  - Quét bảo mật cuối cùng (`git log`, secrets, OWASP checklist).
  - Cập nhật `README.md` bản chốt `v3.0.0`, tạo Git tag **`v3.0.0`** và GitHub Release.

---

## 4. Quy tắc bắt buộc cho AI khi thực thi Roadmap

1. **1 Milestone = 1 Nhánh (`feature/...` hoặc `refactor/...`) = 1 Pull Request.** Không sửa trực tiếp trên `main`.
2. **Chi phí \$0:** Chỉ dùng thư viện/image mã nguồn mở chạy local/Docker. Không thêm dịch vụ trả phí hay API key ngoài.
3. **Đồng bộ sau mỗi PR:** Cập nhật `docs/api/openapi.yaml`, `docs/testing/TEST_CASES.csv` (newline thật trong ô CSV, sắp xếp theo Module), tick `[x]` trong file `FEATURE_ROADMAP.md` này, và chạy kiểm tra bảo mật trước khi `git push`.
4. **Quy tắc Docker lúc dev:** Chỉ bật hạ tầng (`postgres`, `minio`, `rabbitmq`, `mailpit`, và `redis` sau W1-1) bằng Docker; chạy code/test bằng `./mvnw` và `npm`. Chỉ chạy `podman compose up -d --build` 1 lần cuối ở **W2-3**.

---

## 5. Tiêu chí hoàn thành sản phẩm cuối cùng (`v3.0.0` Exit Criteria)

- [ ] Trọn vẹn vòng đời từ **Lead → Pipeline/Brief → Estimation/Quotation/PDF → Contract/Milestones → Handover → Customer Success/Renewal/Upsell** chạy mượt end-to-end.
- [ ] An toàn **Multi-Tenant Tier 1 (`FORCE RLS`) + Tier 2 (Dedicated DB Routing)** kèm automated cross-tenant tests xanh 100%.
- [ ] Đạt baseline bảo mật: JWT fail-fast, intra-tenant IDOR protection, SSRF guard, HMAC-SHA256 webhooks, rate-limiting & CSRF hardening, 0 secrets lộ lọt.
- [ ] Toàn bộ JUnit + Playwright E2E tests xanh trên bản build **Full-Stack Docker**.
- [ ] Bộ tài liệu (`README.md`, `FEATURE_ROADMAP.md`, `PRODUCT_SCOPE.md`, `DATABASE_DESIGN.md`, `MULTI_TENANCY_DESIGN.md`, `BUSINESS_RULES.md`, `openapi.yaml`, `TEST_PLAN.md`, `TEST_CASES.csv`, `DEPLOYMENT.md`, `BACKUP_RECOVERY.md`) đồng bộ 100% với code thực tế.
