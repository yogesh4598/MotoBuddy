import { expect, test } from '@playwright/test';
import { BasePage } from '../pages/BasePage';
import { LoginPage } from '../pages/LoginPage';

test.describe('Authentication, Validation, and Guest Preview', () => {
  test('unauthenticated root redirects to /login and renders brand form', async ({ page }) => {
    const base = new BasePage(page);
    await base.clearSessionAndStorage();
    await page.goto('/');
    await expect(page).toHaveURL(/\/login/);
    await expect(page.getByLabel(/Email Address/i)).toBeVisible();
    await expect(page.getByLabel(/^Password$/i)).toBeVisible();
    await base.assertNoUncaughtErrors();
  });

  test('register page blocks fake and malformed email addresses cleanly', async ({ page }) => {
    const base = new BasePage(page);
    await base.clearSessionAndStorage();
    await page.goto('/register');
    await page.getByLabel(/Full Name/i).fill('Test Rider');
    await page.getByLabel(/Email Address/i).fill('fake@fake.com');
    await page.getByLabel(/^Password$/i).fill('MotoPass123');
    await page.getByLabel(/Confirm Password/i).fill('MotoPass123');
    await page.getByRole('button', { name: /Create|Register|Send/i }).first().click();
    await expect(page.getByText(/disposable|fake|valid|allowed|inbox/i).first()).toBeVisible();
    await base.assertNoUncaughtErrors();
  });

  test('login page links cleanly to Forgot Password and Register', async ({ page }) => {
    const login = new LoginPage(page);
    await login.clearSessionAndStorage();
    await login.open();
    await login.goToForgotPassword();
    await expect(page.getByLabel(/Registered Email Address/i)).toBeVisible();
    await page.goto('/login');
    await login.goToRegister();
    await expect(page.getByLabel(/Full Name/i)).toBeVisible();
    await login.assertNoUncaughtErrors();
  });

  test('guest mode enters workspace without backend token and allows sign out', async ({ page }) => {
    const base = new BasePage(page);
    await base.clearSessionAndStorage();
    const entered = await base.enterGuestMode();
    test.skip(!entered, 'Continue as Guest button not present on checked-out revision');
    await expect(page).toHaveURL(/\/$/);
    await expect(page.getByText(/Guest/i).first()).toBeVisible();

    const signOutBtn = page.getByRole('button', { name: /Sign Out|Exit Guest|Logout/i }).first();
    if (await signOutBtn.isVisible().catch(() => false)) {
      await signOutBtn.click();
      const confirmModal = page.locator('[role="dialog"]').last();
      if (await confirmModal.isVisible().catch(() => false)) {
        await confirmModal.getByRole('button', { name: /Sign Out|Logout|Confirm|Exit/i }).last().click();
      }
      await expect(page).toHaveURL(/\/login/);
    }
    await base.assertNoUncaughtErrors();
  });
});
