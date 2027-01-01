import { test, expect } from '@playwright/test';
import { AuthPage } from './pages/auth.page';
import { PosPage } from './pages/pos.page';
import { CashControlPage } from './pages/cash-control.page';
import { FinancePage } from './pages/finance.page';

test.describe('Jornada Completa de Servicio: Invariante POS, Ventas, Gastos, Arqueo y Consolidación (PB-046 / TASK-412)', () => {
  test.describe.configure({ mode: 'serial' });

  const expenseDesc = 'Hielo y servilletas urgentes ' + Date.now();

  let authPage: AuthPage;
  let posPage: PosPage;
  let cashControlPage: CashControlPage;
  let financePage: FinancePage;

  test.beforeEach(async ({ page }) => {
    authPage = new AuthPage(page);
    posPage = new PosPage(page);
    cashControlPage = new CashControlPage(page);
    financePage = new FinancePage(page);
  });

  test('1. Paso 1: Apertura o Aseguramiento de Turno en POS con Fondo Inicial', async () => {
    await authPage.loginAsCashier();
    await posPage.ensureShiftOpen('200.00');
  });

  test('2. Paso 2: Venta en POS con Modalidad Para Llevar y Cobro Exacto en Efectivo', async ({ page }) => {
    await authPage.loginAsCashier();
    await posPage.goto();

    // Asegurar que el catálogo esté listo
    const addDishBtn = page.locator('[data-testid^="add-btn-"]').first();
    await expect(addDishBtn).toBeVisible({ timeout: 15000 });
    await addDishBtn.click();

    // Si se abrió modal de modificadores, confirmar selección
    const confirmModBtn = page.locator('[data-testid="confirm-modifiers-btn"]');
    if (await confirmModBtn.isVisible({ timeout: 1500 }).catch(() => false)) {
      await confirmModBtn.click();
    }

    // Abrir modal de cobro desde el carrito
    await posPage.openCheckout();

    // Seleccionar modalidad Para Llevar y cliente opcional
    await posPage.checkoutExactCash({
      orderType: 'TAKEOUT',
      customerName: 'Carlos Mendoza',
    });

    // Validar el ticket emitido: cliente y medio de pago
    await expect(posPage.ticketModal).toBeVisible();
    await expect(posPage.ticketPreview).toContainText('Carlos Mendoza');
    await expect(posPage.ticketPreview).toContainText('EFECTIVO');

    // Cerrar ticket para volver al catálogo
    await posPage.closeTicket();
  });

  test('3. Paso 3: Visor en Vivo en Control de Caja y Registro de Gasto Menor', async ({ page }) => {
    await authPage.loginAsCashier();
    await cashControlPage.goto();

    // Comprobar que la comanda anterior aparece en el visor de comandas
    await expect(page.locator('table tbody tr').first()).toBeVisible({ timeout: 10000 });

    // Filtrar por Mis Ventas y luego Todas
    await cashControlPage.filterByCashier('MINE');
    await cashControlPage.filterByCashier('ALL');

    // Registrar solicitud de gasto menor de emergencia
    await cashControlPage.registerExpense(expenseDesc, '35.00');

    // La solicitud queda Pendiente en Autorizaciones
    await cashControlPage.tabAuthorizations.click();
    const request = page.locator('[data-testid="authorization-item"]').filter({ hasText: expenseDesc });
    await expect(request).toBeVisible({ timeout: 10000 });
    await expect(request.getByText('Pendiente')).toBeVisible();
  });

  test('4. Paso 4: el administrador autoriza el gasto en Supervisión de Ventas', async () => {
    await authPage.loginAsAdmin();
    await financePage.goto();

    await financePage.approveAuthorization(expenseDesc);
  });

  test('5. Paso 5: Arqueo Físico Exacto y Cierre de Turno en Control de Caja', async () => {
    await authPage.loginAsAdmin();
    await cashControlPage.goto();

    // Conteo a ciegas: la diferencia aparece solo después de confirmar
    const result = await cashControlPage.closeShift('200.00', 'Cierre de jornada certificada E2E');
    expect(result).toContain('Diferencia');

    // Verificar que el turno ahora está cerrado
    await expect(cashControlPage.btnOpenShift).toBeVisible({ timeout: 15000 });
  });

  test('6. Paso 6: consolidación del turno en Supervisión de Ventas', async () => {
    await authPage.loginAsAdmin();
    await financePage.goto();

    await financePage.consolidateShift('Turno auditado y consolidado por gerencia');
  });
});
