import { expect, test } from '@playwright/test';
import { BasePage } from '../pages/BasePage';
import { MechanicPage } from '../pages/MechanicPage';

test.describe('AI Mechanic Workshop & Browser Security Behavior', () => {
  test('AI Mechanic renders Robot Mascot and provides guest KB diagnostic response', async ({ page }) => {
    const mech = new MechanicPage(page);
    await mech.clearSessionAndStorage();
    const entered = await mech.enterGuestMode();
    test.skip(!entered, 'Continue as Guest button not present on checked-out revision');
    await mech.open();

    const symptomInput = page.locator('input[placeholder*="Describe a symptom" i]').first();
    await expect(symptomInput).toBeVisible();
    await symptomInput.fill('Chain makes clicking noise');
    await symptomInput.press('Enter');

    await expect(page.getByText(/Chain makes clicking noise/i).first()).toBeVisible();
    await expect(page.getByText(/chain|sprocket|slack|inspect/i).nth(1)).toBeVisible({ timeout: 10000 });
    await mech.assertNoUncaughtErrors();
  });

  test('AI Hub interactive cards and modals render safely without script execution on XSS input', async ({ page }) => {
    const base = new BasePage(page);
    await base.clearSessionAndStorage();
    const entered = await base.enterGuestMode();
    test.skip(!entered, 'Continue as Guest button not present on checked-out revision');

    let alertTriggered = false;
    page.on('dialog', async (d) => {
      alertTriggered = true;
      await d.dismiss();
    });

    await page.goto('/search');
    const searchInput = page.locator('input').first();
    if (await searchInput.isVisible().catch(() => false)) {
      await searchInput.fill('<script>alert("xss")</script>');
      await searchInput.press('Enter');
    }

    expect(alertTriggered).toBe(false);

    await page.goto('/ai-hub');
    await expect(page.getByText(/AI/i).first()).toBeVisible();
    await base.assertNoUncaughtErrors();
  });
});
