import { Page, expect } from '@playwright/test';

export class Sprint8Page {
  constructor(private readonly page: Page) {}

  async startFreshAtRoot(): Promise<void> {
    await this.page.goto('/onboarding');
    await this.page.evaluate(() => localStorage.clear());
    await this.page.goto('/');
    await this.page.waitForURL('**/onboarding', { timeout: 15000 });
    await expect(this.page.locator('[data-testid="legal-name-input"]')).toBeVisible();
  }

  async completeSplitScreenOnboarding(
    legalName: string,
    username: string,
    password: string
  ): Promise<void> {
    await this.page.locator('[data-testid="legal-name-input"]').fill(legalName);
    await expect(this.page.locator('[data-testid="slug-display-label"]')).toBeVisible();

    await this.page.locator('[data-testid="admin-username-input"]').fill(username);
    await this.page.locator('[data-testid="admin-password-input"]').fill(password);
    await this.page.locator('[data-testid="step1-next-btn"]').click();

    await expect(this.page.locator('[data-testid="confirm-password-inline-section"]')).toBeVisible();
    const confirmInput = this.page.locator('[data-testid="confirm-password-input"]');
    await expect(confirmInput).toBeVisible();
    await confirmInput.fill(password);
    await this.page.locator('[data-testid="step1-next-btn"]').click();

    await expect(this.page.locator('[data-testid="vertical-card-RESTAURANT"]')).toBeVisible();
    await expect(this.page.locator('[data-testid="vertical-card-RETAIL"]')).toBeDisabled();
    await expect(this.page.locator('[data-testid="vertical-card-GYM"]')).toBeDisabled();
    await this.page.locator('[data-testid="step2-next-btn"]').click();

    await expect(this.page.locator('[data-testid="template-card-FAST_FOOD"]')).toBeVisible();
    await this.page.locator('[data-testid="template-card-FAST_FOOD"]').click();
    await this.page.locator('[data-testid="open-summary-btn"]').click();

    await expect(this.page.locator('[data-testid="onboarding-summary-inline"]')).toBeVisible();
    await this.page.locator('[data-testid="confirm-onboarding-btn"]').click();

    const continueBtn = this.page.locator('[data-testid="onboarding-continue-pos-btn"]');
    await expect(
      continueBtn.or(this.page.locator('[data-testid="pos-topbar-modality-selector"]'))
    ).toBeVisible({ timeout: 20000 });

    if (await continueBtn.isVisible().catch(() => false)) {
      await continueBtn.click();
    }
    await this.page.waitForURL('**/pos', { timeout: 15000 });
  }

  async verifyGuidePanelPasoZeroAndClose(): Promise<void> {
    const panel = this.page.locator('[data-testid="product-tour-modal"]');
    await expect(panel).toBeVisible();
    await expect(this.page.locator('[data-testid="tour-step-zero"]')).toBeVisible();
    await expect(this.page.locator('[data-testid="tour-direct-url"]')).toContainText('/t/');

    await this.page.locator('[data-testid="copy-direct-link-btn"]').click();
    await expect(this.page.locator('[data-testid="copy-direct-link-btn"]')).toContainText('¡Copiado!');

    await this.page.locator('[data-testid="tour-spotlight-btn"]').click();
    const stopBtn = this.page.locator('[data-testid="stop-spotlight-btn"]');
    await expect(stopBtn).toBeVisible();
    await stopBtn.click();

    await expect(panel).toBeVisible();
    await this.page.locator('[data-testid="tour-skip-btn"]').click();
    await expect(panel).toBeHidden();
  }

  async verifyTwoLevelSidebarAndWiki(): Promise<void> {
    await expect(this.page.locator('[data-testid="restaurant-brand-name"]')).toBeVisible();
    await expect(this.page.locator('[data-testid="app-global-footer"]')).toBeVisible();
    await expect(this.page.locator('[data-testid="main-sidebar"]')).toContainText(
      'Gestión del Restaurante'
    );

    const catalogToggle = this.page.locator('[data-testid="nav-catalog-toggle"]');
    await expect(catalogToggle).toBeVisible();
    await catalogToggle.click();
    await expect(this.page.locator('[data-testid="nav-catalog-menus"]')).toBeVisible();
    await expect(this.page.locator('[data-testid="nav-catalog-rules"]')).toBeVisible();

    await this.page.locator('[data-testid="nav-help-wiki"]').click();
    await this.page.waitForURL('**/help/wiki', { timeout: 15000 });
    await expect(this.page.locator('[data-testid="wiki-article-list"]')).toBeVisible();

    await this.page.locator('[data-testid="wiki-search-input"]').fill('ESC/POS');
    await expect(this.page.locator('[data-testid="wiki-article-reader"]')).toContainText(
      'ESC/POS'
    );
  }
}
