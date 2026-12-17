import { expect, test } from "@playwright/test";

const PASSWORD = "StrongPass123!";

test.describe("TTNCRM MVP Phase 1 E2E", () => {
  test("E2E-01: Signup Org mới, Dashboard, Logout và Login kiểm tra sai mật khẩu", async ({
    page,
  }) => {
    const suffix = Date.now().toString().slice(-6);
    const email = `e2e-admin-${suffix}@alpha.test`;
    const orgName = `E2E Alpha ${suffix}`;

    await page.goto("/signup");
    await page.locator("#organizationName").fill(orgName);
    await page.locator("#fullName").fill("E2E Admin");
    await page.locator("#email").fill(email);
    await page.locator("#password").fill(PASSWORD);
    await page.getByRole("button", { name: "Đăng ký Organization" }).click();

    await expect(page).toHaveURL(/\/dashboard/);
    await expect(page.getByRole("heading", { name: orgName })).toBeVisible();

    // Logout
    await page.getByRole("button", { name: "Đăng xuất" }).click();
    await expect(page).toHaveURL(/\/login/);

    // Negative login (wrong password)
    await expect(page.getByRole("heading", { name: "Đăng nhập TTNCRM" })).toBeVisible();
    await page.locator("#email").first().fill(email);
    await page.locator("#password").first().fill("WrongPass999!");
    await page.getByRole("button", { name: "Đăng nhập" }).click();
    await expect(page.getByText(/không đúng|Invalid/i)).toBeVisible();

    // Valid login
    await page.locator("#password").first().fill(PASSWORD);
    await page.getByRole("button", { name: "Đăng nhập" }).click();
    await expect(page).toHaveURL(/\/dashboard/);
  });

  test("E2E-02 & E2E-03: Lead -> Convert -> Pipeline & Brief -> Closed Won -> Delivery Handover", async ({
    page,
  }) => {
    const suffix = Date.now().toString().slice(-6);
    const adminEmail = `e2e-flow-${suffix}@alpha.test`;
    const orgName = `E2E Flow ${suffix}`;

    // 1. Signup Org Admin
    await page.goto("/signup");
    await page.locator("#organizationName").fill(orgName);
    await page.locator("#fullName").fill("Flow Admin");
    await page.locator("#email").fill(adminEmail);
    await page.locator("#password").fill(PASSWORD);
    await page.getByRole("button", { name: "Đăng ký Organization" }).click();
    await expect(page).toHaveURL(/\/dashboard/);

    // 2. Create Lead & Convert Lead
    await page.goto("/leads");
    await page.getByRole("button", { name: /Tạo Lead/i }).click();
    await page.getByPlaceholder("John Doe").fill(`Khách Hàng ${suffix}`);
    await page.getByPlaceholder("Acme Corp").fill(`Acme ${suffix}`);
    await page.getByRole("button", { name: "Lưu Lead" }).click();

    await expect(page.getByText(`Khách Hàng ${suffix}`)).toBeVisible();
    // Change status to QUALIFIED then Convert
    const statusSelect = page.locator("select").first();
    await statusSelect.selectOption("QUALIFIED");
    await page.getByRole("button", { name: "Convert", exact: true }).click();
    await page.getByRole("button", { name: /Xác nhận Convert/i }).click();

    await expect(page.getByText("CONVERTED")).toBeVisible();

    // 3. Verify Account created
    await page.goto("/accounts");
    await expect(page.getByText(`Acme ${suffix}`)).toBeVisible();

    // 4. Open Pipeline, inspect Deal Drawer, add Brief, Task, Activity & move to Closed Won
    await page.goto("/pipeline");
    const dealCard = page.getByRole("button", { name: new RegExp(`Acme ${suffix}`, "i") }).first();
    await expect(dealCard).toBeVisible();
    await dealCard.click();

    // Add Task
    await page.getByPlaceholder(/Thêm việc cần làm/i).fill("Chuẩn bị đề xuất kỹ thuật");
    await page.getByRole("button", { name: "Thêm", exact: true }).click();
    await expect(page.getByText("Chuẩn bị đề xuất kỹ thuật")).toBeVisible();

    // Add Activity
    await page.getByPlaceholder(/Tiêu đề hoạt động/i).fill("Gọi xác nhận scope");
    await page.getByRole("button", { name: "Lưu", exact: true }).click();
    await expect(page.getByText("Gọi xác nhận scope")).toBeVisible();

    // Save Requirement Brief
    await page.getByRole("button", { name: /Tạo Brief/i }).click();
    await page.getByPlaceholder(/Tóm tắt yêu cầu/i).fill(`Xây dựng hệ thống CRM cho Acme ${suffix}`);
    await page.getByPlaceholder("Budget Min").fill("25000");
    await page.getByPlaceholder("Budget Max").fill("40000");
    await page.getByRole("button", { name: "Lưu Brief" }).click();
    await expect(page.getByText(`Xây dựng hệ thống CRM cho Acme ${suffix}`)).toBeVisible();

    // Close drawer and move stage to Closed Won
    await page.getByRole("button", { name: "Đóng chi tiết" }).click();
    const stageSelect = page.getByLabel(/Chuyển stage cho/i).first();
    const wonOption = await stageSelect.locator("option", { hasText: "Closed Won" }).getAttribute("value");
    if (wonOption) {
      await stageSelect.selectOption(wonOption);
    }
    await expect(page.getByText("Won", { exact: true }).first()).toBeVisible();

    // 5. Create & Accept Delivery Handover
    await page.goto("/handovers");
    await page.getByRole("button", { name: /Tạo Handover/i }).click();
    await page.getByRole("button", { name: "Tạo Handover", exact: true }).last().click();
    await expect(page.getByText("PENDING").first()).toBeVisible();

    await page.getByRole("button", { name: /Bắt đầu Review/i }).click();
    await expect(page.getByText("IN_REVIEW").first()).toBeVisible();

    await page.getByRole("button", { name: /Chấp nhận \(Accept\)/i }).click();
    await expect(page.getByText("ACCEPTED").first()).toBeVisible();

    // 6. Verify Dashboard KPI & Notification Bell
    await page.goto("/dashboard");
    await expect(page.getByText(/1 đã nhận/)).toBeVisible();
    await page.getByRole("button", { name: "Thông báo" }).click();
    await expect(page.getByText(/Thông báo \(/)).toBeVisible();
  });

  test("E2E-04: Cross-Tenant Isolation - Org Beta không thấy dữ liệu của Org Alpha", async ({
    page,
  }) => {
    const suffix = Date.now().toString().slice(-6);
    await page.goto("/signup");
    await page.locator("#organizationName").fill(`Beta Iso ${suffix}`);
    await page.locator("#fullName").fill("Beta Admin");
    await page.locator("#email").fill(`beta-${suffix}@beta.test`);
    await page.locator("#password").fill(PASSWORD);
    await page.getByRole("button", { name: "Đăng ký Organization" }).click();
    await expect(page).toHaveURL(/\/dashboard/);

    await page.goto("/leads");
    await expect(page.getByText(/Chưa có Lead nào/i)).toBeVisible();

    await page.goto("/handovers");
    await expect(page.getByText(/Chưa có Delivery Handover nào/i)).toBeVisible();
  });
});
