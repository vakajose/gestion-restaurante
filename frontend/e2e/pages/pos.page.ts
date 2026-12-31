import { Page, Locator, expect } from '@playwright/test';

export class PosPage {
  readonly closedShiftState: Locator;
  readonly welcomeOpenShiftBtn: Locator;
  readonly openShiftDrawer: Locator;
  readonly initialCashInput: Locator;
  readonly confirmOpenShiftBtn: Locator;
  readonly openCheckoutBtn: Locator;
  readonly checkoutModal: Locator;
  readonly confirmCheckoutBtn: Locator;
  readonly ticketModal: Locator;
  readonly closeTicketBtn: Locator;
  readonly ticketPreview: Locator;
  readonly orderTypeDineIn: Locator;
  readonly orderTypeTakeout: Locator;
  readonly orderTypeDelivery: Locator;
  readonly inputCustomerName: Locator;
  readonly inputDeliveryAddress: Locator;
  readonly cart: Locator;

  constructor(private readonly page: Page) {
    this.closedShiftState = this.page.locator('[data-testid="pos-closed-shift-state"]');
    this.welcomeOpenShiftBtn = this.page.locator('[data-testid="welcome-open-shift-btn"]');
    this.openShiftDrawer = this.page.locator('[data-testid="open-shift-drawer"]');
    this.initialCashInput = this.page.locator('[data-testid="initial-cash-input"]');
    this.confirmOpenShiftBtn = this.page.locator('[data-testid="confirm-open-shift-btn"]');
    this.openCheckoutBtn = this.page.locator('[data-testid="open-checkout-btn"]');
    this.checkoutModal = this.page.locator('[data-testid="pos-payment-panel"]');
    this.confirmCheckoutBtn = this.page.locator('[data-testid="confirm-checkout-btn"]');
    this.ticketModal = this.page.locator('[data-testid="pos-confirmation-view"], [data-testid="ticket-modal"]').first();
    this.closeTicketBtn = this.page.locator('[data-testid="close-ticket-btn"]');
    this.ticketPreview = this.page.frameLocator('[data-testid="pos-receipt-preview-iframe"]').locator('body');
    this.orderTypeDineIn = this.page.locator('[data-testid="order-type-dine-in"]');
    this.orderTypeTakeout = this.page.locator('[data-testid="order-type-takeout"]');
    this.orderTypeDelivery = this.page.locator('[data-testid="order-type-delivery"]');
    this.inputCustomerName = this.page.locator('[data-testid="input-customer-name"]');
    this.inputDeliveryAddress = this.page.locator('[data-testid="input-delivery-address"]');
    this.cart = this.page.locator('[data-testid="pos-cart"]');
  }

  async goto(): Promise<void> {
    await this.page.goto('/pos');
    await expect(
      this.page.locator('[data-testid="catalog-grid-view"], [data-testid="pos-closed-shift-state"]').first()
    ).toBeVisible({ timeout: 15000 });
  }

  async ensureShiftOpen(initialCash = '200.00'): Promise<void> {
    await this.goto();
    if (await this.closedShiftState.isVisible()) {
      await this.openShift(initialCash);
    }
    await expect(this.page.locator('[data-testid="catalog-grid-view"]')).toBeVisible({ timeout: 15000 });
  }

  async assertClosedShiftState(): Promise<void> {
    await expect(this.closedShiftState).toBeVisible();
    await expect(this.welcomeOpenShiftBtn).toBeVisible();
  }

  async openShift(initialCash = '200.00'): Promise<void> {
    if (await this.welcomeOpenShiftBtn.isVisible()) {
      await this.welcomeOpenShiftBtn.click();
    } else {
      const topBtn = this.page.locator('[data-testid="open-shift-cta-btn"]');
      if (await topBtn.isVisible()) {
        await topBtn.click();
      }
    }
    await expect(this.openShiftDrawer).toBeVisible();
    await this.initialCashInput.fill(initialCash);

    await this.confirmOpenShiftBtn.click();
    await expect(this.openShiftDrawer).not.toBeVisible({ timeout: 10000 });
  }

  async addDishByCode(code: string): Promise<void> {
    // Check if modifiers modal is triggered or simple add
    const addBtn = this.page.locator(`[data-testid="add-btn-${code}"]`);
    await expect(addBtn).toBeVisible({ timeout: 10000 });
    await addBtn.click();

    const modifierModal = this.page.locator('[data-testid="modifier-selection-modal"]');
    if (await modifierModal.isVisible({ timeout: 1000 }).catch(() => false)) {
      await this.page.locator('[data-testid="confirm-modifiers-btn"]').click();
      await expect(modifierModal).not.toBeVisible();
    }
  }

  async addDishWithExtra(code: string, extraName: string): Promise<void> {
    await this.page.locator(`[data-testid="add-btn-${code}"]`).click();
    const modal = this.page.locator('[data-testid="modifier-selection-modal"]');
    await expect(modal).toBeVisible();
    await modal.getByText(extraName).click();
    await this.page.locator('[data-testid="confirm-modifiers-btn"]').click();
    await expect(modal).toBeHidden();
  }

  async openCheckout(): Promise<void> {
    await expect(this.openCheckoutBtn).toBeVisible();
    await expect(this.openCheckoutBtn).toBeEnabled();
    await this.openCheckoutBtn.click();
    await expect(this.checkoutModal).toBeVisible();
  }

  async checkoutExactCash(options?: { orderType?: 'DINE_IN' | 'TAKEOUT' | 'DELIVERY'; customerName?: string; deliveryAddress?: string }): Promise<void> {
    if (options?.orderType === 'TAKEOUT') {
      await this.orderTypeTakeout.click();
    } else if (options?.orderType === 'DELIVERY') {
      await this.orderTypeDelivery.click();
    } else if (options?.orderType === 'DINE_IN') {
      await this.orderTypeDineIn.click();
    }

    if (options?.customerName) {
      await this.inputCustomerName.fill(options.customerName);
    }

    if (options?.deliveryAddress) {
      await this.inputDeliveryAddress.fill(options.deliveryAddress);
    }

    // Click exact amount button
    const exactBtn = this.page.locator('button:has-text("Exacto"), [data-testid="btn-exact-cash"]');
    await expect(exactBtn).toBeVisible({ timeout: 10000 });
    await exactBtn.click();

    // Confirm checkout button
    const confirmBtn = this.page.locator('button:has-text("Confirmar y Emitir Ticket"), [data-testid="confirm-checkout-btn"]');
    await expect(confirmBtn).toBeVisible({ timeout: 10000 });
    await confirmBtn.click();

    // Verify ticket
    await expect(this.ticketModal).toBeVisible({ timeout: 10000 });
  }

  async closeTicket(): Promise<void> {
    const btn = this.page.locator('button:has-text("Nueva Venta"), [data-testid="close-ticket-btn"]');
    await expect(btn).toBeVisible({ timeout: 10000 });
    await btn.click();
    await expect(this.ticketModal).not.toBeVisible();
  }
}
