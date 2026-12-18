import { expect, test } from "@playwright/test";

const PASSWORD = "StrongPass123!";

test.describe("Feature: Phase 2 Custom Pipeline, Analytics, Multi-org & Email Outbox", () => {
  test("Custom Pipeline Stages -> Weighted Pipeline on Advanced Analytics", async ({ page }) => {
    const suffix = Date.now().toString().slice(-6);
    await page.goto("/signup");
    await page.locator("#organizationName").fill(`Ana Org ${suffix}`);
    await page.locator("#fullName").fill("Ana Admin");
    await page.locator("#email").fill(`ana-${suffix}@alpha.test`);
    await page.locator("#password").fill(PASSWORD);
    await page.getByRole("button", { name: "Đăng ký Organization" }).click();
    await expect(page).toHaveURL(/\/dashboard/);

    // 1. Tạo Account
    await page.goto("/accounts");
    await page.getByRole("button", { name: /Tạo Account/i }).click();
    await page.getByPlaceholder("Acme Corp").fill(`AnaCorp ${suffix}`);
    await page.getByRole("button", { name: "Lưu Account" }).click();
    await expect(page.getByText(`AnaCorp ${suffix}`)).toBeVisible();

    // 2. Custom Pipeline Stages: Tạo & xóa stage
    await page.goto("/pipeline");
    await page.getByRole("button", { name: /Cấu hình Stages/i }).click();
    await page.getByPlaceholder("VD: Technical Review").fill(`Tech Audit ${suffix}`);
    await page.getByRole("button", { name: "Thêm Stage" }).click();
    await expect(page.getByText(`Tech Audit ${suffix}`).first()).toBeVisible();

    // Xóa stage vừa tạo để giữ pipeline gọn
    await page.getByRole("button", { name: `Xóa Tech Audit ${suffix}` }).click();
    await expect(page.getByText(`Tech Audit ${suffix}`)).toHaveCount(0);
    await page.getByRole("button", { name: "Đóng", exact: true }).first().click();

    // 3. Tạo Opportunity vào stage Negotiation (75% của $10,000 = $7,500 weighted)
    await page.getByRole("button", { name: /Tạo Opportunity/i }).click();
    await page.locator("#opp-title").fill(`Ana Deal ${suffix}`);
    await page.locator("#opp-value").fill("10000");
    const stageSelect = page.locator("#opp-stage");
    if ((await stageSelect.count()) > 0) {
      const negVal = await stageSelect.locator("option", { hasText: "Negotiation" }).getAttribute("value");
      if (negVal) {
        await stageSelect.selectOption(negVal);
      }
    }
    await page.getByRole("button", { name: "Tạo Opportunity", exact: true }).last().click();
    await expect(page.getByText(`Ana Deal ${suffix}`).first()).toBeVisible();

    // Nếu modal tạo mặc định ở New, chuyển sang Negotiation trên card
    const cardStageSelect = page.getByLabel(new RegExp(`Chuyển stage cho Ana Deal ${suffix}`, "i")).first();
    const negOption = await cardStageSelect.locator("option", { hasText: "Negotiation" }).getAttribute("value");
    if (negOption) {
      await cardStageSelect.selectOption(negOption);
    }

    // 4. Mở trang Advanced Analytics -> kiểm tra Weighted Pipeline = $7,500 & đổi horizon
    await page.goto("/analytics");
    await expect(page.getByRole("heading", { name: /Advanced Analytics/i })).toBeVisible();
    await expect(page.getByText("$7,500").first()).toBeVisible();

    await page.getByRole("button", { name: "3 tháng" }).click();
    await expect(page.getByText(/Dự báo doanh thu 3 tháng tới/i)).toBeVisible();
    await page.getByRole("button", { name: "12 tháng" }).click();
    await expect(page.getByText(/Dự báo doanh thu 12 tháng tới/i)).toBeVisible();
  });

  test("Multi-org Switcher & Email Outbox verification", async ({ browser, request }) => {
    const suffix = Date.now().toString().slice(-6);
    const userAEmail = `multi-a-${suffix}@alpha.test`;

    // Context 1: User A tạo Org One
    const ctxA = await browser.newContext();
    const pageA = await ctxA.newPage();
    await pageA.goto("/signup");
    await pageA.locator("#organizationName").fill(`Org One ${suffix}`);
    await pageA.locator("#fullName").fill("User Multi");
    await pageA.locator("#email").fill(userAEmail);
    await pageA.locator("#password").fill(PASSWORD);
    await pageA.getByRole("button", { name: "Đăng ký Organization" }).click();
    await expect(pageA).toHaveURL(/\/dashboard/);

    // Context 2: Org Two admin mời User A làm SALES_REP
    const ctxB = await browser.newContext();
    const pageB = await ctxB.newPage();
    await pageB.goto("/signup");
    await pageB.locator("#organizationName").fill(`Org Two ${suffix}`);
    await pageB.locator("#fullName").fill("Admin Two");
    await pageB.locator("#email").fill(`admin-b-${suffix}@beta.test`);
    await pageB.locator("#password").fill(PASSWORD);
    await pageB.getByRole("button", { name: "Đăng ký Organization" }).click();
    await expect(pageB).toHaveURL(/\/dashboard/);

    await pageB.goto("/members");
    await pageB.locator("#invite-email").fill(userAEmail);
    await pageB.locator("#invite-role").selectOption("SALES_REP");
    await pageB.getByRole("button", { name: /Tạo Invite Link/i }).click();
    await expect(pageB.getByText(userAEmail)).toBeVisible();

    const inviteLinkText = await pageB.locator("p.font-mono").innerText();
    const token = new URL(inviteLinkText.trim()).searchParams.get("token");
    expect(token).toBeTruthy();

    // Kiểm tra Email Outbox API của Org Two có INVITATION_CREATED
    const outboxRes = await pageB.request.get("/api/v1/notifications/email-outbox");
    expect(outboxRes.ok()).toBeTruthy();
    const outboxJson = (await outboxRes.json()) as Array<{ eventType: string; recipientEmail: string }>;
    expect(
      outboxJson.some((item) => item.eventType === "INVITATION_CREATED" && item.recipientEmail === userAEmail)
    ).toBeTruthy();

    // User A chấp nhận lời mời vào Org Two
    const acceptRes = await request.post("http://localhost:8080/api/v1/invitations/accept", {
      data: { token, fullName: "User Multi", password: PASSWORD },
    });
    expect(acceptRes.ok()).toBeTruthy();

    // Quay lại pageA (đang ở Org One), reload để tải danh sách 2 orgs và switch sang Org Two
    await pageA.reload();
    await pageA.getByRole("button", { name: "Chuyển đổi Organization" }).first().click();
    await pageA.getByRole("button", { name: new RegExp(`Org Two ${suffix}`, "i") }).click();
    await expect(pageA.getByRole("heading", { name: `Org Two ${suffix}` })).toBeVisible();
    await expect(pageA.getByText("SALES_REP").first()).toBeVisible();

    await ctxA.close();
    await ctxB.close();
  });
});
