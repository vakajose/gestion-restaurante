import { Page, Locator, expect } from '@playwright/test';

/** Supervisión de Ventas (`/finance`): Jornadas, Turnos, revisión de un turno y Autorizaciones. */
export class FinancePage {
  readonly tabSessions: Locator;
  readonly tabShifts: Locator;
  readonly tabAuthorizations: Locator;
  readonly review: Locator;
  readonly inputConsolidationNotes: Locator;
  readonly btnConsolidate: Locator;
  readonly btnBack: Locator;

  constructor(private readonly page: Page) {
    this.tabSessions = this.page.locator('[data-testid="tab-sessions"]');
    this.tabShifts = this.page.locator('[data-testid="tab-shifts"]');
    this.tabAuthorizations = this.page.locator('[data-testid="tab-authorizations"]');
    this.review = this.page.locator('[data-testid="shift-review"]');
    this.inputConsolidationNotes = this.page.locator('[data-testid="input-consolidation-notes"]');
    this.btnConsolidate = this.page.locator('[data-testid="btn-consolidate-shift"]');
    this.btnBack = this.page.locator('[data-testid="module-context-back-btn"]');
  }

  async goto(): Promise<void> {
    await this.page.goto('/finance');
    await expect(this.page.locator('[data-testid="jornadas-view"]')).toBeVisible({ timeout: 15000 });
  }

  async selectTab(tab: 'sessions' | 'shifts' | 'authorizations'): Promise<void> {
    await { sessions: this.tabSessions, shifts: this.tabShifts, authorizations: this.tabAuthorizations }[tab].click();
  }

  /** Aprueba la solicitud cuyo motivo contiene el texto. */
  async approveAuthorization(text: string): Promise<void> {
    await this.selectTab('authorizations');
    const request = this.page.locator('[data-testid="authorization-item"]').filter({ hasText: text });
    await request.locator('[data-testid="btn-approve-auth"]').click();
    await expect(request.getByText('Aprobada')).toBeVisible({ timeout: 10000 });
  }

  /** Abre el primer turno en revisión y lo consolida con la nota. */
  async consolidateShift(notes = 'Consolidación certificada E2E'): Promise<void> {
    await this.selectTab('shifts');
    await this.page.locator('[data-testid="btn-review-shift"]').first().click();
    await expect(this.review.locator('[data-testid="review-cash-card"]')).toBeVisible({ timeout: 10000 });
    await this.inputConsolidationNotes.fill(notes);
    await this.btnConsolidate.click();
    await expect(this.page.locator('[data-testid="review-feedback"]')).toContainText('Turno consolidado', {
      timeout: 10000,
    });
  }
}
