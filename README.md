<div align="center">
  <img src="./docs/assets/ttncrm-logo.svg" width="84" alt="TTNCRM logo" />
  <h1>TTNCRM</h1>
  <p>
    <strong>Enterprise Hybrid SaaS CRM dành cho IT Outsourcing & Software House</strong><br />
    Quản lý khép kín từ tiếp nhận <strong>Lead</strong>, <strong>Requirement Brief</strong>, <strong>Estimation &amp; Quotation</strong>, <strong>Contract &amp; Milestones</strong> đến bàn giao <strong>Delivery Handover</strong>.
  </p>

  <p>
    <a href="https://github.com/khoiphamQC/TTN-CRM/actions/workflows/ci.yml">
      <img src="https://github.com/khoiphamQC/TTN-CRM/actions/workflows/ci.yml/badge.svg" alt="CI Status" />
    </a>
    <img src="https://img.shields.io/badge/Java-21_LTS-ED8B00?style=flat-square&logo=openjdk&logoColor=white" alt="Java 21" />
    <img src="https://img.shields.io/badge/Next.js-16-000000?style=flat-square&logo=nextdotjs&logoColor=white" alt="Next.js 16" />
    <img src="https://img.shields.io/badge/PostgreSQL-16_RLS-4169E1?style=flat-square&logo=postgresql&logoColor=white" alt="PostgreSQL 16 RLS" />
    <img src="https://img.shields.io/badge/MinIO-S3_Storage-C72E49?style=flat-square&logo=minio&logoColor=white" alt="MinIO S3" />
    <img src="https://img.shields.io/badge/RabbitMQ-Email_Worker-FF6600?style=flat-square&logo=rabbitmq&logoColor=white" alt="RabbitMQ" />
  </p>

  <p>
    <a href="./docs/product/PRODUCT_SCOPE.md">Product Scope</a> ·
    <a href="./docs/business/BUSINESS_RULES.md">Business Rules</a> ·
    <a href="./docs/architecture/DATABASE_DESIGN.md">Database Design</a> ·
    <a href="./docs/architecture/MULTI_TENANCY_DESIGN.md">Multi-Tenancy RLS</a> ·
    <a href="./docs/api/openapi.yaml">OpenAPI</a> ·
    <a href="./docs/testing/TEST_CASES.csv">Test Cases</a>
  </p>
</div>

---

## Giao diện thực tế

<p align="center">
  <img src="./docs/assets/screen-dashboard.png" alt="TTNCRM Dashboard KPI" width="100%" />
</p>

<details>
  <summary>Xem thêm màn hình Sales Pipeline Kanban &amp; Delivery Handovers</summary>
  <br />
  <p align="center">
    <img src="./docs/assets/screen-pipeline.png" alt="Sales Pipeline Kanban" width="100%" />
  </p>
  <p align="center">
    <img src="./docs/assets/screen-handovers.png" alt="Delivery Handovers" width="100%" />
  </p>
</details>

---

## Tính năng cốt lõi (Phase 1 – Phase 3)

> Xem lộ trình hoàn thiện **`v3.0.0`** trong 2 tuần tới tại **[docs/product/FEATURE_ROADMAP.md](./docs/product/FEATURE_ROADMAP.md)** · Phạm vi: [PRODUCT_SCOPE.md](./docs/product/PRODUCT_SCOPE.md) · Thiết kế DB: [DATABASE_DESIGN.md](./docs/architecture/DATABASE_DESIGN.md) · Multi-Tenancy: [MULTI_TENANCY_DESIGN.md](./docs/architecture/MULTI_TENANCY_DESIGN.md) · Business Rules: [BUSINESS_RULES.md](./docs/business/BUSINESS_RULES.md) · Test Plan: [TEST_PLAN.md](./docs/testing/TEST_PLAN.md).

Các CRM phổ thông thường dừng lại ở bước chốt deal, khiến doanh nghiệp **IT Outsourcing** bị đứt gãy thông tin giữa **Sales**, **Presales** và **Delivery**. **TTNCRM** giải quyết trọn vòng đời trên kiến trúc **Multi-Tenant Fail-Closed**:

- **Core CRM &amp; Sales Pipeline:** `Lead` → `Convert (Account + Contact + Opportunity)` → `Pipeline Kanban` (hỗ trợ **Custom Pipeline Stages**: thêm, sửa, sắp xếp, xóa an toàn) → `Activities &amp; Tasks` → `Dashboard KPI` &amp; **Advanced Analytics** (`Revenue Forecast`, `Stage Breakdown`, `Loss Reason Analysis`, `Sales Rep Leaderboard`).
- **Multi-org Workspace Switcher:** Tài khoản thuộc nhiều Organization có thể chuyển nhanh trực tiếp từ sidebar với cơ chế cấp lại JWT/Refresh Cookie cô lập tuyệt đối theo tenant đích.
- **IT Outsourcing &amp; Commercial Core:** `Requirement Brief` (1-1) → `Resource Estimation` (tính man-days &amp; cost bằng `DECIMAL`) → `Quotation` (auto-versioning, phê duyệt `ORG_ADMIN`/`SALES_MANAGER`) → `Contract &amp; Payment Milestones` (`PLANNED → INVOICED → PAID`) → `Delivery Handover` kèm checklist → **Customer Success &amp; Renewal** (`Health Score`, cảnh báo gia hạn `≤30d`, tạo nhanh `Upsell Opportunity`).
- **File Attachments (S3 / MinIO):** Đính kèm tài liệu cho `Requirement Brief`, `Quotation`, `Contract`; cô lập path `{tenantId}/{entityType}/{entityId}/...` và kiểm soát định dạng an toàn.
- **Async Email Worker (Outbox + RabbitMQ + SMTP/Mailpit):** Tự động gửi email mời thành viên, thông báo duyệt báo giá và quét nhắc hạn Task/Milestone có chống trùng (`dedup_key`) và retry backoff.
- **Custom Fields, Workflow Automation &amp; Webhooks:** Trường động JSONB cho `LEAD`/`OPPORTUNITY` có validate kiểu/bắt buộc; rule tự động (`LEAD_CREATED`, `OPPORTUNITY_WON`, `OPPORTUNITY_LOST` → `CREATE_TASK`/`SEND_NOTIFICATION`/`DISPATCH_WEBHOOK`); Webhook ký `HMAC-SHA256` kèm SSRF guard.
- **Calendar iCalendar (`.ics`) &amp; Outbound CRM Email:** Gửi email trực tiếp từ `Lead`/`Opportunity` qua Email Outbox (lưu vào `Activities Timeline`), đặt lịch họp chuẩn RFC 5545 xuất file `.ics` tương thích Google Calendar / Outlook / Apple Calendar.
- **Cô lập dữ liệu tuyệt đối:** PostgreSQL `FORCE ROW LEVEL SECURITY` (`V1`–`V12`) kết hợp DB role `ttncrm_app` (`NOBYPASSRLS`) và phân quyền 5 roles (`ORG_ADMIN`, `SALES_MANAGER`, `SALES_REP`, `PRESALES`, `DELIVERY`).

---

## Kiến trúc hệ thống

```mermaid
flowchart LR
    UI["Next.js 16 + TypeScript\n(App Shell • TanStack Query • Zod)"] -->|HTTP-only Cookie / REST| API["Spring Boot Modular Monolith\n(CRM • Sales • Commercial • Attachment • Notification)"]
    API -->|SET LOCAL app.current_tenant_id| DB[("PostgreSQL 16\nFlyway V1–V10 + FORCE RLS")]
    API -->|S3 API / Tenant Prefix| S3[("MinIO\nObject Storage")]
    API -->|Outbox Relay| MQ["RabbitMQ\n(Exchange + DLQ)"]
    MQ -->|Email Consumer| SMTP["SMTP / Mailpit"]
```

| Nền tảng cốt lõi | Đặc tả kỹ thuật |
|---|---|
| **Multi-Tenancy Fail-Closed** | Xác thực JWT + HTTP-only Cookie; cô lập mọi bảng theo `tenant_id` qua `FORCE ROW LEVEL SECURITY`. |
| **Modular Monolith (Java 21)** | Tách rõ ranh giới `identity`, `tenancy`, `crm`, `sales`, `activities`, `outsourcing`, `commercial`, `attachment`, `notification`, `reporting`. |
| **Async Outbox &amp; Object Storage** | Giao tiếp S3-compatible qua MinIO; gửi email tin cậy theo Outbox Pattern + RabbitMQ + Dead-Letter Queue. |
| **Quality &amp; Security Gate** | JUnit 5 + Live PostgreSQL RLS Integration Tests (`30` tests), Playwright E2E/Feature suite (`11` tests), TypeScript strict &amp; CI. |

---

## Tech Stack

<p align="left">
  <img src="https://skillicons.dev/icons?i=nextjs,react,ts,tailwind,java,spring,hibernate,postgres,rabbitmq,docker,githubactions&perline=11" alt="TTNCRM Tech Stack" />
</p>

- **Frontend:** Next.js 16, React, TypeScript (`strict`), Tailwind CSS, TanStack Query, React Hook Form, Zod
- **Backend:** Java 21 LTS, Spring Boot 3.4, Spring Security (JWT), Spring Data JPA / Hibernate, Spring AMQP, Spring Mail, AWS S3 SDK v2, Flyway, OpenAPI
- **Infra &amp; QA:** PostgreSQL 16 (`FORCE RLS`), MinIO (S3), RabbitMQ 3.13, Mailpit (SMTP test), Podman / Docker Compose, Playwright, GitHub Actions

---

## Chạy hệ thống

### 1. Full Stack bằng Docker / Podman (1 lệnh)

```bash
podman compose up -d --build
# (hoặc: docker compose up -d --build)
```

| Service | URL mặc định | Ghi chú |
|---|---|---|
| **Web App (Next.js)** | http://localhost:3000 | Giao diện CRM |
| **Backend API &amp; Swagger** | http://localhost:8080/swagger-ui.html | REST API &amp; OpenAPI docs |
| **Mailpit Web UI** | http://localhost:8025 | Hộp thư kiểm thử email local (`SMTP :1025`) |
| **MinIO Console** | http://localhost:9001 | Quản lý file S3 (`API :9000`) |
| **RabbitMQ Management** | http://localhost:15672 | Giám sát queue `ttncrm.email.queue` &amp; `dlq` |

<details>
<summary>2. Chế độ Dev nhanh (chỉ chạy Infra bằng Docker + chạy code trực tiếp)</summary>

```bash
# 1. Khởi chạy hạ tầng dev (PostgreSQL + MinIO + RabbitMQ + Mailpit)
podman compose up -d postgres minio rabbitmq mailpit

# 2. Backend (Spring Boot — :8080)
podman run --rm --network host -v "$PWD/backend:/app:Z" -v "$HOME/.m2:/root/.m2:Z" -w /app docker.io/library/eclipse-temurin:21-jdk ./mvnw spring-boot:run

# 3. Frontend (Next.js — :3000)
cd frontend && npm install && npm run dev
```

</details>

---

## Kiểm thử (Verification)

```bash
# Backend Unit & Live PostgreSQL RLS Integration Tests
podman run --rm --network host -e TTNCRM_IT_ENABLED=true -v "$PWD/backend:/app:Z" -v "$HOME/.m2:/root/.m2:Z" -w /app docker.io/library/eclipse-temurin:21-jdk ./mvnw test

# Frontend Typecheck, Lint & Production Build
cd frontend && npx next typegen && npx tsc --noEmit && npm run lint && npm run build

# Playwright E2E & Feature Tests (khi app đang chạy tại :3000)
cd tests && npx playwright test
```
