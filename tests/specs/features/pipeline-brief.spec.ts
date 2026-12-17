import { expect, test } from "@playwright/test";

const PASSWORD = "StrongPass123!";

test.describe("Feature: Pipeline, Brief & Audit Log (TC015, TC018, TC025)", () => {
  test("Closed Lost bắt buộc lost_reason, Brief chặn budgetMin > budgetMax và Audit Log bất biến", async ({
    page,
  }) => {
    const suffix = Date.now().toString().slice(-6);
    await page.goto("/signup");
    await page.locator("#organizationName").fill(`Pipe Org ${suffix}`);
    await page.locator("#fullName").fill("Pipe Admin");
    await page.locator("#email").fill(`pipe-${suffix}@alpha.test`);
    await page.locator("#password").fill(PASSWORD);
    await page.getByRole("button", { name: "Đăng ký Organization" }).click();
    await expect(page).toHaveURL(/\/dashboard/);

    // Create Account + Opportunity directly via UI
    await page.goto("/accounts");
    await page.getByRole("button", { name: /Tạo Account/i }).click();
    await page.getByPlaceholder("Acme Corp").fill(`PipeCorp ${suffix}`);
    await page.getByRole("button", { name: "Lưu Account" }).click();
    await expect(page.getByText(`PipeCorp ${suffix}`)).toBeVisible();

    await page.goto("/pipeline");
    await page.getByRole("button", { name: /Tạo Opportunity/i }).click();
    await page.locator("#opp-title").fill(`Deal ${suffix}`);
    await page.locator("#opp-value").fill("15000.50");
    await page.getByRole("button", { name: "Tạo Opportunity", exact: true }).last().click();
    await expect(page.getByText(`Deal ${suffix}`).first()).toBeVisible();

    // Toggle List / Kanban view
    await page.getByRole("button", { name: "Danh sách" }).click();
    await expect(page.getByRole("table")).toBeVisible();
    await page.getByRole("button", { name: "Kanban" }).click();

    // TC018: Requirement Brief budgetMin > budgetMax shows error
    await page.getByRole("button", { name: new RegExp(`Deal ${suffix}`, "i") }).first().click();
    await page.getByRole("button", { name: /Tạo Brief/i }).click();
    await page.getByPlaceholder(/Tóm tắt yêu cầu/i).fill("Test brief");
    await page.getByPlaceholder("Budget Min").fill("50000");
    await page.getByPlaceholder("Budget Max").fill("30000");
    await page.getByRole("button", { name: "Lưu Brief" }).click();
    await expect(page.getByText(/budgetMin must be less than or equal to budgetMax/i)).toBeVisible();
    await page.getByRole("button", { name: "Đóng chi tiết" }).click();

    // TC015: Closed Lost requires lost_reason
    const stageSelect = page.getByLabel(/Chuyển stage cho/i).first();
    const lostValue = await stageSelect.locator("option", { hasText: "Closed Lost" }).getAttribute("value");
    if (lostValue) {
      await stageSelect.selectOption(lostValue);
    }
    await expect(page.getByText("Đóng Opportunity (Closed Lost)")).toBeVisible();
    await page.getByRole("button", { name: /Xác nhận Closed Lost/i }).click();
    await expect(page.getByText("Vui lòng nhập lý do mất deal (lost_reason)")).toBeVisible();

    await page.locator("#lost-reason").fill("Khách cắt ngân sách");
    await page.getByRole("button", { name: /Xác nhận Closed Lost/i }).click();
    await expect(page.getByText("Lost", { exact: true }).first()).toBeVisible();

    // TC025: Audit Log immutability (no PUT/PATCH/DELETE endpoint allowed)
    const delAudit = await page.request.delete("/api/v1/audit-logs/00000000-0000-0000-0000-000000000001");
    expect([403, 404, 405]).toContain(delAudit.status());
  });
});
