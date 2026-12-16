import { expect } from '@playwright/test';
import { BasePage } from './BasePage';

export class MechanicPage extends BasePage {
  async open() {
    await this.goto('/mechanic');
    await expect(this.page.getByText(/AI Mechanic|Robo Workshop/i).first()).toBeVisible();
  }

  async sendPrompt(prompt: string) {
    const input = this.page.locator('input[placeholder*="symptom" i], textarea[placeholder*="symptom" i], input[placeholder*="Describe" i]').first();
    await expect(input).toBeVisible();
    await input.fill(prompt);
    await input.press('Enter');
  }
}
