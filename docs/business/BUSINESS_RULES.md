# BUSINESS_RULES.md — TTNCRM (MVP)

> **Phiên bản:** 1.0 | **Trạng thái:** Proposed for Review | **Phạm vi:** MVP (Phase 1)  
> Quy định các luật nghiệp vụ cốt lõi và ma trận phân quyền nhằm đồng bộ hành vi giữa Backend, Frontend và QA.

---

## 1. Ma trận phân quyền 5 Role (RBAC & Data Scope)

> **Quy ước Data Scope:**  
> - **All:** Toàn bộ dữ liệu trong cùng Organization (`tenant_id`).  
> - **Own/Assigned:** Chỉ bản ghi do user tạo, sở hữu (`owner_id`), hoặc được phân công (`presales_id`, `delivery_manager_id`, `assignee_id`).

| Module / Thực thể | `ORG_ADMIN` | `SALES_MANAGER` | `SALES_REP` | `PRESALES` | `DELIVERY` |
|---|---|---|---|---|---|
| **Org & Members / Invite** | Toàn quyền (All) | Xem danh sách thành viên | Xem danh sách thành viên | Xem danh sách thành viên | Xem danh sách thành viên |
| **Leads** | Toàn quyền (All) | Toàn quyền (All), Assign Lead | Xem/Tạo/Sửa/Convert (Own) | Không truy cập | Không truy cập |
| **Accounts & Contacts** | Toàn quyền (All) | Toàn quyền (All) | Xem (All), Tạo/Sửa (Own) | Xem (trên deal được gán) | Xem (trên deal đã Handover) |
| **Opportunities & Pipeline** | Toàn quyền (All) | Toàn quyền (All), Gán Presales | Xem/Tạo/Sửa/Đổi Stage (Own) | Xem (Assigned), không đổi Stage | Xem deal `CLOSED_WON` (Assigned) |
| **Requirement Brief** | Toàn quyền (All) | Toàn quyền (All) | Tạo/Xem/Sửa (Own Opp) | Xem/Tạo/Sửa (Assigned Opp) | Xem (trên deal đã Handover) |
| **Delivery Handover** | Toàn quyền (All) | Tạo/Xem/Cập nhật (All) | Tạo/Xem/Cập nhật (Own Opp) | Xem (Assigned Opp) | Xem & Review/Accept/Reject (Assigned) |
| **Activities & Tasks** | Toàn quyền (All) | Xem (All), Tạo/Sửa | Tạo/Xem/Sửa (Own/Assigned) | Tạo/Xem/Sửa (trên Opp gán) | Tạo/Xem/Sửa (trên Handover gán) |
| **Dashboard KPI** | Toàn Org | Toàn Org | Chỉ số cá nhân | Chỉ số deal được gán | Chỉ số Handover được gán |
| **Audit Logs** | Xem (All) | Xem (All, trừ cấu hình Org) | Không truy cập | Không truy cập | Không truy cập |

---

## 2. Luật Tenancy & Onboarding (`BR-TEN`)

- **`BR-TEN-01` (Khởi tạo Org):** Khi user tự đăng ký Organization mới, hệ thống thực hiện trong 1 transaction: tạo `user` → tạo `tenant` (`ACTIVE`) → tạo `tenant_membership` với role `ORG_ADMIN` → seed sẵn **6 `pipeline_stages` mặc định**.
- **`BR-TEN-02` (Bảo toàn Admin cuối cùng):** Không được phép vô hiệu hóa (`INACTIVE`) hoặc hạ quyền `ORG_ADMIN` cuối cùng đang `ACTIVE` của một Organization.
- **`BR-TEN-03` (Invitation):** Invite token có hạn sử dụng mặc định **7 ngày**, chỉ dùng **1 lần** (`accepted_at` khác NULL thì vô hiệu). Nếu email đã là thành viên `ACTIVE` trong cùng Org thì từ chối tạo invite mới.

---

## 3. Luật Lead & Convert Lead (`BR-LEAD`)

- **`BR-LEAD-01` (Trạng thái Lead):** `NEW` → `CONTACTED` → `QUALIFIED` → `CONVERTED` hoặc `DISQUALIFIED`.
- **`BR-LEAD-02` (Điều kiện Convert):** Chỉ cho phép convert Lead đang ở trạng thái `NEW`, `CONTACTED` hoặc `QUALIFIED`. Lead đã `CONVERTED` hoặc `DISQUALIFIED` là **read-only** (không cho sửa/convert lại).
- **`BR-LEAD-03` (Atomic Conversion):** Convert Lead chạy trong 1 ACID transaction:
  1. Tạo mới `Account` (hoặc liên kết vào `Account` đã tồn tại trong cùng `tenant_id` nếu user chọn).
  2. Tạo mới `Contact` gắn với `Account` đó (nếu chưa trùng).
  3. Tạo mới `Opportunity` ở stage đầu tiên (`NEW`), gán `owner_id` theo user thực hiện (hoặc `owner_id` của Lead).
  4. Cập nhật Lead sang `CONVERTED`, lưu `converted_account_id`, `converted_contact_id`, `converted_opportunity_id`, `converted_at`.

---

## 4. Luật Sales Pipeline & Opportunity (`BR-OPP`)

- **`BR-OPP-01` (6 Stage mặc định):**
  1. `NEW` (10%)
  2. `DISCOVERY` (25%)
  3. `PROPOSAL_ESTIMATION` (50%)
  4. `NEGOTIATION` (75%)
  5. `CLOSED_WON` (100%, `is_closed_won = true`)
  6. `CLOSED_LOST` (0%, `is_closed_lost = true`)
- **`BR-OPP-02` (Đóng Opportunity):**
  - Chuyển sang `CLOSED_LOST`: **Bắt buộc** nhập `lost_reason` (không rỗng).
  - Chuyển sang `CLOSED_WON`: Tự động ghi `closed_at = now()`; khuyến nghị có `estimated_value > 0`.
- **`BR-OPP-03` (Mở lại deal đã đóng):** Chỉ `SALES_MANAGER` hoặc `ORG_ADMIN` được chuyển Opportunity từ `CLOSED_WON`/`CLOSED_LOST` về stage mở, và **bị chặn** nếu Opportunity đã có `DeliveryHandover` ở trạng thái `ACCEPTED`. Mọi lần mở lại phải ghi `AuditLog`.

---

## 5. Luật IT Outsourcing Core (`BR-OUT`)

- **`BR-OUT-01` (Requirement Brief):** Mỗi Opportunity có tối đa **1 `RequirementBrief`** ở MVP. Khi `presales_id` được gán vào Opportunity, hệ thống tự động tạo `Notification` cho `PRESALES`.
- **`BR-OUT-02` (Điều kiện tạo Handover):** Chỉ được tạo `DeliveryHandover` khi:
  1. Opportunity đang ở stage `CLOSED_WON`.
  2. Opportunity đã có `RequirementBrief` với trường `summary` không rỗng.
  3. Chưa tồn tại `DeliveryHandover` cho Opportunity đó.
- **`BR-OUT-03` (Vòng đời Handover):**
  ```text
  PENDING → IN_REVIEW → ACCEPTED
                     ↘ REJECTED → PENDING (sau khi Sales bổ sung thông tin)
  ```
  - Chỉ `DELIVERY` được phân công (`delivery_manager_id`) hoặc `ORG_ADMIN` mới được chuyển sang `IN_REVIEW`, `ACCEPTED`, `REJECTED`.
  - Khi `REJECTED`, bắt buộc ghi rõ lý do vào `risks_and_notes`. Khi `ACCEPTED`, ghi `accepted_at = now()` và gửi `Notification` cho `Sales Rep` + `Sales Manager`.

---

## 6. Luật Activities, Tasks & Audit (`BR-ACT`)

- **`BR-ACT-01` (Immutability của Audit Log):** Mọi hành động trọng yếu (`MEMBER_INVITED`, `MEMBER_ROLE_CHANGED`, `LEAD_CONVERTED`, `OPP_STAGE_CHANGED`, `OPP_REOPENED`, `HANDOVER_CREATED`, `HANDOVER_STATUS_CHANGED`) phải ghi `audit_logs` trong cùng transaction. Không có API sửa hoặc xóa `audit_logs`.
- **`BR-ACT-02` (Tiền tệ & Số liệu):** Giá trị `estimated_value`, `budget_min`, `budget_max` phải `>= 0`; nếu nhập cả `budget_min` và `budget_max` thì `budget_min <= budget_max`.

---

## 7. Luật Commercial — Estimation, Quotation & Contract (`BR-COM` — Phase 2)

- **`BR-COM-01` (Resource Estimation):** Bảng ước lượng nguồn lực gắn với `Opportunity`; mỗi dòng hạng mục bắt buộc `man_days > 0` và `unit_rate >= 0`. Tổng `total_man_days` và `total_cost` được backend tính tự động bằng `DECIMAL(15,2)`.
- **`BR-COM-02` (Quotation Versioning & Lifecycle):** Mỗi Opportunity có thể có nhiều phiên bản Quotation (`version_number` tự tăng theo `opportunity_id`). Chỉ Quotation ở trạng thái `DRAFT` mới được chỉnh sửa; sau khi gửi (`SENT`) hoặc chốt (`APPROVED` / `REJECTED`) sẽ chỉ đọc. Chỉ `ORG_ADMIN` hoặc `SALES_MANAGER` được chuyển sang `APPROVED` / `REJECTED`.
- **`BR-COM-03` (Contract & Payment Milestones):** Chỉ được tạo `Contract` khi Opportunity đã đạt `CLOSED_WON`. Nếu liên kết `quotation_id`, Quotation đó phải thuộc cùng Opportunity và ở trạng thái `APPROVED` (hoặc `SENT`). Tổng giá trị các `contract_milestones` không được vượt quá `contract_value`.
