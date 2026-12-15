# PRODUCT_SCOPE.md — TTNCRM

> **Phiên bản:** 1.0 | **Trạng thái:** Approved (MVP Scope) | **Cập nhật:** 2026-12-15  
> Tài liệu chốt phạm vi **MVP (Phase 1)** cho nền tảng **TTNCRM** nhằm kiểm soát scope chặt chẽ và tránh over-engineering.

---

## 1. Mục tiêu MVP (Phase 1)

Xây dựng phiên bản **MVP Thực chiến** chạy ổn định end-to-end cho một doanh nghiệp IT Outsourcing / Software House theo mô hình **Tier 1 Shared SaaS (Multi-tenant)** trong kiến trúc **Core Modular Monolith**.

MVP tập trung giải quyết trọn vẹn luồng nghiệp vụ cốt lõi từ lúc tiếp nhận khách hàng tiềm năng đến khi bàn giao dự án sang đội Delivery:

```text
Đăng ký Org & Mời team
  → Lead (Tiếp nhận)
  → Convert thành Account + Contact + Opportunity
  → Sales Pipeline + Activities/Tasks + Requirement Brief (Sales & Presales)
  → Closed Won → Sales-to-Delivery Handover (Bàn giao cho Delivery)
```

---

## 2. In-Scope — Phạm vi MVP (Phase 1)

### 2.1. Tenancy, AuthN & Onboarding
- **Tier 1 Shared SaaS:** Cô lập dữ liệu giữa các Organization ở tầng Application và PostgreSQL (Row-Level Security).
- **Self-service Signup:** Người dùng mới có thể đăng ký tài khoản và khởi tạo một Organization mới (mặc định trở thành `Org Admin`).
- **Member Invitation:** `Org Admin` tạo invite link/code (copy chia sẻ nội bộ) để mời thành viên mới tham gia Organization với role chỉ định. *(Chưa gửi email tự động ở MVP).*
- **Authentication:** Đăng nhập, đăng xuất, refresh/session an toàn, đổi mật khẩu.

### 2.2. Authorization (RBAC cố định)
Hỗ trợ **5 Role cố định** trong phạm vi Organization với Data Scope cơ bản (**All in Org** vs **Own / Assigned**):

| Role | Phạm vi truy cập chính trong MVP |
|---|---|
| `Org Admin` | Quản lý thành viên, invite, cấu hình Organization và toàn bộ dữ liệu trong Org |
| `Sales Manager` | Xem/quản lý toàn bộ Lead, Account, Contact, Opportunity, Handover và Dashboard team |
| `Sales Rep` | Quản lý Lead, Account, Contact, Opportunity, Activity được giao hoặc do mình tạo |
| `Presales` | Xem Opportunity được phân công/liên quan; tạo và cập nhật `Requirement Brief` |
| `Delivery` | Tiếp nhận, xem và xác nhận `Sales-to-Delivery Handover` cho các deal `Closed Won` |

### 2.3. Core CRM & Sales Pipeline
- **Lead Management:** Tạo, xem, sửa, tìm kiếm, lọc, gán người phụ trách (`Assign`), cập nhật trạng thái Lead, và **Convert Lead** (tạo đồng thời `Account`, `Contact`, `Opportunity` nếu chưa có).
- **Account & Contact Management:** Quản lý thông tin công ty khách hàng (`Account`) và danh sách người liên hệ (`Contact`) thuộc Account.
- **Opportunity & Sales Pipeline:**
  - Bộ **Stage mặc định cố định** (ví dụ: `New` → `Discovery` → `Proposal & Estimation` → `Negotiation` → `Closed Won` / `Closed Lost`).
  - Hỗ trợ xem danh sách và kéo/chuyển Stage (Kanban hoặc Stage selector), ghi nhận giá trị dự kiến, xác suất, ngày dự kiến chốt và lý do thua (`Lost Reason`).
- **Activity & Task Management:** Ghi nhận lịch sử tương tác (`Call`, `Meeting`, `Note`) và tạo `Task` nhắc việc gắn với Lead hoặc Opportunity.

### 2.4. IT Outsourcing Core (Điểm khác biệt MVP)
- **Requirement Brief (gắn Opportunity):**
  - Lưu trữ tóm tắt bài toán khách hàng: mô tả phạm vi, loại sản phẩm (Web/Mobile/System), tech stack dự kiến, timeline mong muốn, ngân sách dự kiến, ghi chú kỹ thuật từ `Presales`.
- **Sales-to-Delivery Handover (khi Opportunity = `Closed Won`):**
  - Tạo bản ghi Handover gắn với Opportunity đã thắng.
  - Bao gồm thông tin tóm tắt dự án, liên kết sang `Requirement Brief`, các cam kết/lưu ý quan trọng, danh sách checklist bàn giao cơ bản, và trạng thái tiếp nhận (`Pending` → `In Review` → `Accepted`) cho `Delivery`.

### 2.5. Hỗ trợ vận hành & Báo cáo cơ bản
- **Dashboard KPI cơ bản:** Tổng số Lead mới, tổng số & giá trị Opportunity theo từng Stage, tỉ lệ Win/Loss, số Task quá hạn/sắp tới hạn, số Handover chờ tiếp nhận.
- **In-app Notification:** Thông báo trong ứng dụng cho các sự kiện chính (được giao Lead/Opportunity, được phân công Presales, có Handover mới cho Delivery, Task đến hạn). *(Chưa gửi email/push ngoài).*
- **Audit Log cơ bản:** Ghi nhận ai đã làm gì, lúc nào cho các hành động trọng yếu (tạo/xóa/chuyển quyền thành viên, convert Lead, đổi Stage Opportunity, tạo/xác nhận Handover).

---

## 3. Out-of-Scope — Dời sang Phase 2+

Các hạng mục sau **không làm trong MVP** (tránh phình scope và over-engineering):

### Nghiệp vụ IT Outsourcing mở rộng (Phase 2)
- Resource Estimation chi tiết (bảng man-day theo từng vị trí/cấp bậc).
- Proposal Builder, Quotation (bảng giá nhiều phiên bản, xuất PDF), Contract & Milestone thanh toán.
- Customer Success, Renewal & Upselling.

### Nền tảng & Hạ tầng nâng cao (Phase 2+)
- **Satellite Services:** Tách `Notification / Email Worker` (RabbitMQ + Outbox Pattern + SMTP thật) hoặc `AI Service`.
- **File Upload / Object Storage:** Đính kèm tài liệu vào Requirement Brief / Proposal / Handover (S3 / MinIO).
- **Tier 2 (Dedicated DB) & Tier 3 (Dedicated Deployment):** Chỉ triển khai hạ tầng khi có nhu cầu Enterprise thực tế.
- **Multi-org Switcher:** UX chuyển đổi qua lại giữa nhiều Organization cho 1 user.

### Advanced Capabilities (Phase 2+)
- Custom Fields, Custom Pipeline Stages, Custom RBAC Matrix.
- Workflow Automation (rule engine If-This-Then-That).
- Email & Calendar Integration (Gmail/Outlook/Google Calendar), Webhooks.
- AI Capabilities (AI Assistant, Meeting Summary, Email Assistant, Lead Scoring).
- Advanced Analytics (Revenue Forecasting, Cohort/Loss analysis).

---

## 4. Tiêu chí hoàn thành MVP (MVP Exit Criteria)

1. Hoàn thành trọn vẹn luồng end-to-end: Đăng ký Org → Mời thành viên → Tạo & Convert Lead → Cập nhật Requirement Brief → Chuyển Opportunity sang `Closed Won` → Delivery xác nhận Handover.
2. Đảm bảo **Data Isolation (Tier 1)**: Mọi API nghiệp vụ đều có automated tests chứng minh không rò rỉ dữ liệu cross-tenant.
3. Đảm bảo phân quyền đúng theo **5 Role** cố định ở cả Backend (chính) và Frontend (UX).
4. Tài liệu API (`docs/api/openapi.yaml`) và tài liệu Database/Multi-tenancy đồng bộ với code thực tế.
