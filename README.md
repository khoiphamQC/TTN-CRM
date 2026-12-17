<p align="center">
  <img src="./docs/assets/ttncrm-logo.svg" width="76" alt="TTNCRM logo" />
</p>

<h2 align="center">TTNCRM — Enterprise IT Outsourcing CRM</h2>

<p align="center">
  Quản lý trọn vòng đời kinh doanh phần mềm từ <strong>Lead</strong>, <strong>Requirement Brief</strong> đến <strong>Sales-to-Delivery Handover</strong>.
</p>

<p align="center">
  <a href="./docs/product/PRODUCT_SCOPE.md">Product Scope</a> ·
  <a href="./docs/business/BUSINESS_RULES.md">Business Rules</a> ·
  <a href="./docs/architecture/DATABASE_DESIGN.md">Database Design</a> ·
  <a href="./docs/architecture/MULTI_TENANCY_DESIGN.md">Multi-Tenancy RLS</a> ·
  <a href="./docs/api/openapi.yaml">OpenAPI</a> ·
  <a href="./docs/testing/TEST_CASES.csv">Test Cases</a>
</p>

<br />

# Why TTNCRM

Các CRM phổ thông dừng lại ở bước chốt đơn, khiến doanh nghiệp **IT Outsourcing & Software House** bị đứt gãy thông tin giữa **Sales, Presales và Delivery**.  
**TTNCRM** chuẩn hóa toàn bộ quy trình trên một nền tảng **Hybrid SaaS Multi-Tenant**: cô lập dữ liệu chặt chẽ bằng **PostgreSQL Row-Level Security (RLS)**, phân quyền theo 5 vai trò thực chiến và gắn liền `Requirement Brief` với `Sales-to-Delivery Handover`.

<br />

# Architecture

```mermaid
flowchart LR
    UI["Next.js 16 + TypeScript\n(App Shell • TanStack Query • Zod)"] -->|HTTP-only Cookie / REST| API["Spring Boot Modular Monolith\n(Identity • Tenancy • CRM • Sales • Outsourcing)"]
    API -->|SET LOCAL app.current_tenant_id| DB[("PostgreSQL 16\nFlyway V1–V7 + FORCE RLS")]
```

<table>
  <tr>
    <td width="50%" valign="top">
      <strong>Multi-Tenancy Fail-Closed</strong><br />
      Xác thực JWT + HTTP-only Cookie; tách DB role <code>ttncrm_migrator</code> và <code>ttncrm_app</code> (<code>NOBYPASSRLS</code>) với <code>FORCE ROW LEVEL SECURITY</code>.
    </td>
    <td width="50%" valign="top">
      <strong>Core Modular Monolith</strong><br />
      Java 21 + Spring Boot giữ ACID transaction cho nghiệp vụ lõi; tách Satellite Services (Email/AI) có kiểm soát ở Phase 2+.
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <strong>RBAC 5 Vai trò cố định</strong><br />
      <code>ORG_ADMIN</code>, <code>SALES_MANAGER</code>, <code>SALES_REP</code>, <code>PRESALES</code>, <code>DELIVERY</code> với data scope rõ ràng.
    </td>
    <td width="50%" valign="top">
      <strong>IT Outsourcing Core</strong><br />
      Convert Lead atomic, 6 Pipeline Stages mặc định, <code>Requirement Brief</code> và quy trình bàn giao <code>Delivery Handover</code>.
    </td>
  </tr>
</table>

<br />

# Quickstart

### 1. Database (PostgreSQL 16)
```bash
podman compose up -d
```

### 2. Backend (Spring Boot — `:8080`)
```bash
# Chạy trực tiếp nếu máy có JDK 21:
cd backend && ./mvnw spring-boot:run

# Hoặc chạy qua container JDK 21 (khi host chỉ có JRE):
podman run --rm --network host \
  -v "$PWD/backend:/app:Z" -v "$HOME/.m2:/root/.m2:Z" \
  -w /app docker.io/library/eclipse-temurin:21-jdk ./mvnw spring-boot:run
```

### 3. Frontend (Next.js — `:3000`)
```bash
cd frontend && npm install && npm run dev
```
Mở ứng dụng tại **http://localhost:3000** và Swagger UI tại **http://localhost:8080/swagger-ui.html**.

<br />

# Verification

```bash
# Backend Unit & PostgreSQL RLS Integration Tests
cd backend && TTNCRM_IT_ENABLED=true ./mvnw test

# Frontend Typecheck, Lint & Production Build
cd frontend && npx next typegen && npx tsc --noEmit && npm run lint && npm run build
```

<br />

# Tech Stack

<p>
  <strong>Frontend</strong><br />
  <img src="https://img.shields.io/badge/Next.js_16-000000?style=for-the-badge&logo=nextdotjs&logoColor=white" alt="Next.js 16" />
  <img src="https://img.shields.io/badge/React_19-20232A?style=for-the-badge&logo=react&logoColor=61DAFB" alt="React" />
  <img src="https://img.shields.io/badge/TypeScript-3178C6?style=for-the-badge&logo=typescript&logoColor=white" alt="TypeScript" />
  <img src="https://img.shields.io/badge/Tailwind_CSS-0F172A?style=for-the-badge&logo=tailwindcss&logoColor=38BDF8" alt="Tailwind CSS" />
  <img src="https://img.shields.io/badge/TanStack_Query-FF4154?style=for-the-badge&logo=reactquery&logoColor=white" alt="TanStack Query" />
  <img src="https://img.shields.io/badge/React_Hook_Form-EC5990?style=for-the-badge&logo=reacthookform&logoColor=white" alt="React Hook Form" />
  <img src="https://img.shields.io/badge/Zod-3E67B1?style=for-the-badge&logo=zod&logoColor=white" alt="Zod" />
</p>

<p>
  <strong>Backend</strong><br />
  <img src="https://img.shields.io/badge/Java_21_LTS-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white" alt="Java 21" />
  <img src="https://img.shields.io/badge/Spring_Boot_3.4-6DB33F?style=for-the-badge&logo=springboot&logoColor=white" alt="Spring Boot" />
  <img src="https://img.shields.io/badge/Spring_Security-6DB33F?style=for-the-badge&logo=springsecurity&logoColor=white" alt="Spring Security" />
  <img src="https://img.shields.io/badge/Hibernate-59666C?style=for-the-badge&logo=hibernate&logoColor=white" alt="Hibernate" />
  <img src="https://img.shields.io/badge/Flyway-CC0200?style=for-the-badge&logo=flyway&logoColor=white" alt="Flyway" />
  <img src="https://img.shields.io/badge/OpenAPI-6BA539?style=for-the-badge&logo=openapiinitiative&logoColor=white" alt="OpenAPI" />
</p>

<p>
  <strong>Data & DevOps</strong><br />
  <img src="https://img.shields.io/badge/PostgreSQL_16_(RLS)-4169E1?style=for-the-badge&logo=postgresql&logoColor=white" alt="PostgreSQL 16" />
  <img src="https://img.shields.io/badge/Podman-892CA0?style=for-the-badge&logo=podman&logoColor=white" alt="Podman" />
  <img src="https://img.shields.io/badge/Docker-2496ED?style=for-the-badge&logo=docker&logoColor=white" alt="Docker" />
  <img src="https://img.shields.io/badge/GitHub_Actions-2088FF?style=for-the-badge&logo=githubactions&logoColor=white" alt="GitHub Actions" />
</p>
