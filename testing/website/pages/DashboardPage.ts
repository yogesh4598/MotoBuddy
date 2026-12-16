import { expect } from '@playwright/test';
import { BasePage } from './BasePage';

export class DashboardPage extends BasePage {
  async assertAiFirstWorkspaceVisible() {
    await expect(this.page).toHaveURL(/\/$/);
    await expect(this.page.getByText(/AI Mechanic|Intelligence|Diagnostic/i).first()).toBeVisible();
  }

  async openSidebarLink(labelRegex: RegExp) {
    await this.page.locator('aside, nav').getByRole('link', { name: labelRegex }).first().click();
  }
}
