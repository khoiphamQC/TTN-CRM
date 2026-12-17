import { expect, test } from "@playwright/test";

const PASSWORD = "StrongPass123!";

test.describe("Feature: File Attachments S3/MinIO (TC039-TC041)", () => {
  test("Upload, Download và Delete file đính kèm trên Requirement Brief qua MinIO", async ({
    page,
  }) => {
    const suffix = Date.now().toString().slice(-6);
    await page.goto("/signup");
    await page.locator("#organizationName").fill(`Att Org ${suffix}`);
    await page.locator("#fullName").fill("Att Admin");
    await page.locator("#email").fill(`att-${suffix}@alpha.test`);
    await page.locator("#password").fill(PASSWORD);
    await page.getByRole("button", { name: "Đăng ký Organization" }).click();
    await expect(page).toHaveURL(/\/dashboard/);

    await page.goto("/accounts");
    await page.getByRole("button", { name: /Tạo Account/i }).click();
    await page.getByPlaceholder("Acme Corp").fill(`AttCorp ${suffix}`);
    await page.getByRole("button", { name: "Lưu Account" }).click();
    await expect(page.getByText(`AttCorp ${suffix}`)).toBeVisible();

    await page.goto("/pipeline");
    await page.getByRole("button", { name: /Tạo Opportunity/i }).click();
    await page.locator("#opp-title").fill(`Att Deal ${suffix}`);
    await page.locator("#opp-value").fill("12000");
    await page.getByRole("button", { name: "Tạo Opportunity", exact: true }).last().click();
    await expect(page.getByText(`Att Deal ${suffix}`).first()).toBeVisible();

    await page.getByRole("button", { name: new RegExp(`Att Deal ${suffix}`, "i") }).first().click();

    await page.getByRole("button", { name: /Tạo Brief/i }).click();
    await page.getByPlaceholder(/Tóm tắt yêu cầu/i).fill(`Brief ${suffix}`);
    await page.getByRole("button", { name: "Lưu Brief" }).click();
    await expect(page.getByText(`Brief ${suffix}`)).toBeVisible();

    // Upload file PDF thật vào MinIO qua Backend
    const fileInput = page.locator('input[type="file"]').first();
    await fileInput.setInputFiles({
      name: "brief-spec.pdf",
      mimeType: "application/pdf",
      buffer: Buffer.from("%PDF-1.4 TTNCRM MinIO E2E"),
    });

    await expect(page.getByText("brief-spec.pdf")).toBeVisible();
    await expect(page.getByText("Tài liệu Brief (1)")).toBeVisible();

    // Verify download link trả về 200 & đúng nội dung từ MinIO
    const downloadHref = await page
      .getByRole("link", { name: "Tải brief-spec.pdf" })
      .getAttribute("href");
    expect(downloadHref).toBeTruthy();
    const downloadRes = await page.request.get(downloadHref!);
    expect(downloadRes.status()).toBe(200);
    expect((await downloadRes.body()).toString()).toContain("TTNCRM MinIO E2E");

    // Delete file
    await page.getByRole("button", { name: "Xóa brief-spec.pdf" }).click();
    await expect(page.getByText("brief-spec.pdf")).toHaveCount(0);
  });
});
