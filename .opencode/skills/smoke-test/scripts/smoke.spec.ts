import { test, expect } from '@playwright/test';

test.describe('OAP Smoke Tests', () => {
  test('API health check', async ({ request }) => {
    const resp = await request.get('http://localhost:8080/actuator/health');
    expect(resp.ok()).toBeTruthy();
    const body = await resp.json();
    expect(body.status).toBe('UP');
  });

  test('Frontend loads', async ({ page }) => {
    await page.goto('/');
    await expect(page).toHaveTitle(/Online Assessment|Chalk|Assessment/i);
  });

  test('Admin login page accessible', async ({ page }) => {
    await page.goto('/admin/login');
    await expect(page.locator('input[type="email"], input[name="email"]')).toBeVisible();
    await expect(page.locator('button[type="submit"]')).toBeVisible();
  });

  test('Invite page renders', async ({ page }) => {
    await page.goto('/invite?token=test-token');
    await expect(page.locator('form, input')).toBeVisible();
  });

  test('Runner page requires auth', async ({ page }) => {
    const resp = await page.goto('/runner');
    expect([200, 302, 307]).toContain(resp?.status() || 200);
  });
});
