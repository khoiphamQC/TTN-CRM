<div align="center">
  <img src="./docs/assets/ttncrm-logo.svg" width="84" alt="TTNCRM logo" />
  <h1>TTNCRM</h1>
  <p>
    <strong>Enterprise Hybrid SaaS CRM dành cho IT Outsourcing & Software House</strong><br />
    Quản lý khép kín từ tiếp nhận <strong>Lead</strong>, khảo sát <strong>Requirement Brief</strong> đến bàn giao <strong>Delivery Handover</strong>.
  </p>

  <p>
    <a href="https://github.com/khoiphamQC/TTN-CRM/actions/workflows/ci.yml">
      <img src="https://github.com/khoiphamQC/TTN-CRM/actions/workflows/ci.yml/badge.svg" alt="CI Status" />
    </a>
    <img src="https://img.shields.io/badge/Java-21_LTS-ED8B00?style=flat-square&logo=openjdk&logoColor=white" alt="Java 21" />
    <img src="https://img.shields.io/badge/Next.js-16-000000?style=flat-square&logo=nextdotjs&logoColor=white" alt="Next.js 16" />
    <img src="https://img.shields.io/badge/PostgreSQL-16_RLS-4169E1?style=flat-square&logo=postgresql&logoColor=white" alt="PostgreSQL 16 RLS" />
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
  <summary>Xem thêm màn hình Sales Pipeline Kanban & Delivery Handovers</summary>
  <br />
  <p align="center">
    <img src="./docs/assets/screen-pipeline.png" alt="Sales Pipeline Kanban" width="100%" />
  </p>
  <p align="center">
    <img src="./docs/assets/screen-handovers.png" alt="Delivery Handovers" width="100%" />
  </p>
</details>

---

## Tại sao cần TTNCRM?

Các CRM phổ thông thường dừng lại ở bước chốt hợp đồng, khiến doanh nghiệp **IT Outsourcing** bị đứt gãy thông tin giữa **Sales**, **Presales** và **Delivery**.

**TTNCRM** giải quyết bài toán này trên một kiến trúc **Multi-Tenant Fail-Closed**:
- **Dây chuyền khép kín:** `Lead` → `Convert (Account + Contact + Deal)` → `Pipeline Kanban` → `Requirement Brief` → `Delivery Handover`.
- **Cô lập dữ liệu tuyệt đối:** PostgreSQL `FORCE ROW LEVEL SECURITY` kết hợp tách DB role `ttncrm_app` (`NOBYPASSRLS`).
- **Phân quyền thực chiến 5 Roles:** `ORG_ADMIN`, `SALES_MANAGER`, `SALES_REP`, `PRESALES`, `DELIVERY`.

---

## Kiến trúc hệ thống

```mermaid
flowchart LR
    UI["Next.js 16 + TypeScript\n(App Shell • TanStack Query • Zod)"] -->|HTTP-only Cookie / REST| API["Spring Boot Modular Monolith\n(Identity • Tenancy • CRM • Sales • Outsourcing)"]
    API -->|SET LOCAL app.current_tenant_id| DB[("PostgreSQL 16\nFlyway V1–V7 + FORCE RLS")]
```

| Nền tảng cốt lõi | Đặc tả kỹ thuật |
|---|---|
| **Multi-Tenancy Fail-Closed** | Xác thực JWT + HTTP-only Cookie; cô lập mọi bảng theo `tenant_id` qua `FORCE ROW LEVEL SECURITY`. |
| **Modular Monolith (Java 21)** | Tách rõ ranh giới `identity`, `tenancy`, `crm`, `sales`, `activities`, `outsourcing`, `notification`, `reporting`. |
| **IT Outsourcing Workflow** | Convert Lead atomic, 6 Pipeline Stages mặc định, `Requirement Brief` 1-1 và quy trình `Delivery Handover`. |
| **Quality & Security Gate** | JUnit 5 + Live PostgreSQL RLS Integration Tests, TypeScript strict, ESLint và GitHub Actions CI. |

---

## Tech Stack

<p align="left">
  <img src="https://skillicons.dev/icons?i=nextjs,react,ts,tailwind,java,spring,hibernate,postgres,docker,githubactions&perline=10" alt="TTNCRM Tech Stack" />
</p>

- **Frontend:** Next.js 16, React, TypeScript (`strict`), Tailwind CSS, TanStack Query, React Hook Form, Zod
- **Backend:** Java 21 LTS, Spring Boot 3.4, Spring Security (JWT), Spring Data JPA / Hibernate, Flyway, OpenAPI
- **Data & DevOps:** PostgreSQL 16 (`FORCE RLS`), Podman / Docker Compose, GitHub Actions

---

## Chạy nhanh bằng Docker / Podman (1 lệnh)

```bash
# Khởi chạy toàn bộ PostgreSQL 16 + Backend (:8080) + Frontend (:3000)
podman compose up -d --build
# (hoặc: docker compose up -d --build)
```

Mở ứng dụng tại **http://localhost:3000** và tài liệu API tại **http://localhost:8080/swagger-ui.html**.

<details>
<summary>Chạy từng service ở chế độ Dev (PostgreSQL container + Maven + Next dev)</summary>

### 1. Database (PostgreSQL 16)
```bash
podman compose up -d postgres
```

### 2. Backend (Spring Boot — `:8080`)
```bash
cd backend && ./mvnw spring-boot:run
```

### 3. Frontend (Next.js — `:3000`)
```bash
cd frontend && npm install && npm run dev
```

</details>

---

## Kiểm thử (Verification)

```bash
# Backend Unit & PostgreSQL RLS Integration Tests
cd backend && TTNCRM_IT_ENABLED=true ./mvnw test

# Frontend Typecheck, Lint & Production Build
cd frontend && npx next typegen && npx tsc --noEmit && npm run lint && npm run build
```
