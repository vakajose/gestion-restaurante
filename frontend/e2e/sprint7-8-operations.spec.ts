import { test, expect, Page } from '@playwright/test';
import * as fs from 'fs';
import * as path from 'path';
import { AuthPage } from './pages/auth.page';
import { PosPage } from './pages/pos.page';

const SCREENSHOT_DIR =
  '/home/jvaca/.gemini/antigravity/brain/f59a3bd4-3c0c-4f5c-af5e-3f840bae753e/scratch/e2e-screenshots';

function attachStabilityListeners(page: Page): { pageErrors: string[]; serverErrors: string[] } {
  const pageErrors: string[] = [];
  const serverErrors: string[] = [];

  page.on('pageerror', (err) => {
    pageErrors.push(err.message);
  });

  page.on('response', (res) => {
    if (res.status() >= 500) {
      serverErrors.push(`${res.status()} ${res.url()}`);
    }
  });

  return { pageErrors, serverErrors };
}

test.describe('Sprint 7 & 8 Live E2E + UI/UX Audit (Bloque A & Bloque B)', () => {
  test.beforeAll(() => {
    fs.mkdirSync(SCREENSHOT_DIR, { recursive: true });
  });

  test('1. [S8-01..05] Split-Screen Claro/Oscuro, Sidebar 2 Niveles + Mini-Rail, Guía V31 + Spotlight Dark y Wiki ERP', async ({
    page,
  }) => {
    await page.setViewportSize({ width: 1280, height: 800 });
    const guard = attachStabilityListeners(page);

    // 1.1 Split-screen Onboarding en Claro y Oscuro
    await page.goto('/onboarding');
    await page.evaluate(() => localStorage.clear());
    await page.reload();
    await expect(page.locator('[data-testid="legal-name-input"]')).toBeVisible();
    await page.screenshot({
      path: path.join(SCREENSHOT_DIR, '01_onboarding_light.png'),
      animations: 'disabled',
    });

    await page.locator('[data-testid="theme-toggle-btn"]').click();
    await expect(page.locator('html')).toHaveClass(/dark/);
    await page.screenshot({
      path: path.join(SCREENSHOT_DIR, '02_onboarding_dark.png'),
      animations: 'disabled',
    });

    // 1.2 Login unificado Split-Screen y entrada Admin
    await page.locator('[data-testid="onboarding-go-login-btn"]').click();
    await page.waitForURL('**/auth/login', { timeout: 10000 });
    await expect(page.locator('[data-testid="go-to-onboarding-link"]')).toBeVisible();
    await page.screenshot({
      path: path.join(SCREENSHOT_DIR, '03_login_dark.png'),
      animations: 'disabled',
    });

    await page.locator('[data-testid="theme-toggle-btn"]').click();
    await expect(page.locator('html')).not.toHaveClass(/dark/);

    await page.locator('[data-testid="demo-admin-btn"]').click();
    await page.locator('[data-testid="login-submit-btn"]').click();
    await page.waitForURL((u) => !u.pathname.includes('/auth/login'), { timeout: 15000 });

    // 1.3 Sidebar 2 niveles con ?tab= y Mini-Rail (76px) popover flyout encima del contenido
    const invToggle = page.locator('[data-testid="nav-inventory-toggle"]');
    await expect(invToggle).toBeVisible();
    await invToggle.click();
    const batchNav = page.locator('[data-testid="nav-inventory-batch-load"]');
    await expect(batchNav).toBeVisible();
    await batchNav.click();
    await page.waitForURL('**/inventory?tab=batch-load', { timeout: 10000 });
    await expect(page.locator('[data-testid="tab-batch-load"]')).toHaveAttribute(
      'aria-selected',
      'true'
    );

    const sidebarToggle = page.locator('[data-testid="sidebar-toggle-btn"]');
    await sidebarToggle.click();
    await page.locator('[data-testid="nav-catalog"]').hover();
    await expect(page.locator('[data-testid="sidebar-flyout-catalog"]')).toBeVisible();
    await page.screenshot({
      path: path.join(SCREENSHOT_DIR, '04_minirail_flyout.png'),
      animations: 'disabled',
    });
    await sidebarToggle.click();

    // 1.4 Guía Inicial Side Panel + Paso 0 + Persistencia BD V31 + Spotlight Dark
    const loadGuidePromise = page.waitForResponse(
      (res) => res.url().includes('/api/v1/company/onboarding-guide') && res.request().method() === 'GET'
    );
    await page.locator('[data-testid="restart-tour-btn"]').click();
    await loadGuidePromise;
    const guidePanel = page.locator('[data-testid="product-tour-modal"]');
    await expect(guidePanel).toBeVisible();
    await expect(page.locator('[data-testid="tour-step-zero"]')).toBeVisible();
    await expect(page.locator('[data-testid="tour-direct-url"]')).toContainText('/t/');

    const openShiftCheck = page.locator('[data-testid="tour-check-open-shift"]');
    if (await openShiftCheck.isChecked()) {
      const resetPutPromise = page.waitForResponse(
        (res) => res.url().includes('/api/v1/company/onboarding-guide') && res.request().method() === 'PUT'
      );
      await openShiftCheck.uncheck();
      const resetRes = await resetPutPromise;
      expect(resetRes.status()).toBe(200);
    }
    const savePromise = page.waitForResponse(
      (res) => res.url().includes('/api/v1/company/onboarding-guide') && res.request().method() === 'PUT'
    );
    await openShiftCheck.check();
    const saveRes = await savePromise;
    expect(saveRes.status()).toBe(200);

    await page.reload();
    const reloadGuidePromise = page.waitForResponse(
      (res) => res.url().includes('/api/v1/company/onboarding-guide') && res.request().method() === 'GET'
    );
    await page.locator('[data-testid="restart-tour-btn"]').click();
    await reloadGuidePromise;
    await expect(page.locator('[data-testid="tour-check-open-shift"]')).toBeChecked();

    // Spotlight en modo oscuro (sin bloquear header topbar)
    await page.locator('[data-testid="theme-toggle-btn"]').click();
    await expect(page.locator('html')).toHaveClass(/dark/);
    await page.locator('[data-testid="tour-spotlight-btn"]').click();
    const stopSpotlight = page.locator('[data-testid="stop-spotlight-btn"]');
    await expect(stopSpotlight).toBeVisible();
    await page.screenshot({
      path: path.join(SCREENSHOT_DIR, '05_spotlight_dark.png'),
      animations: 'disabled',
    });
    await stopSpotlight.click();
    await expect(guidePanel).toBeVisible();
    await page.locator('[data-testid="tour-skip-btn"]').click();
    await expect(guidePanel).toBeHidden();

    // 1.5 Wiki In-App ERP (/help/wiki)
    await page.locator('[data-testid="nav-help-wiki"]').click();
    await page.waitForURL('**/help/wiki', { timeout: 10000 });
    await page.locator('[data-testid="wiki-search-input"]').fill('ESC/POS');
    await expect(page.locator('[data-testid="wiki-article-reader"]')).toContainText('ESC/POS');
    await page.screenshot({
      path: path.join(SCREENSHOT_DIR, '06_erp_wiki_dark.png'),
      animations: 'disabled',
    });

    await page.locator('[data-testid="theme-toggle-btn"]').click();
    expect(guard.pageErrors).toEqual([]);
    expect(guard.serverErrors).toEqual([]);
  });

  test('2. [S8-06] Estación de Impresión Térmica ESC/POS (/settings/reporting)', async ({
    page,
  }) => {
    await page.setViewportSize({ width: 1280, height: 800 });
    const guard = attachStabilityListeners(page);
    const auth = new AuthPage(page);
    await auth.loginAsAdmin();

    await page.goto('/settings/reporting');
    // Seleccionar una plantilla térmica de rollo (58mm) en la pestaña Plantillas
    const roll58Btn = page.getByText('Ticket POS 58mm Ultra Compacto').first();
    await expect(roll58Btn).toBeVisible({ timeout: 15000 });
    await roll58Btn.click();
    await expect(page.locator('[data-testid="reporting-preview-iframe"]')).toBeVisible();

    await page.locator('[data-testid="reporting-tab-hardware"]').click();
    const modeSelect = page.locator('[data-testid="printer-mode-select"]');
    await expect(modeSelect).toBeVisible({ timeout: 10000 });

    await modeSelect.selectOption('NETWORK_TCP');
    const hostInput = page.locator('[data-testid="printer-tcp-host"]');
    await expect(hostInput).toBeVisible();
    await hostInput.fill('192.168.1.50');
    const mainWidth = await page.evaluate(
      () => document.querySelector('main')?.getBoundingClientRect().width ?? 0
    );
    expect(mainWidth).toBeGreaterThan(600);
    await page.screenshot({
      path: path.join(SCREENSHOT_DIR, '07_reporting_thermal.png'),
      animations: 'disabled',
    });

    // Con reporting.tcp_printing_enabled = false, el backend rechaza limpiamente sin crash
    const testBtn = page.locator('[data-testid="test-thermal-print-btn"] button');
    await expect(testBtn).toBeVisible();
    const tcpRespPromise = page.waitForResponse((res) =>
      res.url().includes('/api/v1/reporting/print/tcp')
    );
    await testBtn.click();
    const tcpResp = await tcpRespPromise;
    expect([400, 403, 422]).toContain(tcpResp.status());

    await modeSelect.selectOption('BROWSER_IFRAME');
    expect(guard.pageErrors).toEqual([]);
    expect(guard.serverErrors).toEqual([]);
  });

  test('3. [S7-01] Bloque B: Inventario Desacoplado, Carga Múltiple en Lote, Bitácora y Kardex (/inventory)', async ({
    page,
  }) => {
    await page.setViewportSize({ width: 1280, height: 800 });
    const guard = attachStabilityListeners(page);
    const auth = new AuthPage(page);
    await auth.loginAsAdmin();

    await page.goto('/inventory');
    await expect(page.locator('[data-testid="tab-stock"]')).toBeVisible({ timeout: 15000 });
    await expect(page.locator('[data-testid="tab-batch-load"]')).toBeVisible();
    await expect(page.locator('[data-testid="tab-batch-history"]')).toBeVisible();
    await expect(page.locator('[data-testid="tab-kardex"]')).toBeVisible();

    await page.locator('[data-testid="tab-batch-load"]').click();
    const docNum = `FAC-E2E-${Date.now().toString().slice(-4)}`;
    await page.locator('[data-testid="batch-doc-number"]').fill(docNum);
    await page.locator('[data-testid="batch-supplier"]').fill('Proveedor E2E S.R.L.');

    const itemTrigger = page.locator('[data-testid="batch-line-item-select-0-trigger"]');
    await expect(itemTrigger).toBeVisible({ timeout: 15000 });
    await itemTrigger.click();
    await expect(page.locator('[data-testid="batch-line-item-select-0-panel"]')).toBeVisible();
    await page.locator('[data-testid^="batch-line-item-select-0-option-"]').first().click();

    await page.locator('[data-testid="batch-line-qty-0"]').fill('5');
    await page.locator('[data-testid="batch-line-total-0"]').fill('75');
    await expect(page.locator('[data-testid="batch-subtotal"]')).toContainText('75.00');
    await page.screenshot({
      path: path.join(SCREENSHOT_DIR, '08_inventory_batch_load.png'),
      animations: 'disabled',
    });

    const submitPromise = page.waitForResponse(
      (res) => res.url().includes('/api/v1/inventory/batch-loads') && res.request().method() === 'POST'
    );
    await page.locator('[data-testid="submit-batch-load-btn"] button').click();
    const submitRes = await submitPromise;
    expect(submitRes.status()).toBe(201);

    await page.locator('[data-testid="tab-batch-history"]').click();
    await expect(page.locator('[data-testid="batch-loads-table"]')).toContainText(docNum);

    await page.locator('[data-testid="tab-kardex"]').click();
    await expect(page.locator('[data-testid="kardex-table"]')).toBeVisible();

    expect(guard.pageErrors).toEqual([]);
    expect(guard.serverErrors).toEqual([]);
  });

  test('4. [S7-02, S8-07, S7-03] Bloque B POS Precios/Descuentos -> Bloque A Cancelación Multi-Rubro -> Bloque B Finanzas Detalle/Resumen', async ({
    page,
  }) => {
    await page.setViewportSize({ width: 1280, height: 800 });
    const guard = attachStabilityListeners(page);
    const auth = new AuthPage(page);
    const pos = new PosPage(page);
    await auth.loginAsAdmin();

    // 4.1 POS Precios Libre, Descuento Granular y Venta
    await pos.ensureShiftOpen('200.00');
    const firstAddBtn = page.locator('[data-testid^="add-btn-"]').first();
    await expect(firstAddBtn).toBeVisible({ timeout: 15000 });
    await firstAddBtn.click();

    const modifierModal = page.locator('[data-testid="modifier-selection-modal"]');
    if (await modifierModal.isVisible({ timeout: 1000 }).catch(() => false)) {
      await page.locator('[data-testid="confirm-modifiers-btn"]').click();
      await expect(modifierModal).not.toBeVisible();
    }

    await page.locator('[data-testid="item-price-override-btn"]').first().click();
    await expect(page.locator('[data-testid="item-price-override-modal"]')).toBeVisible();
    await page.locator('[data-testid="override-price-input"]').fill('28');
    await page.locator('[data-testid="confirm-price-override-btn"]').click();
    await expect(page.locator('[data-testid="price-overridden-badge"]')).toBeVisible();

    await page.locator('[data-testid="item-discount-btn"]').first().click();
    await expect(page.locator('[data-testid="item-discount-modal"]')).toBeVisible();
    await page.locator('[data-testid="item-discount-fixed-btn"]').click();
    await page.locator('[data-testid="item-discount-value-input"]').fill('2');
    await page.locator('[data-testid="confirm-item-discount-btn"]').click();
    await expect(page.locator('[data-testid="item-discount-badge"]')).toBeVisible();
    await page.screenshot({
      path: path.join(SCREENSHOT_DIR, '09_pos_discounts_override.png'),
      animations: 'disabled',
    });

    await pos.openCheckout();
    await pos.checkoutExactCash({ orderType: 'TAKEOUT' });
    await pos.closeTicket();

    // 4.2 Cash Control Cancelación Multi-Rubro (KITCHEN_PREP_CHECK)
    await page.goto('/cash-control');
    await expect(page.locator('[data-testid="tab-orders"]')).toBeVisible({ timeout: 15000 });
    await page.locator('[data-testid="tab-orders"]').click();

    const detailBtn = page.getByRole('button', { name: /Ver Detalle/i }).first();
    await expect(detailBtn).toBeVisible({ timeout: 15000 });
    await detailBtn.click();

    const cancelOrderBtn = page.locator('[data-testid="btn-cancel-order"]');
    await expect(cancelOrderBtn).toBeVisible({ timeout: 10000 });
    await cancelOrderBtn.click();

    await expect(page.locator('[data-testid="cancel-order-modal-content"]')).toBeVisible();
    await expect(page.locator('[data-testid="switch-was-prepared"]')).toBeVisible();
    await expect(page.locator('[data-testid="select-cancellation-reason"]')).toBeVisible();
    await page.screenshot({
      path: path.join(SCREENSHOT_DIR, '10_cash_control_cancel_policy.png'),
      animations: 'disabled',
    });
    await page.keyboard.press('Escape');

    // 4.3 Finanzas: Resumen Modal vs Ver Detalle completo y retorno
    await page.goto('/finance');
    const summaryBtn = page.getByRole('button', { name: 'Resumen' }).first();
    await expect(summaryBtn).toBeVisible({ timeout: 15000 });
    await summaryBtn.click();

    const goFullBtn = page.locator('[data-testid="btn-summary-to-full-detail"]');
    await expect(goFullBtn).toBeVisible({ timeout: 10000 });
    await page.screenshot({
      path: path.join(SCREENSHOT_DIR, '11_finance_summary_modal.png'),
      animations: 'disabled',
    });

    await goFullBtn.click();
    await expect(page.locator('[data-testid="shift-sales-detail-view"]')).toBeVisible({
      timeout: 15000,
    });
    await expect(page.locator('text=Cargando desglose contable')).toBeHidden({ timeout: 15000 });
    await expect(page.locator('[data-testid="select-print-format"]')).toBeVisible();
    await page.screenshot({
      path: path.join(SCREENSHOT_DIR, '12_finance_detail_view.png'),
      animations: 'disabled',
    });

    await page.locator('[data-testid="btn-back-to-finance"]').click();
    await expect(page.locator('[data-testid^="btn-view-shift-detail-"]').first()).toBeVisible({
      timeout: 15000,
    });

    expect(guard.pageErrors).toEqual([]);
    expect(guard.serverErrors).toEqual([]);
  });

  test('5. [S8-08] Backoffice SaaS React: Selector de Verticales (/tenants) y Wiki (/platform/wiki)', async ({
    page,
  }) => {
    await page.setViewportSize({ width: 1280, height: 800 });
    const guard = attachStabilityListeners(page);

    await page.goto('http://localhost:5173/login');
    await page.getByLabel(/Usuario o Correo/i).fill('superadmin');
    await page.getByLabel(/Contraseña/i).fill('SuperAdminDev123!');
    await page.getByRole('button', { name: /Ingresar al Backoffice/i }).click();

    const loggedInOrChanged = await page
      .waitForURL((u) => !u.pathname.includes('/login'), { timeout: 4000 })
      .then(() => true)
      .catch(() => false);

    if (!loggedInOrChanged) {
      await page.getByLabel(/Contraseña/i).fill('SuperAdminNew2026!');
      await page.getByRole('button', { name: /Ingresar al Backoffice/i }).click();
      await page.waitForURL((u) => !u.pathname.includes('/login'), { timeout: 15000 });
    }

    if (page.url().includes('/profile')) {
      await page.getByLabel(/Contraseña Actual/i).fill('SuperAdminDev123!');
      await page.getByLabel(/^Nueva Contraseña/i).fill('SuperAdminNew2026!');
      await page.getByLabel(/Confirmar Nueva Contraseña/i).fill('SuperAdminNew2026!');
      await page.getByRole('button', { name: /Actualizar Contraseña/i }).click();
      await page.waitForURL('**/dashboard', { timeout: 15000 });
    }

    await page.getByRole('link', { name: 'Inquilinos' }).click();
    await page.waitForURL('**/tenants', { timeout: 10000 });

    await page.getByRole('button', { name: /Nuevo Inquilino/i }).click();
    const retailOption = page.locator('option:has-text("Tienda / Retail (Próximamente)")');
    const gymOption = page.locator('option:has-text("Gimnasio / Fitness (Próximamente)")');
    await expect(retailOption).toBeDisabled();
    await expect(gymOption).toBeDisabled();
    await page.screenshot({
      path: path.join(SCREENSHOT_DIR, '13_backoffice_tenants_vertical.png'),
      animations: 'disabled',
    });
    await page.keyboard.press('Escape');

    await page.getByRole('link', { name: 'Wiki / Manuales' }).click();
    await page.waitForURL('**/platform/wiki', { timeout: 10000 });
    await page.locator('[data-testid="bo-wiki-search"]').fill('ssrf');
    await expect(page.locator('[data-testid="bo-wiki-reader"]')).toContainText(
      'reporting.tcp_printing_enabled'
    );

    const themeBtn = page.locator('button[aria-label*="modo"]');
    if (await themeBtn.isVisible().catch(() => false)) {
      await themeBtn.click();
    }
    await page.screenshot({
      path: path.join(SCREENSHOT_DIR, '14_backoffice_wiki_dark.png'),
      animations: 'disabled',
    });

    expect(guard.pageErrors).toEqual([]);
    expect(guard.serverErrors).toEqual([]);
  });

  test('6. [S8-TASK808..813] Header Empresa, Footer Global, Tour 100vh Flex-Push, Reglas en Catálogo, Combos 2-Col, Menús Limpios y Finanzas Jornadas', async ({
    page,
  }) => {
    await page.setViewportSize({ width: 1280, height: 800 });
    const guard = attachStabilityListeners(page);
    const auth = new AuthPage(page);
    await auth.loginAsAdmin();

    // 6.1 Header empresa + Sidebar Gestión del Restaurante + Footer global + ausencia de [•••] en POS
    await page.goto('/pos');
    await expect(page.locator('[data-testid="restaurant-brand-name"]')).toBeVisible({ timeout: 15000 });
    await expect(page.locator('[data-testid="app-global-footer"]')).toBeVisible();
    await expect(page.locator('[data-testid="main-sidebar"]')).toContainText('Gestión del Restaurante');
    await expect(page.locator('[data-testid="pos-context-menu-btn"]')).toHaveCount(0);
    await page.screenshot({
      path: path.join(SCREENSHOT_DIR, '15_pos_header_footer_clean.png'),
      animations: 'disabled',
    });

    // 6.2 Tour guiado 100vh flex-push sin solapar <main> + Hito 1 Catálogo/Wiki
    await page.locator('[data-testid="restart-tour-btn"]').click();
    const tourDrawer = page.locator('[data-testid="product-tour-modal"]');
    await expect(tourDrawer).toBeVisible({ timeout: 10000 });
    await expect(page.locator('[data-testid="tour-check-customize-catalog"]')).toBeVisible();
    await expect(page.locator('[data-testid="tour-open-wiki-btn"]')).toBeVisible();

    const tourBox = await tourDrawer.boundingBox();
    const mainBox = await page.locator('main').boundingBox();
    expect(tourBox).not.toBeNull();
    expect(mainBox).not.toBeNull();
    if (tourBox && mainBox) {
      expect(tourBox.height).toBeGreaterThanOrEqual(760);
      expect(mainBox.x + mainBox.width).toBeLessThanOrEqual(tourBox.x + 4);
    }
    await page.screenshot({
      path: path.join(SCREENSHOT_DIR, '16_tour_flex_push.png'),
      animations: 'disabled',
    });
    await page.locator('[data-testid="tour-skip-btn"]').click();
    await expect(tourDrawer).toBeHidden();

    // 6.3 Catálogo: Reglas de Precios (?tab=rules), Combos 2-Col y Menús Multi-Día con Buscador
    await page.goto('/catalog?tab=rules');
    await expect(page.locator('[data-testid="pricing-rules-panel"]')).toBeVisible({ timeout: 15000 });

    await page.locator('[data-testid="tab-combos"]').click();
    await page.locator('[data-testid="create-combo-btn"]').click();
    const comboPanel = page.locator('[data-testid="combo-editor-panel"]');
    await expect(comboPanel).toBeVisible();
    await expect(comboPanel.locator('.lg\\:grid-cols-12')).toHaveCount(1);
    await expect(page.locator('[data-testid="combo-price-input"]')).toBeVisible();
    await page.locator('[data-testid="back-to-combos-btn"]').click();

    await page.locator('[data-testid="tab-menus"]').click();
    await expect(page.locator('[data-testid="btn-configure-session"]')).toHaveCount(0);
    await expect(page.locator('[data-testid="goto-finance-sessions-link"]')).toBeVisible();
    await page.locator('[data-testid="btn-create-menu"]').click();
    await expect(page.locator('[data-testid="default-day-chip-MONDAY"]')).toBeVisible();
    await expect(page.locator('[data-testid="default-day-chip-SUNDAY"]')).toBeVisible();
    await expect(page.locator('[data-testid="select-item-dish-trigger"]')).toBeVisible();
    await page.screenshot({
      path: path.join(SCREENSHOT_DIR, '17_catalog_rules_and_menus.png'),
      animations: 'disabled',
    });

    // 6.4 Finanzas: Tab Jornadas (?tab=sessions) y Modal Abrir Jornada Multi-Menú
    await page.goto('/finance?tab=sessions');
    await expect(page.locator('[data-testid="tab-sessions"]')).toHaveClass(/border-primary/);
    await expect(page.locator('[data-testid="finance-sessions-panel"]')).toBeVisible({ timeout: 15000 });
    await page.locator('[data-testid="btn-open-service-session"]').first().click();
    await expect(page.locator('[data-testid="open-service-session-modal"]')).toBeVisible();
    await page.screenshot({
      path: path.join(SCREENSHOT_DIR, '18_finance_sessions_modal.png'),
      animations: 'disabled',
    });
    const openSessionRespPromise = page.waitForResponse(
      (res) =>
        res.url().includes('/api/v1/finance/service-sessions/open') &&
        res.request().method() === 'POST'
    );
    await page.locator('[data-testid="confirm-open-service-session-btn"] button').click();
    const openSessionResp = await openSessionRespPromise;
    expect(openSessionResp.status()).toBe(200);
    await expect(page.locator('[data-testid="open-service-session-modal"]')).toBeHidden();
    await expect(page.locator('[data-testid="active-service-session-card"]')).toBeVisible();

    expect(guard.pageErrors).toEqual([]);
    expect(guard.serverErrors).toEqual([]);
  });
});
