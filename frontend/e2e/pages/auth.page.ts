import { Page, expect } from '@playwright/test';

export class AuthPage {
  constructor(private readonly page: Page) {}

  async gotoLogin(): Promise<void> {
    await this.page.goto('/auth/login');
    await expect(this.page.locator('[data-testid="login-submit-btn"]')).toBeVisible();
  }

  async loginWithCredentials(tenantIdentifier: string, login: string, password: string): Promise<void> {
    await this.gotoLogin();
    const tenantField = this.page.locator('[formControlName="tenantIdentifier"]');
    if (await tenantField.isVisible()) {
      await tenantField.fill(tenantIdentifier);
    }
    await this.page.locator('[formControlName="login"]').fill(login);
    await this.page.locator('[formControlName="password"]').fill(password);
    await this.page.locator('[data-testid="login-submit-btn"]').click();
  }

  async loginAsCashier(): Promise<void> {
    await this.gotoLogin();
    const shortcut = this.page.locator('[data-testid="demo-cashier-btn"]');
    if (await shortcut.count()) {
      await shortcut.click();
      await this.page.locator('[data-testid="login-submit-btn"]').click();
    } else {
      await this.loginWithCredentials('demo-restaurant', 'cajero', 'cajero123');
    }
    await this.page.waitForURL((url) => !url.pathname.includes('/auth/login'), { timeout: 15000 });
  }

  async loginAsAdmin(): Promise<void> {
    await this.gotoLogin();
    const shortcut = this.page.locator('[data-testid="demo-admin-btn"]');
    if (await shortcut.count()) {
      await shortcut.click();
      await this.page.locator('[data-testid="login-submit-btn"]').click();
    } else {
      await this.loginWithCredentials('demo-restaurant', 'admin', 'admin123');
    }
    await this.page.waitForURL((url) => !url.pathname.includes('/auth/login'), { timeout: 15000 });
  }
}
