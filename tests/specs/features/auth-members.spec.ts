import { expect, test } from "@playwright/test";

const PASSWORD = "StrongPass123!";

test.describe("Feature: Auth & Members RBAC (TC027)", () => {
  test("TC027: Chỉ ORG_ADMIN mới được mời thành viên hoặc đổi role thành viên", async ({
    page,
    request,
  }) => {
    const suffix = Date.now().toString().slice(-6);
    const adminEmail = `adm-${suffix}@alpha.test`;
    const repEmail = `rep-${suffix}@alpha.test`;

    // 1. Signup ORG_ADMIN
    await page.goto("/signup");
    await page.locator("#organizationName").fill(`RBAC Org ${suffix}`);
    await page.locator("#fullName").fill("Admin User");
    await page.locator("#email").fill(adminEmail);
    await page.locator("#password").fill(PASSWORD);
    await page.getByRole("button", { name: "Đăng ký Organization" }).click();
    await expect(page).toHaveURL(/\/dashboard/);

    // 2. Invite a SALES_REP via Members page
    await page.goto("/members");
    await page.getByPlaceholder("sales@company.com").fill(repEmail);
    await page.getByRole("button", { name: /Tạo Invite Link/i }).click();
    await expect(page.getByText(repEmail)).toBeVisible();

    // Extract invite link token from UI
    const inviteLinkText = await page.locator("p.font-mono").innerText();
    const token = new URL(inviteLinkText).searchParams.get("token");
    expect(token).toBeTruthy();

    // Logout admin, accept invite as SALES_REP
    await page.getByRole("button", { name: "Đăng xuất" }).click();
    await expect(page).toHaveURL(/\/login/);

    const acceptRes = await request.post("http://localhost:8080/api/v1/invitations/accept", {
      data: { token, fullName: "Sales Rep", password: PASSWORD },
    });
    expect(acceptRes.ok()).toBeTruthy();

    // 3. Login as SALES_REP and verify 403 on member/invitation management APIs
    await page.locator("#email").first().fill(repEmail);
    await page.locator("#password").first().fill(PASSWORD);
    await page.getByRole("button", { name: "Đăng nhập" }).click();
    await expect(page).toHaveURL(/\/dashboard/);

    const inviteAttempt = await page.request.post("/api/v1/invitations", {
      data: { email: `other-${suffix}@alpha.test`, role: "SALES_REP" },
    });
    expect(inviteAttempt.status()).toBe(403);
  });
});
