import { expect, test } from '@playwright/test';
import { BasePage } from '../pages/BasePage';

const WORKSPACE_ROUTES = [
  { path: '/', label: /AI|Dashboard|Mechanic/i },
  { path: '/ai-hub', label: /AI/i },
  { path: '/mechanic', label: /Mechanic/i },
  { path: '/diagnostics', label: /Diagnostic|Health/i },
  { path: '/garage', label: /Garage/i },
  { path: '/service-history', label: /Service/i },
  { path: '/trips', label: /Trip|Route|Explore/i },
  { path: '/trips/plan', label: /Route|Planner/i },
  { path: '/trips/live', label: /Live|Ride|GPS/i },
  { path: '/trips/history', label: /History|Trips/i },
  { path: '/fuel', label: /Fuel/i },
  { path: '/weather', label: /Weather/i },
  { path: '/nearby', label: /Nearby|Service|Pump/i },
  { path: '/search', label: /Search/i },
  { path: '/safety', label: /Safety|SOS/i },
  { path: '/documents', label: /Document/i },
  { path: '/contacts', label: /Contact|Emergency/i },
  { path: '/notifications', label: /Notification|Alert/i },
  { path: '/profile', label: /Profile|Rider/i },
  { path: '/achievements', label: /Achievement|Badge/i },
  { path: '/preferences', label: /Preference|Unit/i },
  { path: '/about', label: /About|MotoBuddy/i },
];

test.describe('Workspace Navigation, Layout, and Accessibility', () => {
  test('all 22 authenticated workspace routes render cleanly with zero uncaught errors', async ({ page }) => {
    const base = new BasePage(page);
    await base.clearSessionAndStorage();
    const entered = await base.enterGuestMode();
    test.skip(!entered, 'Continue as Guest button not present on checked-out revision');

    for (const r of WORKSPACE_ROUTES) {
      await page.goto(r.path, { waitUntil: 'domcontentloaded' });
      await expect(page.locator('main, body').first()).toBeVisible();
      await expect(page.getByText(r.label).first()).toBeVisible();
    }
    await base.assertNoUncaughtErrors();
  });

  test('responsive layout fits desktop and mobile viewports without horizontal overflow', async ({ page }) => {
    const base = new BasePage(page);
    await base.clearSessionAndStorage();
    const entered = await base.enterGuestMode();
    test.skip(!entered, 'Continue as Guest button not present on checked-out revision');

    await page.setViewportSize({ width: 1440, height: 900 });
    await page.goto('/');
    const desktopOverflow = await page.evaluate(() => document.documentElement.scrollWidth - document.documentElement.clientWidth);
    expect(desktopOverflow).toBeLessThanOrEqual(4);

    await page.setViewportSize({ width: 390, height: 844 });
    await page.goto('/');
    const mobileOverflow = await page.evaluate(() => document.documentElement.scrollWidth - document.documentElement.clientWidth);
    expect(mobileOverflow).toBeLessThanOrEqual(4);
    await base.assertNoUncaughtErrors();
  });
});
