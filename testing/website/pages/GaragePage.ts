import { expect } from '@playwright/test';
import { BasePage } from './BasePage';

export class GaragePage extends BasePage {
  async open() {
    await this.goto('/garage');
    await expect(this.page.getByRole('heading', { name: /Garage|Motorcycle/i }).first()).toBeVisible();
  }

  async addBike(make: string, model: string, year: string, odometerKm: string) {
    const addBtn = this.page.getByRole('button', { name: /Add Motorcycle|Add Bike/i }).first();
    await addBtn.click();
    const modal = this.page.locator('[role="dialog"]').last();
    await expect(modal).toBeVisible();
    await modal.getByLabel(/Make|Brand/i).fill(make);
    await modal.getByLabel(/Model/i).fill(model);
    await modal.getByLabel(/Year/i).fill(year);
    await modal.getByLabel(/Odometer/i).fill(odometerKm);
    await modal.getByRole('button', { name: /Save|Add|Submit/i }).click();
  }
}
