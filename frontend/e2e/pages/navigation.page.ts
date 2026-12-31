import { Page, expect } from '@playwright/test';

/** Navegación del ERP: portada de aplicaciones y chips de sección en el Topbar. */
export class NavigationPage {
  constructor(private readonly page: Page) {}

  async openApp(appId: string): Promise<void> {
    await this.page.locator('[data-testid="nav-apps"]').click();
    await this.page.waitForURL('**/apps', { timeout: 15000 });
    await this.page.locator(`[data-testid="app-card-${appId}"]`).click();
  }

  async openSection(testId: string): Promise<void> {
    const chip = this.page
      .locator('[data-testid="module-context-chips"]')
      .locator(`[data-testid="${testId}"]`);
    await chip.click();
    await expect(chip).toHaveAttribute('aria-selected', 'true');
  }
}
