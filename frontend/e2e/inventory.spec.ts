import { test, expect } from '@playwright/test';
import { AuthPage } from './pages/auth.page';

test.describe('Inventario y Almacén PB-100 (4 Pestañas y Extensiones)', () => {
  test.beforeEach(async ({ page }) => {
    const auth = new AuthPage(page);
    await auth.loginAsAdmin();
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

  test('debe abrir el Importador de Catálogo Inicial (.xlsx), verificar footer de Nuevo Artículo y volver a Stock', async ({ page }) => {
    await page.goto('/inventory');
    await page.locator('[data-testid="create-inventory-item-btn"] button').click();
    await expect(page.locator('[data-testid="item-master-drawer"]')).toBeVisible({ timeout: 10000 });
    await expect(page.locator('[data-testid="save-item-btn"]')).toBeVisible();
    await page.locator('[data-testid="ui-drawer-close-btn"]').click();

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
    await expect(page.locator('[data-testid="open-writeoff-drawer-btn"]')).toHaveCount(1);
    await page.locator('[data-testid="open-writeoff-drawer-btn"] button').click();
    await expect(page.locator('[data-testid="writeoff-drawer"]')).toBeVisible();
    await expect(page.locator('[data-testid="adj-dir-out"]')).toBeVisible();
    await expect(page.locator('[data-testid="adj-dir-in"]')).toBeVisible();
    await expect(page.locator('[data-testid="confirm-writeoff-btn"]')).toBeVisible();
  });

  test('debe abrir Ventas sin descontar como subnivel de Kardex y Bajas y volver', async ({ page }) => {
    await page.goto('/inventory');
    await page.locator('[data-testid="tab-kardex"]').click();
    await page.locator('[data-testid="open-pending-deductions-btn"] button').click();

    await expect(page.locator('[data-testid="extension-pending-deductions"]')).toBeVisible();
    await expect(page.getByText('Estas ventas se cobraron, pero su stock aún no se descontó.')).toBeVisible();
    await page.locator('[data-testid="pending-deductions-filter"]').selectOption('covered');
    await expect(page.getByText('No se descontaron porque un conteo posterior ya corrigió su stock.')).toBeVisible();
    await expect(page.getByText('No se pudieron cargar las ventas.')).toHaveCount(0);

    await page.locator('[data-testid="module-context-back-btn"]').click();
    await expect(page.locator('[data-testid="kardex-table"]')).toBeVisible();
  });
});
