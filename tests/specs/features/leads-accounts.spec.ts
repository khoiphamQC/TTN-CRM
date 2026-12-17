import { expect, test } from "@playwright/test";

const PASSWORD = "StrongPass123!";

test.describe("Feature: Leads & Accounts (TC014, TC028, TC029, TC030)", () => {
  test("Lọc/search Lead, Account trùng tên bị chặn (409) và Lead CONVERTED chỉ đọc", async ({
    page,
  }) => {
    const suffix = Date.now().toString().slice(-6);
    await page.goto("/signup");
    await page.locator("#organizationName").fill(`CRM Org ${suffix}`);
    await page.locator("#fullName").fill("CRM Admin");
    await page.locator("#email").fill(`crm-${suffix}@alpha.test`);
    await page.locator("#password").fill(PASSWORD);
    await page.getByRole("button", { name: "Đăng ký Organization" }).click();
    await expect(page).toHaveURL(/\/dashboard/);

    // Create 2 leads and test search/filter
    await page.goto("/leads");
    await page.getByRole("button", { name: /Tạo Lead/i }).click();
    await page.getByPlaceholder("John Doe").fill(`Alpha Lead ${suffix}`);
    await page.getByPlaceholder("Acme Corp").fill(`SharedCorp ${suffix}`);
    await page.getByRole("button", { name: "Lưu Lead" }).click();
    await expect(page.getByText(`Alpha Lead ${suffix}`)).toBeVisible();

    await page.getByPlaceholder("Tìm tên, công ty, email...").fill(`Alpha Lead ${suffix}`);
    await expect(page.getByText(`Alpha Lead ${suffix}`)).toBeVisible();

    // Convert Lead -> creates Account SharedCorp
    await page.locator("select").first().selectOption("QUALIFIED");
    await page.getByRole("button", { name: "Convert", exact: true }).click();
    await page.getByRole("button", { name: /Xác nhận Convert/i }).click();
    await expect(page.getByText("CONVERTED")).toBeVisible();
    await expect(page.getByText("Read-only")).toBeVisible();

    // TC030: Duplicate Account name (case-insensitive) in same tenant is blocked (409)
    await page.goto("/accounts");
    await expect(page.getByText(`SharedCorp ${suffix}`)).toBeVisible();
    const dupRes = await page.request.post("/api/v1/accounts", {
      data: { name: `sharedcorp ${suffix}` },
    });
    expect(dupRes.status()).toBe(409);
  });
});
