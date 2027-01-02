# TEST PLAN — TTNCRM

**Version:** 2.0  
**Date:** 2027-01-02  
**Author:** khoiphamQC  
**Security Classification:** Internal

> **Baseline hiện tại (trên `main`):** `30/30` JUnit 5 + Live PostgreSQL RLS integration tests PASS · `11/11` Playwright E2E/Feature tests PASS · `57` Test Cases trong [TEST_CASES.csv](./TEST_CASES.csv) (đồng bộ Google Sheets `MVP Test Cases`). Kế hoạch mở rộng Playwright E2E cho Phase 3 xem tại [FEATURE_ROADMAP.md](../product/FEATURE_ROADMAP.md) (mốc **W2-1**).

---

## Document History

| Version | Change Date | By | Description |
|---|---|---|---|
| 1.0 | 2026-12-17 | khoiphamQC & AI Agent | Khởi tạo Test Plan chuẩn cho TTNCRM MVP Phase 1 (Slice 1 → Slice 5) |
| 2.0 | 2027-01-02 | khoiphamQC & AI Agent | Đồng bộ phạm vi Phase 1–3 (`30` JUnit/RLS, `11` Playwright E2E, `57` Test Cases) |

### Approvers

| Name | Role | Signature | Date | Version |
|---|---|---|---|---|
| khoiphamQC | QC / Product Owner | | | 1.0 |

### Confidentiality

Tài liệu nội bộ phục vụ kiểm thử dự án TTNCRM. Không chứa thông tin nhạy cảm, mật khẩu thật hay API keys.

---

## Table of Contents

1. [Introduction](#1-introduction)
2. [Project Overview](#2-project-overview)
3. [Objective](#3-objective)
4. [Scope](#4-scope)
5. [Definitions, acronyms, and abbreviations](#5-definitions-acronyms-and-abbreviations)
6. [Testing approach](#6-testing-approach)
7. [References and related documents](#7-references-and-related-documents)
8. [Roles and Responsibilities](#8-roles-and-responsibilities)

---

## 1. Introduction

Tài liệu Test Plan này mô tả chiến lược, phạm vi, phương pháp, môi trường và tiêu chí đánh giá chất lượng cho nền tảng **TTNCRM** (phiên bản MVP Phase 1). Kế hoạch này nhằm đảm bảo toàn bộ chức năng nghiệp vụ IT Outsourcing, phân quyền theo vai trò (RBAC), bảo mật cô lập dữ liệu giữa các Tenant (Multi-Tenancy & PostgreSQL RLS) và trải nghiệm người dùng (UI/UX) đáp ứng đúng yêu cầu trước khi phát hành hoặc chuyển sang Phase 2.

---

## 2. Project Overview

**TTNCRM** là ứng dụng web Enterprise Hybrid SaaS CRM dành cho doanh nghiệp **IT Outsourcing, Software House và Software Development Services**, chạy trên trình duyệt máy tính (desktop & laptop).

Hệ thống quản lý trọn vẹn vòng đời kinh doanh phần mềm theo 5 vai trò (`ORG_ADMIN`, `SALES_MANAGER`, `SALES_REP`, `PRESALES`, `DELIVERY`) trên mô hình **Multi-Tenant** (Tier 1 Shared SaaS + PostgreSQL `FORCE ROW LEVEL SECURITY`), bao gồm:
- Đăng ký Organization, xác thực JWT + HTTP-only Cookie, mời thành viên qua Invite Link 7 ngày.
- Tiếp nhận & chuyển đổi `Lead` (atomic `Account + Contact + Opportunity`).
- Quản lý `Sales Pipeline` (6 stages mặc định), `Activities` & `Tasks`.
- Quản lý `Requirement Brief` (1-1 với Opportunity) và quy trình bàn giao `Sales-to-Delivery Handover` kèm checklist.
- Dashboard KPI theo vai trò và `Audit Log` bất biến.

---

## 3. Objective

Xác định phương pháp tiếp cận tổng thể của đội ngũ QC khi thực hiện kiểm thử **TTNCRM MVP Phase 1**, dựa trên tài liệu yêu cầu ([PRODUCT_SCOPE.md](../product/PRODUCT_SCOPE.md), [BUSINESS_RULES.md](../business/BUSINESS_RULES.md)), thiết kế hệ thống ([DATABASE_DESIGN.md](../architecture/DATABASE_DESIGN.md), [MULTI_TENANCY_DESIGN.md](../architecture/MULTI_TENANCY_DESIGN.md)) và đặc tả API ([openapi.yaml](../api/openapi.yaml)), nhằm đảm bảo độ tin cậy cao nhất trước khi chốt release MVP.

---

## 4. Scope

### Trong phạm vi (In-Scope — MVP Phase 1: Slice 1 → Slice 5)
- **Tenancy & Auth:** Signup, Login/Logout, Invite Link 7 ngày (single-use), bảo vệ `ORG_ADMIN` cuối cùng (`BR-TEN-02`, `BR-TEN-03`).
- **Security & Multi-Tenancy RLS:** Cô lập dữ liệu đọc/ghi theo `tenant_id`, PostgreSQL `FORCE RLS` fail-closed, Connection Pool isolation.
- **RBAC 5 Roles:** Kiểm soát quyền truy cập API & UI cho `ORG_ADMIN`, `SALES_MANAGER`, `SALES_REP`, `PRESALES`, `DELIVERY`.
- **CRM & Sales Pipeline:** Lead CRUD, Convert Lead atomic, Account/Contact, Pipeline Kanban, `CLOSED_LOST` bắt buộc `lost_reason`, reopen deal (`BR-OPP-02`, `BR-OPP-03`).
- **IT Outsourcing Core:** `Requirement Brief` (`0 <= budget_min <= budget_max`), `Delivery Handover` (chỉ tạo khi `CLOSED_WON` + có `summary`), luồng `PENDING → IN_REVIEW → ACCEPTED / REJECTED`, checklist bàn giao.
- **Activities, Tasks, Notifications, KPI & Audit:** Activity timeline, Task `TODO/DONE`, In-app Notification, Dashboard KPI theo role, bất biến `audit_logs`.

### Ngoài phạm vi (Out-of-Scope — Phase 2+)
- Commercial (Proposal, Quotation, Contract), Workflow Automation, Email/Calendar Integration, Webhooks, AI Capabilities.

---

## 5. Definitions, acronyms, and abbreviations

| Term | Description |
|---|---|
| **Test Case** | Bộ giá trị đầu vào, điều kiện tiên quyết, các bước thực thi và kết quả mong đợi để kiểm chứng một yêu cầu hoặc business rule cụ thể (`TC001`–`TC034` trong `TEST_CASES.csv`). |
| **Functional Testing** | Kiểm thử chức năng nhằm xác nhận hệ thống thực thi đúng nghiệp vụ, validation, phân quyền RBAC và business rules theo đặc tả. |
| **UI Testing** | Kiểm thử giao diện người dùng (layout, nút bấm, form, thông báo lỗi, responsive, loading/empty states) đúng thiết kế và dễ sử dụng. |
| **Smoke Testing** | Bộ test case trọng yếu kiểm tra nhanh các luồng sống còn của bản build mới (đăng nhập, tạo dữ liệu chính, không crash/500) trước khi test chi tiết. |
| **Regression Testing** | Kiểm thử hồi quy trên các module đã có sau khi sửa lỗi hoặc thêm tính năng mới để đảm bảo không phát sinh lỗi cũ. |
| **Exploratory Testing** | Kiểm thử khám phá không theo kịch bản cố định, dựa trên kinh nghiệm QC để phát hiện các edge cases chưa được mô tả trong spec. |
| **RLS (Row-Level Security)** | Cơ chế bảo mật mức dòng của PostgreSQL (`FORCE ROW LEVEL SECURITY`) dùng để cô lập dữ liệu giữa các Tenant. |

---

## 6. Testing approach

### 6.1. Test Objectives
- Xác minh toàn bộ chức năng của dự án TTNCRM hoạt động chính xác theo Business Rules và Acceptance Criteria.
- Đảm bảo phát hiện, phân loại và khắc phục triệt để các lỗi nghiêm trọng (đặc biệt là lỗ hổng bảo mật, rò rỉ dữ liệu cross-tenant, sai lệch phân quyền RBAC) trước khi release.

### 6.2. Test Assumptions
- Tất cả Test Cases (`TC001`–`TC034`) được thiết kế dựa trên tài liệu nghiệp vụ và Business Rules đã phê duyệt.
- Mọi lỗi phát hiện trong quá trình test manual phải đính kèm ảnh chụp màn hình (`.png`, `.jpg`) hoặc video (`.mp4`, `.gif`) kèm bước tái hiện rõ ràng.
- Unit Test và Integration Test (PostgreSQL RLS) do Developer/AI Agent viết và chạy tự động qua CI (`./mvnw test`).
- Kiểm thử chức năng trên trình duyệt sử dụng bộ tài khoản QA chuẩn tại `.env.qa.local` (5 roles của *Alpha Software* + 1 Admin của *Beta Tech*).
- Kiểm thử UAT cuối cùng do Product Owner / QC xác nhận trước khi chốt release.

### 6.3. Test Level
Quá trình kiểm thử TTNCRM được thực hiện qua 4 cấp độ từ thấp đến cao:
1. **Unit Testing:** JUnit 5 + Mockito (kiểm tra logic nghiệp vụ ở tầng Service/Domain).
2. **System Integration Testing:** Spring Boot Test + Live PostgreSQL 16 `FORCE RLS` (`TTNCRM_IT_ENABLED=true`) kiểm tra ACID transaction, Flyway migrations và cross-tenant isolation.
3. **E2E Automated Testing:** Playwright (Chromium) kiểm tra các luồng sống còn từ UI → API → DB.
4. **UAT / Manual QC:** Kiểm thử trực tiếp trên trình duyệt theo `TEST_CASES.csv` và ghi nhận kết quả `Pass`/`Fail`.

### 6.4. Test Schedule

| Giai đoạn | Nội dung kiểm thử | Trạng thái |
|---|---|---|
| **Slice 1 – Slice 5 (Trong lúc dev)** | Unit Tests + PostgreSQL RLS Integration Tests + Frontend Build/Lint | Đã hoàn tất (22/22 Backend tests, 13/13 routes build) |
| **Phase 1 Final QA Gate (Hiện tại)** | Smoke Test, Playwright E2E, Full Functional/UI/Regression & cập nhật `TEST_CASES.csv` | Đang triển khai |

### 6.5. Test activities
Toàn bộ hoạt động kiểm thử được quản lý và theo dõi qua [TEST_CASES.csv](./TEST_CASES.csv) và GitHub Actions CI:
- Rà soát và bổ sung Test Cases trọng yếu khi có tính năng mới hoặc đổi Business Rule.
- Chuẩn bị dữ liệu test sạch theo từng Role và Tenant (`.env.qa.local`).
- Thực thi kiểm thử (Automated + Manual) và cập nhật `Actual Result`, `Status` vào `TEST_CASES.csv`.
- Ghi nhận, xác minh sửa lỗi (re-test) và đồng bộ báo cáo lên Google Sheets khi chốt đợt.

### 6.6. Test types

#### Functional Testing
Kiểm thử tập trung vào Acceptance Criteria, Business Rules, RBAC và cô lập dữ liệu Multi-Tenant.

| Mục | Mô tả |
|---|---|
| **Testing Purpose** | Đảm bảo từng tính năng xử lý đúng đầu vào, lưu trữ chính xác, tuân thủ Business Rules (`BR-TEN-*`, `BR-LEAD-*`, `BR-OPP-*`, `BR-OUT-*`, `BR-ACT-*`) và trả về đúng mã lỗi HTTP khi dữ liệu không hợp lệ hoặc sai quyền. |
| **Method** | Thực thi đầy đủ 34 Test Cases (`TC001`–`TC034`) trong `TEST_CASES.csv` bao gồm happy path, negative/boundary cases, phân quyền 5 roles và cross-tenant isolation. |
| **Condition to Complete** | Thực thi 100% các Functional Test Cases; toàn bộ lỗi nghiêm trọng (Critical/High) được sửa và re-test đạt. |
| **Especial Issue** | Từ chối release nếu tồn tại bất kỳ lỗi rò rỉ dữ liệu cross-tenant hoặc bypass phân quyền RBAC nào. |

#### Smoke Testing
Kiểm tra nhanh tính ổn định của bản build sau mỗi lần merge hoặc triển khai lên môi trường test.

| Mục | Mô tả |
|---|---|
| **Testing Purpose** | Xác nhận hệ thống khởi động thành công (PostgreSQL + Spring Boot + Next.js), không gặp lỗi chặn (500 Internal Server Error, lỗi migration Flyway, trắng trang) ở các luồng chính. |
| **Method** | Chạy các luồng cốt lõi (E2E-01 → E2E-04 bằng Playwright): Signup/Login → Tạo & Convert Lead → Tạo Requirement Brief → Chuyển `Closed Won` → Tạo & Accept Handover → Xem Dashboard KPI. |
| **Condition to Complete** | 100% các kịch bản Smoke Test chạy thông suốt không lỗi blocker. |
| **Especial Issue** | Từ chối bản build ngay lập tức nếu Smoke Test thất bại. |

#### UI Testing
Kiểm thử giao diện người dùng trên các màn hình chính (`/login`, `/signup`, `/dashboard`, `/leads`, `/accounts`, `/pipeline`, `/handovers`, `/members`).

| Mục | Mô tả |
|---|---|
| **Testing Purpose** | Đảm bảo các thành phần UI (nút bấm, bảng, Kanban, drawer, modal, form validation, trạng thái loading/empty/error) hiển thị đúng, đồng nhất và không vỡ layout trên desktop/mobile. |
| **Method** | Kiểm tra trực quan bằng trình duyệt kết hợp checklist UI/UX (contrast, keyboard focus, thông báo lỗi tiếng Việt rõ ràng, số liệu tiền tệ `tabular-nums`). |
| **Condition to Complete** | Toàn bộ màn hình MVP Phase 1 hiển thị sạch, không có lỗi console/hydration và không chồng chéo phần tử. |
| **Especial Issue** | Không nghiệm thu nếu có lỗi UI làm người dùng không thể thao tác luồng nghiệp vụ chính. |

#### Regression Testing
Kiểm thử hồi quy sau mỗi lần chỉnh sửa code, vá lỗi bảo mật hoặc nâng cấp tính năng.

| Mục | Mô tả |
|---|---|
| **Testing Purpose** | Đảm bảo các thay đổi mới không làm hỏng các tính năng đã hoạt động ổn định ở các Slice trước (Auth, RLS, Member Invite, Lead Convert). |
| **Method** | Chạy lại toàn bộ bộ test tự động Backend (`TTNCRM_IT_ENABLED=true ./mvnw test`), Frontend (`tsc`, `eslint`, `next build`) và Playwright E2E sau mỗi commit quan trọng. |
| **Condition to Complete** | 100% bộ regression automated tests pass trên local và GitHub Actions CI. |
| **Especial Issue** | Mọi lỗi hồi quy phát sinh phải được sửa ngay trong cùng PR trước khi merge vào `main`. |

#### Exploratory Testing
Kiểm thử khám phá để bắt các lỗi phát sinh ngoài kịch bản định sẵn.

| Mục | Mô tả |
|---|---|
| **Testing Purpose** | Phát hiện các lỗi bất thường về thao tác người dùng (bấm đúp nút submit, đổi URL trực tiếp khi không có quyền, nhập ký tự đặc biệt, thao tác đồng thời). |
| **Method** | QC thao tác tự do trên giao diện dựa trên kinh nghiệm thực tế sau khi hoàn tất Functional Testing. |
| **Condition to Complete** | Thực hiện ít nhất 1 lượt rà soát tự do cho toàn bộ 5 vai trò trước khi chốt Phase 1. |
| **Especial Issue** | Các lỗi tìm thấy sẽ được phân loại mức độ; lỗi nghiêm trọng sửa ngay, đề xuất cải tiến ngoài phạm vi MVP sẽ ghi nhận cho Phase 2. |

### 6.7. Test Environment

Môi trường phát triển và kiểm thử được tách biệt dữ liệu bằng database local/container riêng.

#### Hardware
| Item name | Description |
|---|---|
| **Laptops / Desktops** | Máy trạm chạy Linux/Windows/macOS (tối thiểu 8GB RAM để chạy PostgreSQL + Spring Boot + Next.js). |
| **Tablets / Mobile phones** | Kiểm tra responsive viewport qua DevTools hoặc thiết bị thực (tùy chọn). |

#### Software
| Item name | Description |
|---|---|
| **Browser** | Google Chrome và Microsoft Edge phiên bản mới nhất (cùng Chromium cho Playwright). |
| **Backend & DB** | Java 21 LTS, Spring Boot 3.4, PostgreSQL 16 (Podman/Docker Compose). |
| **Frontend** | Node.js 20+, Next.js 16. |

### 6.8. Testing Criteria

#### Entry Criteria
- Tài liệu yêu cầu, Business Rules và Acceptance Criteria cho Phase 1 đã được chốt.
- Code đã biên dịch thành công, CI build pass và Database migrations (Flyway V1–V7) chạy sạch.
- Dữ liệu tài khoản test cho 5 roles + 2 Tenants đã được chuẩn bị sẵn sàng.

#### Exit Criteria
- Đã thực thi 100% các Test Cases trong phạm vi kế hoạch (`TC001`–`TC034`).
- 100% Backend Unit + PostgreSQL RLS Integration Tests và Playwright E2E tests đạt `Pass`.
- 100% lỗi mức **Critical / High** (đặc biệt lỗi Security, Cross-Tenant, RBAC) đã được sửa và re-test đạt.
- `TEST_CASES.csv` đã được cập nhật đầy đủ `Status`, `Actual Result` và `Date of execution`.

#### Acceptance Criteria
- Sản phẩm đạt đầy đủ Acceptance Criteria của toàn bộ Slice 1 → Slice 5.
- Không còn lỗi chặn (blocking defect) trên các luồng chính.
- Tài liệu API ([openapi.yaml](../api/openapi.yaml)) và Test Cases ([TEST_CASES.csv](./TEST_CASES.csv)) đồng bộ với phiên bản code cuối cùng trên `main`.

---

## 7. References and related documents

| Document | Comments |
|---|---|
| [PRODUCT_SCOPE.md](../product/PRODUCT_SCOPE.md) | Phạm vi tính năng MVP Phase 1 và Phase 2+ |
| [BUSINESS_RULES.md](../business/BUSINESS_RULES.md) | Quy tắc nghiệp vụ (`BR-TEN-*`, `BR-LEAD-*`, `BR-OPP-*`, `BR-OUT-*`, `BR-ACT-*`) |
| [DATABASE_DESIGN.md](../architecture/DATABASE_DESIGN.md) | Thiết kế bảng và quan hệ PostgreSQL |
| [MULTI_TENANCY_DESIGN.md](../architecture/MULTI_TENANCY_DESIGN.md) | Thiết kế cô lập Tenant & PostgreSQL RLS |
| [openapi.yaml](../api/openapi.yaml) | Đặc tả API RESTful hiện tại |
| [TEST_CASES.csv](./TEST_CASES.csv) | Danh sách chi tiết 34 Test Cases (`TC001`–`TC034`) |

---

## 8. Roles and Responsibilities

| Role | Member | Responsibilities |
|---|---|---|
| **QC / Tester** | khoiphamQC | Rà soát Test Plan, thực thi Manual & Exploratory Testing, nghiệm thu chất lượng (`Pass`/`Fail`) |
| **Developer / Automation QA** | AI Agent | Viết & chạy Unit Tests, PostgreSQL RLS Integration Tests, Playwright E2E, sửa lỗi và cập nhật tài liệu |
