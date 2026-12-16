import { expect } from '@playwright/test';
import { BasePage } from './BasePage';

export class LoginPage extends BasePage {
  async open() {
    await this.goto('/login');
    await expect(this.page.getByRole('heading', { name: /Sign In|Welcome Back/i })).toBeVisible();
  }

  async fillCredentials(email: string, password: string) {
    await this.page.getByLabel(/Email/i).fill(email);
    await this.page.getByLabel(/^Password$/i).fill(password);
  }

  async submit() {
    await this.page.getByRole('button', { name: /Sign In/i }).first().click();
  }

  async continueAsGuest() {
    await this.page.getByRole('button', { name: /Continue as Guest/i }).click();
    await this.page.waitForURL('**/');
  }

  async goToRegister() {
    await this.page.getByRole('link', { name: /Create Account|Register|Sign Up/i }).click();
    await this.page.waitForURL('**/register');
  }

  async goToForgotPassword() {
    await this.page.getByRole('link', { name: /Forgot/i }).click();
    await this.page.waitForURL('**/forgot-password');
  }
}
