<div align="center">
  <img src="./docs/assets/ttncrm-logo.svg" width="76" alt="TTNCRM logo" />
  <h1>TTNCRM</h1>
  <p>
    <strong>Hybrid SaaS CRM dành cho IT Outsourcing &amp; Software House</strong><br />
    Quản lý khép kín từ tiếp nhận <strong>Lead</strong> → <strong>Báo giá &amp; Hợp đồng</strong> → <strong>Bàn giao Delivery</strong> → <strong>Chăm sóc &amp; Gia hạn</strong>.
  </p>

  <p>
    <a href="https://github.com/khoiphamQC/TTN-CRM/actions/workflows/ci.yml">
      <img src="https://github.com/khoiphamQC/TTN-CRM/actions/workflows/ci.yml/badge.svg" alt="CI Status" />
    </a>
    <img src="https://img.shields.io/badge/Java-21_LTS-ED8B00?style=flat-square&logo=openjdk&logoColor=white" alt="Java 21" />
    <img src="https://img.shields.io/badge/Next.js-16-000000?style=flat-square&logo=nextdotjs&logoColor=white" alt="Next.js 16" />
    <img src="https://img.shields.io/badge/PostgreSQL-16_RLS-4169E1?style=flat-square&logo=postgresql&logoColor=white" alt="PostgreSQL 16 RLS" />
    <img src="https://img.shields.io/badge/Redis-7-DC382D?style=flat-square&logo=redis&logoColor=white" alt="Redis 7" />
    <img src="https://img.shields.io/badge/Docker-Compose-2496ED?style=flat-square&logo=docker&logoColor=white" alt="Docker" />
  </p>
</div>

---

## Giao diện thực tế

<p align="center">
  <img src="./docs/assets/screen-dashboard.png" alt="TTNCRM Dashboard" width="100%" />
</p>

<details>
  <summary>Xem thêm màn hình Sales Pipeline &amp; Delivery Handovers</summary>
  <br />
  <p align="center">
    <img src="./docs/assets/screen-pipeline.png" alt="Sales Pipeline Kanban" width="100%" />
  </p>
  <p align="center">
    <img src="./docs/assets/screen-handovers.png" alt="Delivery Handovers" width="100%" />
  </p>
</details>

---

## Hướng dẫn sử dụng nhanh

1. **Khởi tạo công ty &amp; phân quyền:** Đăng ký Organization mới tại `/signup` (tự động nhận quyền `ORG_ADMIN` và 6 stage pipeline mẫu). Mời thành viên và tùy chỉnh quyền chi tiết từng vai trò tại `/members`. Tài khoản thuộc nhiều công ty có thể chuyển nhanh ngay trên thanh bên.
2. **Tiếp nhận Lead &amp; quản lý Pipeline:** Tạo Lead tại `/leads`, chuyển đổi thành `Account + Contact + Opportunity`, kéo thả deal trên bảng Kanban `/pipeline` và tùy biến các cột giai đoạn theo quy trình riêng.
3. **Bóc tách yêu cầu &amp; Báo giá:** Mở chi tiết Opportunity để viết `Requirement Brief`, ước lượng man-day (`Estimation`), lập và duyệt `Quotation` (tự đánh số phiên bản) và đính kèm tài liệu kỹ thuật qua MinIO/S3.
4. **Hợp đồng, Thu tiền &amp; Bàn giao:** Khi deal chốt `Closed Won`, tạo `Contract` kèm các mốc thanh toán (`PLANNED → INVOICED → PAID`) và lập phiếu `Delivery Handover` có checklist để đội Delivery tiếp nhận.
5. **Chăm sóc khách hàng &amp; Tự động hóa:** Theo dõi `Health Score` và cảnh báo gia hạn tại `/customer-success`, tạo rule tự động / webhook tại `/automation`, gửi email hoặc đặt lịch họp tải file `.ics` ngay trong lịch sử hoạt động của deal.

---

## Kiến trúc &amp; Cơ sở dữ liệu

```mermaid
flowchart LR
    UI["Next.js 16 (Web App)\n:3000"] -->|HTTP-only Cookie / CSRF Check| API["Spring Boot 3.4 API\nJava 21 • :8080"]
    API -->|SET LOCAL tenant_id| DB[("PostgreSQL 16\nFlyway V1–V13 • FORCE RLS\n:5432")]
    API -->|Rate Limit| REDIS[("Redis 7\n:6379")]
    API -->|S3 API / Tenant Prefix| S3[("MinIO S3\n:9000")]
    API -->|Outbox Relay| MQ["RabbitMQ\n:5672"]
    MQ -->|SMTP| MAIL["Mailpit\n:8025"]
```

### Cấu trúc Database (`PostgreSQL 16` + Flyway `V1`–`V13`)

Mọi bảng nghiệp vụ đều gắn `tenant_id` và bật **`FORCE ROW LEVEL SECURITY`** (fail-closed: không có `app.current_tenant_id` thì trả về 0 dòng).

| Migration | Nhóm bảng chính |
|---|---|
| `V1` – `V2` | `tenants`, `users`, `memberships`, `invitations`, `leads`, `accounts`, `contacts`, `pipeline_stages`, `opportunities` |
| `V3` – `V4` | `requirement_briefs`, `delivery_handovers`, `activities`, `notifications`, `audit_logs` |
| `V5` – `V7` | Chính sách `FORCE RLS` &amp; các hàm `SECURITY DEFINER` phục vụ xác thực/invite |
| `V8` – `V10` | `resource_estimations`, `quotations`, `contracts`, `payment_milestones`, `file_attachments` (S3), `email_outbox` |
| `V11` – `V13` | `customer_health_profiles`, `custom_field_definitions`, `workflow_rules`, `webhooks`, `tenant_role_permissions` |

<p align="left">
  <img src="https://skillicons.dev/icons?i=nextjs,react,ts,tailwind,java,spring,hibernate,postgres,redis,rabbitmq,docker,githubactions&perline=12" alt="TTNCRM Tech Stack" />
</p>

---

## Chạy sản phẩm

### Cách 1: Chạy trọn bộ bằng Docker / Podman (1 lệnh)

```bash
podman compose up -d --build
# (hoặc: docker compose up -d --build)
```

| Service | Địa chỉ mặc định | Công dụng |
|---|---|---|
| **Web App** | http://localhost:3000 | Giao diện TTNCRM |
| **Backend API &amp; Swagger** | http://localhost:8080/swagger-ui.html | REST API &amp; tài liệu OpenAPI |
| **PostgreSQL 16** | `localhost:5432` | Cơ sở dữ liệu chính (`ttncrm`) |
| **Redis 7** | `localhost:6379` | Rate-limiting cho endpoint xác thực |
| **MinIO Console** | http://localhost:9001 | Kho lưu trữ file đính kèm S3 (`API :9000`) |
| **Mailpit Web UI** | http://localhost:8025 | Hộp thư kiểm thử email local (`SMTP :1025`) |
| **RabbitMQ UI** | http://localhost:15672 | Quản lý hàng đợi gửi email bất đồng bộ |

> Lưu ý: Tài khoản demo nội bộ chỉ dùng khi dev local; tuyệt đối giữ bí mật `TTNCRM_JWT_SECRET` (≥ 32 ký tự) khi triển khai môi trường thật.

<details>
  <summary>Cách 2: Chạy chế độ Dev (chỉ bật DB/Infra bằng Docker)</summary>

```bash
# 1. Bật hạ tầng nền (PostgreSQL, MinIO, RabbitMQ, Mailpit, Redis)
podman compose up -d postgres minio rabbitmq mailpit redis

# 2. Chạy Backend (:8080)
podman run --rm --network host \
  -v "$PWD/backend:/app:Z" -v "$HOME/.m2:/root/.m2:Z" -w /app \
  docker.io/library/eclipse-temurin:21-jdk ./mvnw spring-boot:run

# 3. Chạy Frontend (:3000)
cd frontend && npm install && npm run dev
```

</details>

<details>
  <summary>Lệnh kiểm thử (Verification)</summary>

```bash
# Backend: Unit & Live PostgreSQL RLS Integration Tests
podman run --rm --network host -e TTNCRM_IT_ENABLED=true \
  -v "$PWD/backend:/app:Z" -v "$HOME/.m2:/root/.m2:Z" -w /app \
  docker.io/library/eclipse-temurin:21-jdk ./mvnw test

# Frontend: Typecheck, Lint & Build
cd frontend && npx next typegen && npx tsc --noEmit && npm run lint && npm run build

# Playwright E2E (khi ứng dụng đang chạy tại :3000)
cd tests && npx playwright test
```

</details>
