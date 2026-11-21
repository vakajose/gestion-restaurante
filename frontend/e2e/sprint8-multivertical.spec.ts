import { test, expect } from '@playwright/test';
import { Sprint8Page } from './pages/sprint8.page';

test.describe('Sprint 8 Multi-Rubro, Onboarding Split-Screen, Guía Spotlight y Wiki (TASK-806)', () => {
  test('1. Entrada raíz redirige a /onboarding, completa 3 pasos, ejecuta Side Panel Guía + Spotlight y navega por Sidebar 2 niveles a /help/wiki', async ({
    page,
  }) => {
    const s8 = new Sprint8Page(page);
    const uniqueSuffix = Date.now().toString().slice(-6);

    await s8.startFreshAtRoot();
    await s8.completeSplitScreenOnboarding(
      `Bistro E2E ${uniqueSuffix}`,
      `admin_${uniqueSuffix}`,
      'PasswordE2E123!'
    );

    await s8.verifyGuidePanelPasoZeroAndClose();
    await s8.verifyTwoLevelSidebarAndWiki();

    await expect(page.locator('[data-testid="wiki-article-reader"] script')).toHaveCount(0);
  });

  test('2. Pantalla /auth/login reconoce empresa vinculada y enlaza al registro Split-Screen', async ({
    page,
  }) => {
    await page.goto('/auth/login');
    await page.evaluate(() => {
      localStorage.setItem(
        'tecton_bound_tenant',
        JSON.stringify({ slug: 'demo-restaurante', commercialName: 'Demo Restaurante' })
      );
    });
    await page.reload();

    await expect(page.locator('[data-testid="bound-tenant-name"]')).toContainText(
      'Demo Restaurante'
    );
    await expect(page.locator('[data-testid="go-to-onboarding-link"]')).toBeVisible();
    await page.locator('[data-testid="go-to-onboarding-link"]').click();
    await page.waitForURL('**/onboarding', { timeout: 10000 });
  });
});
