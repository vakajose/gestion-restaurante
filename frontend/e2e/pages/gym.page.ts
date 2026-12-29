import { Page, expect } from '@playwright/test';

export class GymPage {
  constructor(private readonly page: Page) {}

  async onboardGymTenant(legalName: string, username: string, password: string): Promise<void> {
    await this.page.goto('/onboarding');
    await this.page.evaluate(() => localStorage.clear());
    await this.page.goto('/');
    await this.page.waitForURL('**/onboarding', { timeout: 15000 });

    await this.page.locator('[data-testid="legal-name-input"]').fill(legalName);
    await this.page.locator('[data-testid="admin-username-input"]').fill(username);
    await this.page.locator('[data-testid="admin-password-input"]').fill(password);
    await this.page.locator('[data-testid="step1-next-btn"]').click();

    await expect(this.page.locator('[data-testid="confirm-password-input"]')).toBeVisible();
    await this.page.locator('[data-testid="confirm-password-input"]').fill(password);
    await this.page.locator('[data-testid="step1-next-btn"]').click();

    await expect(this.page.locator('[data-testid="vertical-card-GYM"]')).toBeEnabled();
    await this.page.locator('[data-testid="vertical-card-GYM"]').click();
    await this.page.locator('[data-testid="step2-next-btn"]').click();

    await expect(this.page.locator('[data-testid="template-card-GYM_STANDARD"]')).toBeVisible();
    await this.page.locator('[data-testid="template-card-GYM_STANDARD"]').click();
    await this.page.locator('[data-testid="open-summary-btn"]').click();
    await this.page.locator('[data-testid="confirm-onboarding-btn"]').click();

    const continueBtn = this.page.locator('[data-testid="onboarding-continue-pos-btn"]');
    await expect(
      continueBtn.or(this.page.locator('[data-testid="nav-customers"], [data-testid="nav-gym-members"]'))
    ).toBeVisible({ timeout: 20000 });
    if (await continueBtn.isVisible().catch(() => false)) {
      await continueBtn.click();
    }
    await this.page.waitForURL('**/pos', { timeout: 15000 });

    const tourSkipBtn = this.page.locator('[data-testid="tour-skip-btn"]');
    if (await tourSkipBtn.isVisible({ timeout: 3000 }).catch(() => false)) {
      await tourSkipBtn.click();
    }
  }

  async createMember(fullName: string, ci: string): Promise<void> {
    await this.page.locator('[data-testid="nav-customers"], [data-testid="nav-gym-members"]').first().click();
    await this.page.waitForURL('**/customers', { timeout: 15000 });

    const newBtn = this.page.locator('[data-testid="new-member-btn"] button').or(
      this.page.locator('[data-testid="new-member-btn"]')
    );
    await newBtn.first().click();

    await this.page.locator('[data-testid="member-fullname-input"]').fill(fullName);
    await this.page.locator('[data-testid="member-document-input"]').fill(ci);

    const saveBtn = this.page.locator('[data-testid="save-member-btn"] button').or(
      this.page.locator('[data-testid="save-member-btn"]')
    );
    await saveBtn.first().click();

    await expect(this.page.locator('[data-testid="member-qr-value"]')).toContainText('GYM-QR-');
    await expect(this.page.locator('[data-testid="member-biometrics-coming-soon"]')).toBeVisible();
  }

  async verifyReceptionAndKiosk(ci: string): Promise<void> {
    await this.page.locator('[data-testid="nav-gym-reception"]').click();
    await this.page.waitForURL('**/subscriptions/reception', { timeout: 15000 });
    await this.page.locator('[data-testid="reception-checkin-input"]').fill(ci);

    const checkInBtn = this.page.locator('[data-testid="reception-checkin-btn"] button').or(
      this.page.locator('[data-testid="reception-checkin-btn"]')
    );
    await checkInBtn.first().click();
    await expect(this.page.locator('[data-testid="reception-checkin-result"]')).toBeVisible();

    await this.page.goto('/subscriptions/kiosk');
    await expect(this.page.locator('[data-testid="gym-kiosk-screen"]')).toBeVisible();
    await expect(this.page.locator('[data-testid="main-sidebar"]')).toBeHidden();
    await expect(this.page.locator('[data-testid="kiosk-logout-btn"]')).toBeVisible();
  }
}
