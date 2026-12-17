import { expect, test } from "@playwright/test";

const PASSWORD = "StrongPass123!";

test.describe("Feature: Phase 2 Commercial Core (TC035-TC038)", () => {
  test("Estimation -> Quotation (DRAFT/SENT/APPROVED) -> Closed Won -> Contract & Milestone PAID", async ({
    page,
  }) => {
    const suffix = Date.now().toString().slice(-6);
    await page.goto("/signup");
    await page.locator("#organizationName").fill(`Com Org ${suffix}`);
    await page.locator("#fullName").fill("Com Admin");
    await page.locator("#email").fill(`com-${suffix}@alpha.test`);
    await page.locator("#password").fill(PASSWORD);
    await page.getByRole("button", { name: "Đăng ký Organization" }).click();
    await expect(page).toHaveURL(/\/dashboard/);

    // 1. Tạo Account & Opportunity
    await page.goto("/accounts");
    await page.getByRole("button", { name: /Tạo Account/i }).click();
    await page.getByPlaceholder("Acme Corp").fill(`ComCorp ${suffix}`);
    await page.getByRole("button", { name: "Lưu Account" }).click();
    await expect(page.getByText(`ComCorp ${suffix}`)).toBeVisible();

    await page.goto("/pipeline");
    await page.getByRole("button", { name: /Tạo Opportunity/i }).click();
    await page.locator("#opp-title").fill(`Com Deal ${suffix}`);
    await page.locator("#opp-value").fill("9000");
    await page.getByRole("button", { name: "Tạo Opportunity", exact: true }).last().click();
    await expect(page.getByText(`Com Deal ${suffix}`).first()).toBeVisible();

    // 2. Mở Deal Drawer -> Estimation -> Quotation -> Gửi khách -> Duyệt
    await page.getByRole("button", { name: new RegExp(`Com Deal ${suffix}`, "i") }).first().click();

    await page.getByRole("button", { name: "+ Estimation" }).click();
    await page.getByRole("button", { name: "Lưu Estimation" }).click();
    await expect(page.getByText("Ước lượng Backend Java")).toBeVisible();
    await expect(page.getByText(/20 man-days/i)).toBeVisible();

    await page.getByRole("button", { name: "Tạo Báo giá" }).click();
    await expect(page.getByText(/v1 · Báo giá từ Ước lượng Backend Java/)).toBeVisible();
    await expect(page.getByText(/DRAFT/)).toBeVisible();

    await page.getByRole("button", { name: "Gửi khách" }).click();
    await expect(page.getByText(/SENT/)).toBeVisible();

    await page.getByRole("button", { name: "Duyệt" }).click();
    await expect(page.getByText(/APPROVED/)).toBeVisible();

    await page.getByRole("button", { name: "Đóng chi tiết" }).click();

    // 3. Chuyển Opportunity sang Closed Won
    const stageSelect = page.getByLabel(/Chuyển stage cho/i).first();
    const wonValue = await stageSelect.locator("option", { hasText: "Closed Won" }).getAttribute("value");
    if (wonValue) {
      await stageSelect.selectOption(wonValue);
    }
    await expect(page.getByText("Won", { exact: true }).first()).toBeVisible();

    // 4. Sang trang Contracts -> Tạo Contract liên kết Quotation + Milestone -> Transition PAID
    await page.goto("/contracts");
    await expect(page.getByRole("heading", { name: "Contracts & Payment Milestones" })).toBeVisible();

    await page.getByRole("button", { name: /Tạo Contract/i }).click();
    await expect(page.getByRole("heading", { name: "Tạo Contract mới" })).toBeVisible();

    const modal = page.locator("form").filter({ hasText: "Opportunity (Closed Won)" });
    const oppSelect = modal.locator("select").first();
    const oppOpt = await oppSelect.locator("option", { hasText: `Com Deal ${suffix}` }).getAttribute("value");
    if (oppOpt) {
      await oppSelect.selectOption(oppOpt);
    }

    const quotSelect = modal.locator("select").nth(1);
    const quotOpt = await quotSelect.locator("option", { hasText: "Báo giá từ Ước lượng Backend Java" }).getAttribute("value");
    if (quotOpt) {
      await quotSelect.selectOption(quotOpt);
    }

    await modal.getByPlaceholder("VD: Hợp đồng phát triển ERP Portal").fill(`Hợp đồng ERP ${suffix}`);
    await modal.getByPlaceholder("25000").fill("4500");
    await modal.getByRole("button", { name: "Tạo Contract", exact: true }).click();

    await expect(page.getByText(`Hợp đồng ERP ${suffix}`).first()).toBeVisible();
    await expect(page.getByText("Đợt 1 - Tạm ứng 50%")).toBeVisible();
    await expect(page.getByText("PLANNED", { exact: true })).toBeVisible();

    // Transition milestone: PLANNED -> INVOICED -> PAID
    await page.getByRole("button", { name: "Xuất hóa đơn" }).click();
    await expect(page.getByText("INVOICED", { exact: true })).toBeVisible();

    await page.getByRole("button", { name: "Xác nhận đã thu" }).click();
    await expect(page.getByText("PAID", { exact: true })).toBeVisible();
  });
});
