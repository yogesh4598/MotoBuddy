import { expect, type Page } from '@playwright/test';

export class BasePage {
  readonly pageErrors: string[] = [];
  readonly consoleErrors: string[] = [];

  constructor(protected readonly page: Page) {
    this.page.on('pageerror', (err) => {
      this.pageErrors.push(err.message);
    });
    this.page.on('console', (msg) => {
      if (msg.type() === 'error') {
        const txt = msg.text();
        // Ignore expected network auth rejections when testing negative login/backend-off cases
        if (!txt.includes('status of 401') && !txt.includes('status of 403') && !txt.includes('status of 400')) {
          this.consoleErrors.push(txt);
        }
      }
    });
  }

  async goto(route: string) {
    await this.page.goto(route, { waitUntil: 'domcontentloaded' });
  }

  async enterGuestMode(): Promise<boolean> {
    await this.goto('/login');
    const guestBtn = this.page.getByRole('button', { name: /Continue as Guest/i });
    const visible = await guestBtn
      .waitFor({ state: 'visible', timeout: 3500 })
      .then(() => true)
      .catch(() => false);
    if (!visible) {
      return false;
    }
    await guestBtn.click();
    await this.page.waitForURL('**/');
    return true;
  }

  async clearSessionAndStorage() {
    await this.goto('/login');
    await this.page.evaluate(() => {
      window.localStorage.clear();
      window.sessionStorage.clear();
    });
  }

  async assertNoUncaughtErrors() {
    expect(this.pageErrors, `Uncaught page errors: ${this.pageErrors.join(' | ')}`).toEqual([]);
  }
}
