import { test, expect, Page } from '@playwright/test';

/** La sesión continúa al recargar y el token de acceso nunca queda guardado en el navegador. */
async function expectSessionSurvivesReload(page: Page): Promise<void> {
  await page.reload();
  await expect(page.locator('[data-testid="apps-greeting-heading"]')).toBeVisible();
  expect(await page.evaluate(() => localStorage.getItem('auth_token'))).toBeNull();
}

test.describe('Autenticación y Tema (TailwindAdmin)', () => {
  test('debe cargar la vista de login con los estilos y botones de acceso rápido', async ({ page }) => {
    await page.goto('/auth/login');

    // Verificar branding y formulario
    await expect(page.locator('h1')).toContainText('Bienvenido de vuelta');
    await expect(page.locator('#login-input')).toBeVisible();
    await expect(page.locator('#password-input')).toBeVisible();
    await expect(page.locator('[data-testid="demo-admin-btn"]')).toBeVisible();
    await expect(page.locator('[data-testid="demo-cashier-btn"]')).toBeVisible();
  });

  test('debe alternar entre Modo Claro y Modo Oscuro con ThemeService', async ({ page }) => {
    await page.goto('/auth/login');

    const toggleBtn = page.locator('[data-testid="theme-toggle-btn"]');
    await expect(toggleBtn).toBeVisible();

    // Obtener estado inicial
    const initialText = await toggleBtn.textContent();

    // Clic para cambiar tema
    await toggleBtn.click();
    await expect(toggleBtn).not.toHaveText(initialText || '');

    // Verificar clase 'dark' en el elemento html
    const htmlElement = page.locator('html');
    if (initialText?.includes('Modo Oscuro')) {
      await expect(htmlElement).toHaveClass(/dark/);
    } else {
      await expect(htmlElement).not.toHaveClass(/dark/);
    }
  });

  test('debe autenticar al usuario Admin usando el botón Demo Admin y llevarlo a Aplicaciones', async ({ page }) => {
    await page.goto('/auth/login');

    // Clic en atajo Demo Admin
    await page.locator('[data-testid="demo-admin-btn"]').click();
    await expect(page.locator('#login-input')).toHaveValue('admin');
    await expect(page.locator('#password-input')).toHaveValue('admin123');

    // Enviar formulario
    await page.locator('[data-testid="login-submit-btn"]').click();

    // Todos los usuarios entran por la portada de aplicaciones, según sus permisos
    await page.waitForURL('**/apps', { timeout: 15000 });
    await expect(page.locator('[data-testid="app-card-company"]')).toBeVisible();

    await expectSessionSurvivesReload(page);
  });

  test('debe autenticar al usuario Cajero usando el botón Demo Cajero y llevarlo a Aplicaciones', async ({ page }) => {
    await page.goto('/auth/login');

    // Clic en atajo Demo Cajero
    await page.locator('[data-testid="demo-cashier-btn"]').click();
    await expect(page.locator('#login-input')).toHaveValue('cajero1');
    await expect(page.locator('#password-input')).toHaveValue('cajero123');

    // Enviar formulario
    await page.locator('[data-testid="login-submit-btn"]').click();

    await page.waitForURL('**/apps', { timeout: 15000 });
    await expect(page.locator('[data-testid="app-card-pos"]')).toBeVisible();
    await expect(page.locator('[data-testid="app-card-users"]')).toHaveCount(0);

    await expectSessionSurvivesReload(page);
  });
});
