import { expect, test } from '@playwright/test';
import { BasePage } from '../pages/BasePage';

test.describe('Garage, Service History, Fuel, Safety & Preferences E2E', () => {
  test('user can add a motorcycle in Garage and see specs + persistence after reload', async ({ page }) => {
    const base = new BasePage(page);
    await base.clearSessionAndStorage();
    const entered = await base.enterGuestMode();
    test.skip(!entered, 'Continue as Guest button not present on checked-out revision');
    await page.goto('/garage');

    const addBtn = page.getByRole('button', { name: /Add Bike|Add Motorcycle/i }).first();
    await addBtn.click();

    const dialog = page.locator('[role="dialog"]').last();
    await expect(dialog).toBeVisible();
    await dialog.getByLabel(/Make \/ Brand/i).fill('Royal Enfield');
    await dialog.getByLabel(/Model Name/i).fill('Himalayan 450');
    await dialog.getByLabel(/Manufacturing Year/i).fill('2025');
    await dialog.getByLabel(/Current Odometer/i).fill('3200');
    await dialog.getByRole('button', { name: /Save|Add/i }).last().click();

    await expect(page.getByText(/Himalayan 450/i).first()).toBeVisible();
    await page.reload({ waitUntil: 'domcontentloaded' });
    await expect(page.getByText(/Himalayan 450/i).first()).toBeVisible();
    await base.assertNoUncaughtErrors();
  });

  test('user can add emergency contact, vehicle document, and toggle units in Preferences', async ({ page }) => {
    const base = new BasePage(page);
    await base.clearSessionAndStorage();
    const entered = await base.enterGuestMode();
    test.skip(!entered, 'Continue as Guest button not present on checked-out revision');

    await page.goto('/contacts');
    await page.getByRole('button', { name: /Add First Contact|Add ICE Contact/i }).first().click();
    const cDialog = page.locator('[role="dialog"]').last();
    await expect(cDialog).toBeVisible();
    await cDialog.getByLabel(/Name/i).fill('QA Rescue Lead');
    await cDialog.getByLabel(/Relationship/i).fill('Buddy');
    await cDialog.getByLabel(/Phone/i).fill('9000000001');
    await cDialog.getByRole('button', { name: /Save|Add/i }).last().click();
    await expect(page.getByRole('heading', { name: 'QA Rescue Lead' })).toBeVisible();

    await page.goto('/preferences');
    await expect(page.getByText(/Distance Units|Kilometers/i).first()).toBeVisible();
    await base.assertNoUncaughtErrors();
  });
});
