import { Page, expect } from '@playwright/test';

export class Sprint10Page {
  constructor(private readonly page: Page) {}

  async onboardGymTenantAndOpenShift(
    legalName: string,
    username: string,
    password: string
  ): Promise<void> {
    await this.page.goto('/onboarding');
    await this.page.evaluate(() => localStorage.clear());
    await this.page.goto('/');
    await this.page.waitForURL('**/onboarding', { timeout: 15000 });

    await this.page.locator('[data-testid="legal-name-input"]').fill(legalName);
    await this.page.locator('[data-testid="admin-username-input"]').fill(username);
    await this.page.locator('[data-testid="admin-password-input"]').fill(password);
    await this.page.locator('[data-testid="step1-next-btn"]').click();

    await expect(this.page.locator('[data-testid="confirm-password-input"]')).toBeVisible();
    await this.page.locator('[data-testid="confirm-password-input"]').fill(password);
    await this.page.locator('[data-testid="step1-next-btn"]').click();

    await expect(this.page.locator('[data-testid="vertical-card-GYM"]')).toBeEnabled();
    await this.page.locator('[data-testid="vertical-card-GYM"]').click();
    await this.page.locator('[data-testid="step2-next-btn"]').click();

    await expect(this.page.locator('[data-testid="template-card-GYM_STANDARD"]')).toBeVisible();
    await this.page.locator('[data-testid="template-card-GYM_STANDARD"]').click();
    await this.page.locator('[data-testid="open-summary-btn"]').click();
    await this.page.locator('[data-testid="confirm-onboarding-btn"]').click();

    const continueBtn = this.page.locator('[data-testid="onboarding-continue-pos-btn"]');
    await expect(
      continueBtn.or(this.page.locator('[data-testid="pos-closed-shift-state"]'))
    ).toBeVisible({ timeout: 25000 });
    if (await continueBtn.isVisible().catch(() => false)) {
      await continueBtn.click();
    }
    await this.page.waitForURL('**/pos', { timeout: 15000 });

    const tourSkipBtn = this.page.locator('[data-testid="tour-skip-btn"]');
    if (await tourSkipBtn.isVisible({ timeout: 3000 }).catch(() => false)) {
      await tourSkipBtn.click();
      await expect(tourSkipBtn).toBeHidden();
    }

    const openShiftBtn = this.page.locator('[data-testid="welcome-open-shift-btn"]');
    if (await openShiftBtn.isVisible().catch(() => false)) {
      await openShiftBtn.click();
      await expect(this.page.locator('[data-testid="open-shift-drawer"]')).toBeVisible();
      await this.page.locator('[data-testid="initial-cash-input"]').fill('200.00');
      await this.page.locator('[data-testid="confirm-open-shift-btn"]').click();
      await expect(this.page.locator('[data-testid="open-shift-drawer"]')).toBeHidden({
        timeout: 15000,
      });
    }

    await expect(this.page.locator('[data-testid="catalog-grid-view"]')).toBeVisible({
      timeout: 15000,
    });
  }

  private async addFirstCatalogItem(): Promise<void> {
    const addBtn = this.page.locator('[data-testid^="add-btn-"]').first();
    await expect(addBtn).toBeVisible({ timeout: 10000 });
    await addBtn.click();

    const modifierModal = this.page.locator('[data-testid="modifier-selection-modal"]');
    if (await modifierModal.isVisible({ timeout: 600 }).catch(() => false)) {
      await this.page.locator('[data-testid="confirm-modifiers-btn"]').click();
      await expect(modifierModal).toBeHidden();
    }
  }

  async verifyPosV2FavoritesHeldCartMixedAndInPlaceTicket(
    expectedCompanyName: string
  ): Promise<void> {
    // 1. Vistas Compacto y Lista muestran icono/emoji y favoritos (máx 5)
    await this.page.locator('[data-testid="view-mode-compact-btn"]').click();
    await expect(this.page.locator('[data-testid="catalog-compact-view"]')).toBeVisible();
    await expect(this.page.locator('[data-testid="compact-dish-icon"]').first()).toBeVisible();

    await this.page.locator('[data-testid="view-mode-list-btn"]').click();
    await expect(this.page.locator('[data-testid="catalog-list-view"]')).toBeVisible();
    await expect(this.page.locator('[data-testid="list-dish-icon"]').first()).toBeVisible();

    await this.page.locator('[data-testid="view-mode-grid-btn"]').click();
    await expect(this.page.locator('[data-testid="catalog-grid-view"]')).toBeVisible();

    const favPinBtn = this.page.locator('button[title="Fijar en favoritos"]').first();
    if (await favPinBtn.isVisible().catch(() => false)) {
      await favPinBtn.click();
      await expect(this.page.locator('[data-testid="pos-favorites-bar"]')).toContainText('(1/5)');
    }

    // 2. Carrito En Espera (localStorage) y retoma
    await this.addFirstCatalogItem();
    const parkBtn = this.page.locator('[data-testid="pos-park-cart-btn"]');
    await expect(parkBtn).toBeEnabled();
    await parkBtn.click();

    const heldBtn = this.page.locator('[data-testid="pos-held-carts-btn"]');
    await expect(heldBtn).toContainText('(1)');
    await heldBtn.click();
    await expect(this.page.locator('[data-testid="pos-held-carts-drawer"]')).toBeVisible();
    await this.page.locator('[data-testid="pos-held-resume-btn"]').first().click();
    await expect(this.page.locator('[data-testid="pos-held-carts-drawer"]')).toBeHidden();

    // 3. Pago Mixto con validación en cascada (sin métodos repetidos)
    await this.page.locator('[data-testid="open-checkout-btn"]').click();
    await expect(this.page.locator('[data-testid="pos-payment-panel"]')).toBeVisible();

    const totalText = await this.page.locator('[data-testid="checkout-net-total"]').innerText();
    const match = totalText.replace(',', '.').match(/(\d+(?:\.\d+)?)/);
    const totalAmount = match ? parseFloat(match[1]) : 50;
    const firstPart = Number((totalAmount / 2).toFixed(2));
    const secondPart = Number((totalAmount - firstPart).toFixed(2));

    await this.page.locator('[data-testid="toggle-mixed-payment-btn"]').click();
    await expect(this.page.locator('[data-testid="pos-mixed-payment-panel"]')).toBeVisible();

    const firstSelect = this.page.locator('[data-testid="mixed-method-select-0"]');
    const secondSelect = this.page.locator('[data-testid="mixed-method-select-1"]');
    const firstVal = await firstSelect.inputValue();
    const secondOptions = await secondSelect.locator('option').allInnerTexts();
    const secondOptionValues = await secondSelect
      .locator('option')
      .evaluateAll((opts) => opts.map((o) => (o as HTMLOptionElement).value));
    expect(secondOptions.length).toBeGreaterThan(0);
    expect(secondOptionValues).not.toContain(firstVal);

    await this.page.locator('[data-testid="mixed-amount-input-0"]').fill(String(firstPart));
    await this.page.locator('[data-testid="mixed-amount-input-1"]').fill(String(secondPart));

    const confirmBtn = this.page.locator('[data-testid="confirm-checkout-btn"]');
    await expect(confirmBtn).toBeEnabled();
    await confirmBtn.click();

    // 4. Confirmación In-Situ (TASK-1019) con flip + preview HTML real + carrito en segundo plano + contador impresiones
    await expect(this.page.locator('[data-testid="pos-confirmation-view"]')).toBeVisible({
      timeout: 15000,
    });
    await expect(this.page.locator('[data-testid="ticket-modal"]')).toHaveCount(0);

    const previewIframe = this.page.locator('[data-testid="pos-receipt-preview-iframe"]');
    await expect(previewIframe).toBeVisible();
    const srcdoc = await previewIframe.getAttribute('srcdoc');
    expect(srcdoc || '').toContain(expectedCompanyName);

    // Agregar producto en segundo plano sin cerrar el ticket
    await this.addFirstCatalogItem();
    const closeBtn = this.page.locator('[data-testid="close-ticket-btn"]');
    await expect(closeBtn).toContainText('Nueva Venta (1 en carrito)');

    // Stub de window.print e impresión con registro POST /prints
    await this.page.evaluate(() => {
      window.print = () => undefined;
    });
    const printRespPromise = this.page.waitForResponse(
      (res) => res.url().includes('/api/v1/pos/orders/') && res.url().includes('/prints')
    );
    await this.page
      .locator('[data-testid="pos-confirmation-view"] button:has-text("Imprimir")')
      .first()
      .click();
    const printResp = await printRespPromise;
    expect(printResp.status()).toBe(200);

    await closeBtn.click();
    await expect(this.page.locator('[data-testid="pos-confirmation-view"]')).toBeHidden();
    await expect(this.page.locator('[data-testid="open-checkout-btn"]')).toBeEnabled();
  }

  async verifyCashControlPrintBadgeAndShiftSummary(): Promise<void> {
    await this.page.locator('[data-testid="nav-cash-control"]').click();
    await this.page.waitForURL('**/cash-control', { timeout: 15000 });

    await expect(this.page.locator('[data-testid="cash-order-print-count"]').first()).toContainText('1');

    await this.page.evaluate(() => {
      window.print = () => undefined;
    });
    const summaryBtn = this.page
      .locator('[data-testid="cash-print-shift-summary-btn"] button')
      .or(this.page.locator('[data-testid="cash-print-shift-summary-btn"]'));
    await expect(summaryBtn.first()).toBeVisible();
    await summaryBtn.first().click();
  }

  async verifyPlansInlineServiceAndMemberReceptionFlow(
    planName: string,
    memberName: string,
    ci: string
  ): Promise<void> {
    // 1. Planes con steppers + servicio inline
    await this.page.locator('[data-testid="nav-gym-plans"]').click();
    await this.page.waitForURL('**/subscriptions/plans', { timeout: 15000 });

    await this.page.locator('[data-testid="plans-grid"], [data-testid="new-plan-btn"]').first().waitFor({
      state: 'visible',
      timeout: 15000,
    });
    await this.page.locator('[data-testid="new-plan-btn"] button').or(
      this.page.locator('[data-testid="new-plan-btn"]')
    ).first().click();

    await this.page.locator('[data-testid="plan-name-input"]').fill(planName);
    await this.page.locator('[data-testid="plan-step-1-next"]').click();

    await expect(this.page.locator('[data-testid="plan-duration-input"]')).toBeVisible();
    await this.page.locator('[data-testid="plan-step-2-next"]').click();

    await expect(this.page.locator('[data-testid="plan-rules-actions-row"]')).toBeVisible();
    await this.page.locator('[data-testid="open-inline-service-btn"] button').or(
      this.page.locator('[data-testid="open-inline-service-btn"]')
    ).first().click();
    await expect(this.page.locator('[data-testid="inline-service-form"]')).toBeVisible();
    await this.page.locator('#inline-srv-name').fill(`Servicio ${planName}`);
    await this.page.locator('#inline-srv-price').fill('190');

    await this.page.locator('[data-testid="confirm-inline-service-btn"] button').or(
      this.page.locator('[data-testid="confirm-inline-service-btn"]')
    ).first().click();
    await expect(this.page.locator('[data-testid="inline-service-created-banner"]')).toBeVisible({
      timeout: 15000,
    });

    await this.page.locator('[data-testid="save-plan-btn"] button').or(
      this.page.locator('[data-testid="save-plan-btn"]')
    ).first().click();
    await expect(this.page.locator('[data-testid="plans-grid"]')).toContainText(planName, {
      timeout: 15000,
    });

    // 2. Socios paginado + QR
    await this.page.locator('[data-testid="nav-customers"]').click();
    await this.page.waitForURL('**/customers', { timeout: 15000 });

    await this.page.locator('[data-testid="new-member-btn"] button').or(
      this.page.locator('[data-testid="new-member-btn"]')
    ).first().click();
    await this.page.locator('[data-testid="member-fullname-input"]').fill(memberName);
    await this.page.locator('[data-testid="member-document-input"]').fill(ci);
    await this.page.locator('[data-testid="save-member-btn"] button').or(
      this.page.locator('[data-testid="save-member-btn"]')
    ).first().click();
    await expect(this.page.locator('[data-testid="member-qr-value"]')).toContainText('GYM-QR-', {
      timeout: 15000,
    });

    // 3. Recepción: drawer asignación manual + check-in
    await this.page.locator('[data-testid="nav-gym-reception"]').click();
    await this.page.waitForURL('**/subscriptions/reception', { timeout: 15000 });

    await this.page.locator('[data-testid="open-manual-sub-btn"] button').or(
      this.page.locator('[data-testid="open-manual-sub-btn"]')
    ).first().click();
    await expect(this.page.locator('[data-testid="manual-sub-drawer"]')).toBeVisible();
    await this.page.keyboard.press('Escape');

    await this.page.locator('[data-testid="reception-checkin-input"]').fill(ci);
    await this.page.locator('[data-testid="reception-checkin-btn"] button').or(
      this.page.locator('[data-testid="reception-checkin-btn"]')
    ).first().click();
    await expect(this.page.locator('[data-testid="reception-checkin-result"]')).toBeVisible({
      timeout: 15000,
    });
  }

  async verifyCoachesAndReportsCenter(coachName: string): Promise<void> {
    await this.page.locator('[data-testid="nav-gym-coaches"]').click();
    await this.page.waitForURL('**/coaches', { timeout: 15000 });

    await expect(this.page.locator('[data-testid="coaches-kpis"]')).toBeVisible();
    await this.page.locator('[data-testid="new-coach-btn"] button').or(
      this.page.locator('[data-testid="new-coach-btn"]')
    ).first().click();
    await expect(this.page.locator('[data-testid="coach-drawer"]')).toBeVisible();
    await this.page.locator('#coach-form-name').fill(coachName);
    await this.page.locator('[data-testid="coach-drawer"] button:has-text("Registrar Coach")').click();
    await expect(this.page.locator('[data-testid="coaches-table"]')).toContainText(coachName, {
      timeout: 15000,
    });

    await this.page.locator('[data-testid="nav-reports"]').click();
    await this.page.waitForURL('**/reports', { timeout: 15000 });
    await expect(this.page.locator('app-reports app-interactive-bar-chart svg').first()).toBeVisible({
      timeout: 15000,
    });

    await this.page.locator('[data-testid="reports-tab-coaches"]').click();
    await expect(this.page.locator('[data-testid="reports-print-btn"]')).toBeVisible();
    await this.page.locator('[data-testid="reports-tab-stock"]').click();
    await expect(this.page.locator('#reports-filter-from')).toBeHidden();
    await this.page.locator('[data-testid="reports-tab-inventory-lots"]').click();
    await expect(this.page.locator('[data-testid="reports-lots-expiring-days"]')).toBeVisible();
    await this.page.locator('[data-testid="reports-tab-inventory-movements"]').click();
    await expect(this.page.locator('[data-testid="reports-movements-reason"]')).toBeVisible();
    await this.page.locator('[data-testid="reports-tab-access"]').click();
  }

  async verifyReportingV2TabsAndEditor(expectedCompanyName: string): Promise<void> {
    await this.page.goto('/settings/reporting');
    await expect(this.page.locator('[data-testid="reporting-tab-templates"]')).toBeVisible({
      timeout: 15000,
    });
    await expect(this.page.locator('[data-testid="printer-mode-select"]')).toHaveCount(0);

    // Verificar preview con datos reales de la empresa
    const previewIframe = this.page.locator('[data-testid="reporting-preview-iframe"]');
    await expect(previewIframe).toBeVisible();
    await expect(previewIframe).toHaveAttribute('srcdoc', new RegExp(expectedCompanyName));

    // Cambiar módulos y validar tipos filtrados
    await this.page.locator('[data-testid="reporting-module-FINANCE"]').click();
    await expect(this.page.locator('[data-testid="reporting-type-select"]')).toHaveValue('SHIFT_SUMMARY');

    await this.page.locator('[data-testid="reporting-module-REPORTS"]').click();
    await expect(this.page.locator('[data-testid="reporting-type-select"]')).toHaveValue('ANALYTICS_TABLE');

    await this.page.locator('[data-testid="reporting-module-POS"]').click();

    // Abrir modal Editor Dual (Visual + WYSIWYG + Código)
    await this.page.locator('[data-testid="reporting-new-variant-btn"] button').or(
      this.page.locator('[data-testid="reporting-new-variant-btn"]')
    ).first().click();

    await expect(this.page.locator('[data-testid="editor-mode-visual"]')).toBeVisible();
    await expect(this.page.locator('[data-testid="reporting-editor-preview-iframe"]')).toBeVisible();

    await this.page.locator('[data-testid="editor-mode-wysiwyg"]').click();
    await expect(this.page.locator('[data-testid="reporting-wysiwyg-editor"]')).toBeVisible();

    await this.page.locator('[data-testid="editor-mode-code"]').click();
    await this.page.keyboard.press('Escape');

    // Pestaña Hardware ESC/POS
    await this.page.locator('[data-testid="reporting-tab-hardware"]').click();
    await expect(this.page.locator('[data-testid="printer-mode-select"]')).toBeVisible();
  }
}
