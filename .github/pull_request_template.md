## Mục tiêu & Phạm vi thay đổi
<!-- Mô tả ngắn gọn vấn đề được giải quyết và các module bị ảnh hưởng -->

## Tóm tắt Implementation
-

## Tác động kỹ thuật
- [ ] Có thay đổi Database migration (Flyway)
- [ ] Có thay đổi API contract (`docs/api/openapi.yaml`)
- [ ] Có tác động đến Authentication / Authorization / Tenant Isolation
- [ ] Có cập nhật Test Cases (`docs/testing/TEST_CASES.csv`)
- [ ] Có thay đổi UI (đính kèm ảnh chụp nếu có)

## Bằng chứng kiểm thử
- [ ] Backend: `./mvnw test` pass
- [ ] Frontend: `npx tsc --noEmit && npm run lint && npm run build` pass
- [ ] Cross-tenant / RBAC tests pass (nếu liên quan)

