# PRODUCT_SCOPE.md — TTNCRM

> **Phiên bản:** 2.0 | **Trạng thái:** Active (Phase 1–3 Progress) | **Cập nhật:** 2027-01-02  
> Tài liệu chốt phạm vi tính năng **TTNCRM** từ MVP đến sản phẩm hoàn chỉnh **`v3.0.0`** (chi tiết lịch trình 2 tuần cuối xem tại [FEATURE_ROADMAP.md](./FEATURE_ROADMAP.md)).

---

## 1. Mục tiêu sản phẩm

Xây dựng nền tảng **Enterprise Hybrid SaaS CRM** hoàn chỉnh cho doanh nghiệp **IT Outsourcing / Software House** (chi phí \$0, 100% open-source), quản lý khép kín toàn bộ vòng đời khách hàng:

```text
Lead → Account + Contact + Opportunity
  → Pipeline Kanban (Custom Stages) + Brief + Custom Fields + Activities/Tasks/Email/.ics
  → Resource Estimation → Quotation (Versioning + Duyệt + File S3)
  → Closed Won → Contract & Payment Milestones + Sales-to-Delivery Handover
  → Customer Success (Health Score, Renewal Alerts & Upselling)
  → Dashboard KPI & Advanced Analytics (Revenue Forecasting)
```

---

## 2. Trạng thái phạm vi tính năng

### 2.1. Phase 1 — MVP Core (✅ Hoàn thành 100%)
- **Tenancy, AuthN & Onboarding:** Tier 1 Shared SaaS (`FORCE ROW LEVEL SECURITY`), Self-service Signup, Login/Logout/Refresh bằng JWT + HTTP-only Cookie, Invite Link 7 ngày.
- **Authorization (RBAC 5 Role cố định):** `ORG_ADMIN`, `SALES_MANAGER`, `SALES_REP`, `PRESALES`, `DELIVERY` kèm Data Scope (**All** vs **Own / Assigned**).
- **Core CRM & Sales Pipeline:** Lead Management & Atomic Convert, Account & Contact, Opportunity & Pipeline Kanban (6 stages mặc định), Activities & Tasks.
- **IT Outsourcing Core:** `Requirement Brief` (1-1 với Opportunity), `Sales-to-Delivery Handover` (checklist & vòng đời `PENDING → IN_REVIEW → ACCEPTED / REJECTED`).
- **Vận hành cơ bản:** Dashboard KPI theo vai trò, In-app Notification, Audit Log bất biến.

### 2.2. Phase 2 — Commercial & Nền tảng mở rộng (✅ Hoàn thành 100%)
- **Commercial Core (`V8`):** `Resource Estimation` (man-days, `DECIMAL`), `Quotation` (auto-versioning, phê duyệt `ORG_ADMIN`/`SALES_MANAGER`), `Contract & Payment Milestones` (`PLANNED → INVOICED → PAID`).
- **File Attachments (`V9`):** Upload/tải/xóa file qua S3/MinIO cô lập path `{tenantId}/{entityType}/{entityId}/...`, whitelist định dạng, tối đa 10MB, kiểm tra quyền intra-tenant IDOR.
- **Async Email Worker (`V10`):** Outbox Pattern + RabbitMQ + Dead-Letter Queue + SMTP/Mailpit + `DueReminderWorker` (nhắc hạn task/milestone chống trùng bằng `dedup_key`).
- **Multi-org Switcher & Custom Pipeline Stages:** Chuyển nhanh Organization (cấp lại JWT/Cookie) và tùy biến stages (thêm/sửa/sắp xếp/xóa an toàn).
- **Advanced Analytics & Revenue Forecasting:** Weighted Pipeline, dự báo doanh thu 3/6/12 tháng, Stage Breakdown, Loss Reason Analysis, Avg Sales Cycle, Sales Rep Leaderboard.

### 2.3. Phase 3 — Đợt 1–3 & Security Hardening (✅ Hoàn thành 100%)
- **Customer Success, Renewal & Upselling (`V11`):** Theo dõi hợp đồng sau bàn giao, `Health Score` (0–100), cảnh báo hết hạn `≤30 ngày`, tạo nhanh `Upsell Opportunity`.
- **Custom Fields, Workflow Automation & Webhooks (`V12`):** Trường động `JSONB` (`TEXT`/`NUMBER`/`DATE`/`SELECT`) cho `LEAD`/`OPPORTUNITY`, rule engine (`LEAD_CREATED`/`OPPORTUNITY_WON`/`OPPORTUNITY_LOST` → `CREATE_TASK`/`SEND_NOTIFICATION`/`DISPATCH_WEBHOOK`), Webhooks ký `HMAC-SHA256` kèm SSRF guard.
- **Calendar `.ics` & Outbound Email:** Xuất lịch họp RFC 5545 (`.ics`) tương thích Google Calendar / Outlook / Apple Calendar; gửi email trực tiếp từ `Lead`/`Opportunity` qua Email Outbox.
- **Security Hardening:** Vá intra-tenant IDOR tải file, RBAC cho đọc Webhook/Workflow, fail-fast JWT Secret trên production, chặn CGNAT `100.64.0.0/10`.

### 2.4. Phần còn lại của lộ trình 2 tuần tới `v3.0.0` (⏳ Xem [FEATURE_ROADMAP.md](./FEATURE_ROADMAP.md))
- Custom RBAC Matrix (`V13`), Redis Rate-Limiting & CSRF Hardening.
- Tier 2 Dedicated Database Routing (kiểm chứng với 2 DB PostgreSQL trong Docker).
- UI/UX Polish `v3.0` (Collapsible Sidebar, Full-width Crisp Light) & Print/PDF View cho Quotation/Contract.
- Full-Coverage Playwright E2E, Production Profile, Deployment/Backup Docs & Release tag `v3.0.0`.

---

## 3. Out-of-Scope (Chủ động loại khỏi `v3.0.0`)

Các hạng mục sau **không đưa vào `v3.0.0`** nhằm giữ nguyên tắc **\$0 chi phí, không phụ thuộc bên thứ 3 và tránh over-engineer**:
- **AI Capabilities (API ngoài):** AI Assistant, Meeting Summary, Lead Scoring cần API key trả phí/bên ngoài.
- **Gmail / Outlook / Google Calendar OAuth 2 chiều:** Đòi hỏi domain thương mại & kiểm định bảo mật CASA (đã thay thế bằng chuẩn `.ics` + SMTP Outbox).
- **Tier 3 Dedicated Deployment / Kubernetes:** Chỉ triển khai khi có khách hàng Enterprise thuê hạ tầng riêng thực tế.
