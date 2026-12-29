import { test, expect } from '@playwright/test';

test.describe('Inventario y Almacén PB-100 (4 Pestañas y Extensiones)', () => {
  test.beforeEach(async ({ page }) => {
    await page.goto('/auth/login');
    await page.locator('[data-testid="demo-admin-btn"]').click();
    await page.locator('[data-testid="login-submit-btn"]').click();
    await page.waitForURL('**/apps', { timeout: 15000 });
  });

  test('debe mostrar exactamente las 4 pestañas operativas de Inventario', async ({ page }) => {
    await page.goto('/inventory');
    await expect(page.locator('h1')).toContainText('Inventario y Almacén');

    await expect(page.locator('[data-testid="tab-stock"]')).toBeVisible({ timeout: 15000 });
    await expect(page.locator('[data-testid="tab-batch-load"]')).toBeVisible();
    await expect(page.locator('[data-testid="tab-counts"]')).toBeVisible();
    await expect(page.locator('[data-testid="tab-kardex"]')).toBeVisible();
    await expect(page.locator('[data-testid="tab-batch-history"]')).toHaveCount(0);
  });

  test('debe abrir el Importador de Catálogo Inicial (.xlsx) y volver a Stock y Artículos', async ({ page }) => {
    await page.goto('/inventory');
    await page.locator('[data-testid="open-bulk-onboarding-btn"] button').click();

    await expect(page.locator('[data-testid="extension-bulk-onboarding"]')).toBeVisible({ timeout: 10000 });
    await expect(page.locator('[data-testid="bulk-download-template-btn"]')).toBeVisible();
    await expect(page.locator('[data-testid="tab-batch-load"]')).toHaveCount(0);

    await page.locator('[data-testid="module-context-back-btn"]').click();
    await expect(page.locator('[data-testid="tab-batch-load"]')).toBeVisible();
  });

  test('debe alternar a Conteo Físico y abrir su extensión de Historial', async ({ page }) => {
    await page.goto('/inventory');
    await page.locator('[data-testid="tab-counts"]').click();
    await expect(page.locator('[data-testid="blind-count-toggle"]')).toBeVisible({ timeout: 10000 });

    await page.locator('[data-testid="open-count-history-btn"] button').click();
    await expect(page.locator('[data-testid="extension-count-history"]')).toBeVisible();
  });

  test('debe alternar a Kardex y Bajas y abrir el drawer plano de ajuste tipificado', async ({ page }) => {
    await page.goto('/inventory');
    await page.locator('[data-testid="tab-kardex"]').click();

    await expect(page.locator('[data-testid="kardex-table"]')).toBeVisible({ timeout: 10000 });
    await page.locator('[data-testid="open-writeoff-drawer-btn"]').click();
    await expect(page.locator('[data-testid="writeoff-drawer"]')).toBeVisible();
    await expect(page.locator('[data-testid="adj-dir-out"]')).toBeVisible();
    await expect(page.locator('[data-testid="adj-dir-in"]')).toBeVisible();
  });
});
