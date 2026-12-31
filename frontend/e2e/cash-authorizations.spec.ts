import { test, expect } from '@playwright/test';
import { AuthPage } from './pages/auth.page';
import { CashControlPage } from './pages/cash-control.page';

const SUPERVISOR_PIN = '4826';

test.describe('Caja: autorizaciones con PIN, bloqueo de cierre y Mis Turnos (BUG-1104 / BUG-1107 / TASK-1126)', () => {
  test.beforeAll(async ({ request, baseURL }) => {
    const login = await request.post(`${baseURL}/api/v1/auth/login`, {
      data: { tenantIdentifier: 'demo-restaurant', login: 'admin', password: 'admin123' },
    });
    expect(login.ok()).toBeTruthy();
    const { token } = await login.json();
    const pin = await request.put(`${baseURL}/api/v1/profile/pin`, {
      headers: { Authorization: `Bearer ${token}` },
      data: { pin: SUPERVISOR_PIN },
    });
    expect(pin.ok()).toBeTruthy();
  });

  test('el cajero no cierra con un gasto pendiente, el supervisor lo autoriza con PIN y el cierre queda en Mis Turnos', async ({ page }) => {
    const cash = new CashControlPage(page);
    await new AuthPage(page).loginAsCashier();
    await cash.goto();
    await cash.ensureShiftOpen('250.00');

    await cash.registerExpense(`Hielo ${Date.now()}`, '20.00');

    await cash.btnCloseShift.click();
    await expect(cash.inputActualCash).toBeHidden();
    await expect(cash.pendingAuthNotice).toBeVisible();

    await cash.authorizePendingWithPin(SUPERVISOR_PIN);
    await expect(cash.pendingAuthNotice).toBeHidden();

    await cash.registerExpenseWithPin(`Taxi ${Date.now()}`, '15.00', SUPERVISOR_PIN);
    await expect(cash.pendingAuthNotice).toBeHidden();

    await cash.startClosing();
    await cash.page.locator('[data-testid="module-context-back-btn"]').click();
    await expect(cash.btnContinueClosing).toBeVisible();
    expect(await cash.closeShift('215.00')).toContain('Efectivo esperado');
    await cash.tabMyShifts.click();
    await expect(cash.myShiftRows.first()).toContainText('En revisión');
    await cash.myShiftRows.first().getByRole('button', { name: 'Ver detalle' }).click();
    await expect(cash.myShiftDetail.locator('[data-testid="review-cash-card"]')).toContainText('Esperado');
  });
});
