import { Page, Locator, expect } from '@playwright/test';

export class CashControlPage {
  readonly btnOpenShift: Locator;
  readonly btnCloseShift: Locator;
  readonly btnNewRequest: Locator;
  readonly tabOrders: Locator;
  readonly tabAuthorizations: Locator;
  readonly tabMyShifts: Locator;
  readonly btnContinueClosing: Locator;
  readonly closingResult: Locator;
  readonly pendingAuthNotice: Locator;
  readonly myShiftRows: Locator;
  readonly myShiftDetail: Locator;
  readonly inputInitialCash: Locator;
  readonly inputActualCash: Locator;
  readonly inputExpenseDesc: Locator;
  readonly inputExpenseAmount: Locator;
  readonly filterCashierAll: Locator;
  readonly filterCashierMine: Locator;
  readonly selectPaymentFilter: Locator;

  constructor(readonly page: Page) {
    this.btnOpenShift = this.page.locator('[data-testid="btn-open-shift"]');
    this.btnCloseShift = this.page.locator('[data-testid="btn-close-shift"]');
    this.btnNewRequest = this.page.locator('[data-testid="btn-new-request"]');
    this.tabOrders = this.page.locator('[data-testid="tab-orders"]');
    this.tabAuthorizations = this.page.locator('[data-testid="tab-authorizations"]');
    this.tabMyShifts = this.page.locator('[data-testid="tab-my-shifts"]');
    this.btnContinueClosing = this.page.locator('[data-testid="btn-continue-closing"]');
    this.closingResult = this.page.locator('[data-testid="closing-result"]');
    this.pendingAuthNotice = this.page.locator('[data-testid="pending-auth-notice"]');
    this.myShiftRows = this.page.locator('[data-testid="my-shift-row"]');
    this.myShiftDetail = this.page.locator('[data-testid="shift-review"]');
    this.inputInitialCash = this.page.locator('[data-testid="initial-cash-input"]');
    this.inputActualCash = this.page.locator('[data-testid="input-actual-cash"]');
    this.inputExpenseDesc = this.page.locator('[data-testid="input-expense-desc"]');
    this.inputExpenseAmount = this.page.locator('[data-testid="input-expense-amount"]');
    this.filterCashierAll = this.page.locator('[data-testid="filter-cashier-all"]');
    this.filterCashierMine = this.page.locator('[data-testid="filter-cashier-mine"]');
    this.selectPaymentFilter = this.page.locator('[data-testid="select-payment-filter"]');
  }

  async goto(): Promise<void> {
    await this.page.goto('/cash-control');
    await expect(this.page.locator('h1:has-text("Control de Caja")')).toBeVisible({ timeout: 15000 });
  }

  async openShift(initialCash = '200.00'): Promise<void> {
    await expect(this.btnOpenShift).toBeVisible({ timeout: 10000 });
    await this.btnOpenShift.click();
    await expect(this.inputInitialCash).toBeVisible();
    await this.inputInitialCash.fill(initialCash);
    await this.page.locator('[data-testid="confirm-open-shift-btn"]').click();
    await expect(this.inputInitialCash).not.toBeVisible({ timeout: 10000 });
  }

  async ensureShiftOpen(initialCash = '200.00'): Promise<void> {
    await expect(this.btnOpenShift.or(this.btnCloseShift).or(this.btnContinueClosing)).toBeVisible({ timeout: 10000 });
    if (await this.btnContinueClosing.isVisible()) {
      await this.btnContinueClosing.click();
      await this.page.locator('[data-testid="btn-cancel-closing"] button').click();
    }
    if (await this.btnOpenShift.isVisible()) {
      await this.openShift(initialCash);
    }
    await expect(this.btnCloseShift).toBeVisible({ timeout: 10000 });
  }

  private async enterPin(pin: string): Promise<void> {
    for (const digit of pin) {
      await this.page.locator(`[data-testid="pin-num-${digit}"]`).click();
    }
  }

  private async openExpenseRequest(): Promise<void> {
    await expect(this.btnNewRequest).toBeVisible({ timeout: 10000 });
    await this.btnNewRequest.click();
    await this.page.locator('[data-testid="request-expense"]').click();
    await expect(this.inputExpenseDesc).toBeVisible();
  }

  async registerExpenseWithPin(desc: string, amount: string, pin: string): Promise<void> {
    await this.openExpenseRequest();
    await this.inputExpenseDesc.fill(desc);
    await this.inputExpenseAmount.fill(amount);
    await this.page.locator('[data-testid="expense-auth-pin"]').click();
    await this.enterPin(pin);
    await this.page.locator('[data-testid="btn-submit-expense"]').click();
    await expect(this.inputExpenseDesc).not.toBeVisible({ timeout: 10000 });
  }

  /** Autoriza una a una todas las solicitudes pendientes visibles en la pestaña Autorizaciones. */
  async authorizePendingWithPin(pin: string): Promise<void> {
    const pending = this.page.locator('[data-testid="btn-request-pin"]');
    const drawer = this.page.locator('[data-testid="authorize-pin-drawer"]');
    await expect(pending.first()).toBeVisible();
    for (let left = await pending.count(); left > 0; left--) {
      await pending.first().click();
      await expect(drawer).toBeVisible();
      await this.enterPin(pin);
      await this.page.locator('[data-testid="btn-confirm-authorize-pin"]').click();
      await expect(drawer).toBeHidden();
      await expect(pending).toHaveCount(left - 1);
    }
  }

  async registerExpense(desc: string, amount: string): Promise<void> {
    await this.openExpenseRequest();
    await this.inputExpenseDesc.fill(desc);
    await this.inputExpenseAmount.fill(amount);
    await this.page.locator('[data-testid="btn-submit-expense"]').click();
    await expect(this.inputExpenseDesc).not.toBeVisible({ timeout: 10000 });
  }

  async startClosing(): Promise<void> {
    await expect(this.btnCloseShift.or(this.btnContinueClosing)).toBeVisible({ timeout: 10000 });
    if (await this.btnCloseShift.isVisible()) {
      await this.btnCloseShift.click();
    } else {
      await this.btnContinueClosing.click();
    }
    await expect(this.inputActualCash).toBeVisible({ timeout: 10000 });
  }

  /** Cierre a ciegas: contar, confirmar y ver la diferencia. Devuelve el texto del resultado. */
  async closeShift(actualCash: string, notes = 'Cierre E2E'): Promise<string> {
    await this.startClosing();
    await this.inputActualCash.fill(actualCash);
    await this.page.locator('[data-testid="input-closing-notes"]').fill(notes);
    const next = this.page.locator('[data-testid="btn-closing-continue"] button');
    const confirm = this.page.locator('[data-testid="btn-closing-confirm"] button');
    const counterStep = this.page.locator('[data-testid="closing-counter-step"]');
    await next.click();
    await expect(counterStep.or(confirm)).toBeVisible();
    // Con productos vinculados al inventario, el turno también cuenta el mostrador.
    if (await counterStep.isVisible()) {
      const quantities = counterStep.locator('[data-testid^="counter-qty-"]');
      await expect(quantities.first()).toBeVisible();
      for (const quantity of await quantities.all()) {
        await quantity.fill('1');
      }
      await next.click();
    }
    await confirm.click();
    await expect(this.closingResult).toBeVisible({ timeout: 15000 });
    const result = (await this.closingResult.textContent()) ?? '';
    await this.page.locator('[data-testid="btn-closing-finish"] button').click();
    await expect(this.closingResult).toBeHidden();
    return result;
  }

  async filterByCashier(option: 'ALL' | 'MINE'): Promise<void> {
    if (option === 'ALL') {
      await this.filterCashierAll.click();
    } else {
      await this.filterCashierMine.click();
    }
  }

  async filterByPayment(method: string): Promise<void> {
    await this.selectPaymentFilter.selectOption(method);
  }
}
