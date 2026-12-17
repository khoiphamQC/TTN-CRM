import { expect, test } from "@playwright/test";

const PASSWORD = "StrongPass123!";

test.describe("Feature: Delivery Handovers & Checklist (TC022, TC034)", () => {
  test("Reject bắt buộc risks_and_notes và Checklist toggle hoạt động", async ({ page }) => {
    const suffix = Date.now().toString().slice(-6);
    await page.goto("/signup");
    await page.locator("#organizationName").fill(`HO Org ${suffix}`);
    await page.locator("#fullName").fill("HO Admin");
    await page.locator("#email").fill(`ho-${suffix}@alpha.test`);
    await page.locator("#password").fill(PASSWORD);
    await page.getByRole("button", { name: "Đăng ký Organization" }).click();
    await expect(page).toHaveURL(/\/dashboard/);

    // Setup Account -> Opportunity -> Brief -> Closed Won
    await page.goto("/accounts");
    await page.getByRole("button", { name: /Tạo Account/i }).click();
    await page.getByPlaceholder("Acme Corp").fill(`HOCorp ${suffix}`);
    await page.getByRole("button", { name: "Lưu Account" }).click();

    await page.goto("/pipeline");
    await page.getByRole("button", { name: /Tạo Opportunity/i }).click();
    await page.locator("#opp-title").fill(`HO Deal ${suffix}`);
    await page.getByRole("button", { name: "Tạo Opportunity", exact: true }).last().click();

    await page.getByRole("button", { name: new RegExp(`HO Deal ${suffix}`, "i") }).first().click();
    await page.getByRole("button", { name: /Tạo Brief/i }).click();
    await page.getByPlaceholder(/Tóm tắt yêu cầu/i).fill("Handover scope ready");
    await page.getByRole("button", { name: "Lưu Brief" }).click();
    await expect(page.getByText("Handover scope ready")).toBeVisible();
    await page.getByRole("button", { name: "Đóng chi tiết" }).click();

    const stageSelect = page.getByLabel(/Chuyển stage cho/i).first();
    const wonValue = await stageSelect.locator("option", { hasText: "Closed Won" }).getAttribute("value");
    if (wonValue) {
      await stageSelect.selectOption(wonValue);
    }

    // Create Handover
    await page.goto("/handovers");
    await page.getByRole("button", { name: /Tạo Handover/i }).click();
    await page.getByRole("button", { name: "Tạo Handover", exact: true }).last().click();
    await expect(page.getByText("PENDING").first()).toBeVisible();

    // TC034: Toggle checklist item (0/3 -> 1/3)
    await expect(page.getByText("0/3 mục")).toBeVisible();
    await page.getByRole("button", { name: /Tài liệu Requirement Brief/i }).click();
    await expect(page.getByText("1/3 mục")).toBeVisible();

    // TC022: Reject requires risks_and_notes
    await page.getByRole("button", { name: /Từ chối \(Reject\)/i }).click();
    await page.getByRole("button", { name: /Xác nhận Reject/i }).click();
    await expect(page.getByText("Vui lòng nhập lý do từ chối (risks_and_notes)")).toBeVisible();

    await page.getByPlaceholder(/Thiếu tài liệu API spec/i).fill("Thiếu API spec");
    await page.getByRole("button", { name: /Xác nhận Reject/i }).click();
    await expect(page.getByText("REJECTED").first()).toBeVisible();
  });
});
