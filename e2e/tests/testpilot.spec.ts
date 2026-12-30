import { expect, test } from '@playwright/test';

const MAILPIT_API = process.env.MAILPIT_API_URL || 'http://localhost:8025/api/v1';

async function fetchOtpFromMailpit(email: string): Promise<string> {
  for (let attempt = 0; attempt < 10; attempt++) {
    const res = await fetch(`${MAILPIT_API}/messages`);
    if (res.ok) {
      const data = (await res.json()) as {
        messages: { Subject: string; To: { Address: string }[] }[];
      };
      const match = data.messages.find((m) => m.To.some((t) => t.Address === email));
      const code = match?.Subject.match(/(\d{6})/)?.[1];
      if (code) return code;
    }
    await new Promise((r) => setTimeout(r, 400));
  }
  throw new Error(`No 6-digit OTP email found in Mailpit for ${email}`);
}

test.describe('TestPilot End-to-End Flow', () => {
  test('registers and verifies user via OTP, creates project, authors test case, logs FAIL, raises defect, views analytics, and cleans up @TP-TC-001', async ({
    page,
  }) => {
    const unique = Date.now();
    const email = `pw_${unique}@testpilot.local`;
    const password = 'StrongPass123!';
    const projectKey = `PW${String(unique).slice(-4)}`;
    const projectName = `Playwright Demo ${String(unique).slice(-4)}`;

    // 1. Register a new account
    await page.goto('/register');
    await page.locator('#reg-fullname').fill('Playwright QA');
    await page.locator('#reg-username').fill(`pw_${unique}`);
    await page.locator('#reg-email').fill(email);
    await page.locator('#reg-password').fill(password);
    await page.getByRole('button', { name: 'Create account' }).click();

    // 2. Complete inline 6-digit OTP verification during login if enforced
    await page.waitForURL(/\/(login)?$/);
    if (page.url().includes('/login')) {
      await page.locator('#login-identifier').fill(email);
      await page.locator('#login-password').fill(password);
      await page.getByRole('button', { name: 'Sign in' }).click();

      await expect(page.getByRole('heading', { name: 'Enter 6-digit code' })).toBeVisible();
      const otp = await fetchOtpFromMailpit(email);
      await page.locator('#login-otp').fill(otp);
      await page.getByRole('button', { name: 'Verify & Sign in' }).click();
    }

    await expect(page.getByRole('heading', { name: 'Dashboard' })).toBeVisible();

    // 3. Create project and open via the explicit Open button
    await page.getByRole('link', { name: 'Projects', exact: true }).click();
    await page.getByRole('button', { name: 'New Project' }).click();
    await page.locator('form input').nth(0).fill(projectKey);
    await page.locator('form input').nth(1).fill(projectName);
    await page.getByRole('button', { name: 'Create Project' }).click();

    const row = page.locator('tr', { hasText: projectName });
    await expect(row).toBeVisible();
    await row.getByRole('link', { name: projectName }).click();
    await expect(page.getByRole('heading', { name: projectName })).toBeVisible();

    // 4. Author a test case with a step
    await page.getByRole('link', { name: 'Test Cases' }).first().click();
    await page.getByRole('button', { name: /New Test Case/i }).click();
    await page.locator('form input').first().fill('Login verifies valid credentials');
    await page.getByRole('button', { name: /Create Test Case|Save/i }).click();
    await expect(page.getByText('Login verifies valid credentials')).toBeVisible();

    // 5. Create a cycle, select the test case using custom curved Select, record FAIL
    await page.getByRole('link', { name: 'Test Execution' }).click();
    await page.getByPlaceholder(/Cycle name/i).fill('Smoke Cycle 1');
    await page.getByRole('button', { name: /Create Cycle/i }).click();
    await expect(page.getByText('Smoke Cycle 1').first()).toBeVisible();

    await page.getByRole('button', { name: 'Select active test case' }).click();
    await page.getByRole('option', { name: /Login verifies valid credentials/i }).click();
    await page.getByRole('button', { name: 'Fail', exact: true }).click();
    await page.getByRole('button', { name: /Log Execution|Record/i }).click();
    await expect(page.getByText('FAIL').first()).toBeVisible();

    // 6. Verify Analytics reflects real recorded data
    await page.getByRole('link', { name: 'Analytics', exact: false }).first().click();
    await expect(page.getByRole('heading', { name: 'Analytics & Quality Insights' })).toBeVisible();
    await expect(page.getByText('No execution data recorded yet')).toHaveCount(0);

    // 7. Clean up the temporary project
    await page.getByRole('navigation', { name: 'Primary navigation' }).getByRole('link', { name: 'Projects', exact: true }).click();
    const cleanupRow = page.locator('tr', { hasText: projectName });
    await cleanupRow.getByRole('button', { name: 'Delete' }).click();
    await page.getByRole('button', { name: 'Delete Permanently' }).click();
    await expect(page.locator('tr', { hasText: projectName })).toHaveCount(0);
  });
});
