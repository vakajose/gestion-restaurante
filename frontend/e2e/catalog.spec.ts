import { test, expect } from '@playwright/test';

test.describe('Catálogo Comercial PB-100 (Zero-Legacy)', () => {
  test.beforeEach(async ({ page }) => {
    await page.goto('/auth/login');
    await page.locator('[data-testid="demo-admin-btn"]').click();
    await page.locator('[data-testid="login-submit-btn"]').click();
    await page.waitForURL('**/apps', { timeout: 15000 });
  });

  test('debe navegar al Catálogo y mostrar las 6 pestañas comerciales sin Materias Primas', async ({ page }) => {
    await page.goto('/catalog');
    await expect(page.locator('[data-testid="module-context-chips"]')).toBeVisible({ timeout: 15000 });

    await expect(page.locator('[data-testid="tab-dishes"]')).toBeVisible();
    await expect(page.locator('[data-testid="tab-menus"]')).toBeVisible();
    await expect(page.locator('[data-testid="tab-categories"]')).toBeVisible();
    await expect(page.locator('[data-testid="tab-combos"]')).toBeVisible();
    await expect(page.locator('[data-testid="tab-modifiers"]')).toBeVisible();
    await expect(page.locator('[data-testid="tab-rules"]')).toBeVisible();
    await expect(page.locator('[data-testid="tab-ingredients"]')).toHaveCount(0);
  });

  test('debe listar los productos del catálogo y abrir el Paso 2 del drawer de vendibles', async ({ page }) => {
    await page.goto('/catalog');
    await page.locator('[data-testid="tab-dishes"]').click();
    await expect(page.locator('[data-testid="create-dish-btn"]')).toBeVisible({ timeout: 10000 });

    await page.locator('[data-testid="create-dish-btn"]').click();
    await expect(page.locator('[data-testid="dish-step-2"]')).toBeVisible({ timeout: 10000 });
  });

  test('debe alternar a la pestaña de Categorías y desplegar el Editor de Combos en extensión', async ({ page }) => {
    await page.goto('/catalog');
    await page.locator('[data-testid="tab-categories"]').click();
    await expect(page.locator('[data-testid="create-category-btn"]')).toBeVisible({ timeout: 10000 });

    await page.locator('[data-testid="tab-combos"]').click();
    await page.locator('[data-testid="create-combo-btn"]').click();
    await expect(page.locator('[data-testid="extension-combo-editor"]')).toBeVisible({ timeout: 10000 });
    await page.locator('[data-testid="module-context-back-btn"]').click();
    await expect(page.locator('[data-testid="tab-dishes"]')).toBeVisible();
  });
});
