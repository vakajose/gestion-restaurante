import { test, expect } from '@playwright/test';
import { AuthPage } from './pages/auth.page';
import { FinancePage } from './pages/finance.page';
import { CashControlPage } from './pages/cash-control.page';

test.describe('Supervisión de Ventas y Control de Caja', () => {
  let authPage: AuthPage;
  let financePage: FinancePage;
  let cashControlPage: CashControlPage;

  test.beforeEach(async ({ page }) => {
    authPage = new AuthPage(page);
    financePage = new FinancePage(page);
    cashControlPage = new CashControlPage(page);

    // Autenticar previamente con Admin
    await authPage.loginAsAdmin();
  });

  test('entra en Jornadas con sus tres secciones y sin acciones de cajero', async ({ page }) => {
    await financePage.goto();

    await expect(financePage.tabSessions).toHaveAttribute('aria-selected', 'true');
    await expect(financePage.tabShifts).toBeVisible();
    await expect(financePage.tabAuthorizations).toBeVisible();
    await expect(page.locator('[data-testid="today-session"]')).toBeVisible();
    await expect(page.locator('[data-testid="btn-open-shift"], [data-testid="btn-new-request"]')).toHaveCount(0);
  });

  test('lista los turnos en revisión por defecto y permite ver otros estados', async ({ page }) => {
    await financePage.goto();
    await financePage.selectTab('shifts');

    const status = page.locator('[data-testid="filter-status"]');
    await expect(status).toHaveValue('IN_REVIEW');
    await expect(page.locator('[data-testid="kpi-to-review"]')).toBeVisible();

    await status.selectOption('CONSOLIDATED');
    await expect(page.locator('[data-testid="btn-consolidate-filtered"]')).toBeDisabled();
  });

  test('muestra la bandeja de autorizaciones de la sucursal', async ({ page }) => {
    await financePage.goto();
    await financePage.selectTab('authorizations');

    await expect(page.locator('[data-testid="authorization-queue-container"]')).toBeVisible();
    await expect(page.locator('[data-testid="btn-approve-all"]')).toBeVisible();
  });

  test('debe acceder a Control de Caja chica y visualizar arqueo en vivo', async ({ page }) => {
    await cashControlPage.goto();
    await expect(page.locator('h1')).toContainText('Control de Caja');

    // KPIs de gaveta operativa
    await expect(page.locator('[data-testid="kpi-drawer-cash"]')).toBeVisible();
    await expect(page.locator('text=Ventas Digitales')).toBeVisible();
    await expect(page.locator('text=Total Ventas Turno')).toBeVisible();
    await expect(page.locator('text=Gastos Aprobados')).toBeVisible();
  });
});
