import { test, expect, Page } from '@playwright/test';
import { Sprint10Page } from './pages/sprint10.page';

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

test.describe('Sprint 10 Live E2E Suite (POM, TASK-1001..TASK-1020)', () => {
  test('1. [S10-POS+CASH] Onboarding GYM, vistas/favoritos POS, En Espera, Pago Mixto, Ticket In-Situ 3D, contador 🖨️ y Resumen Caja', async ({
    page,
  }) => {
    await page.setViewportSize({ width: 1366, height: 860 });
    const guard = attachStabilityListeners(page);
    const suffix = Date.now().toString(36);
    const companyName = `Gym E2E ${suffix}`;

    const s10 = new Sprint10Page(page);
    await s10.onboardGymTenantAndOpenShift(companyName, `owner_s10_${suffix}`, 'GymPass123!');
    await s10.verifyPosV2FavoritesHeldCartMixedAndInPlaceTicket(companyName);
    await s10.verifyCashControlPrintBadgeAndShiftSummary();

    expect(guard.pageErrors).toEqual([]);
    expect(guard.serverErrors).toEqual([]);
  });

  test('2. [S10-GYM+COACHES+REPORTS+REPORTING] Planes+Servicio inline, Socios/Recepción, Coaches, /reports y /settings/reporting v2', async ({
    page,
  }) => {
    await page.setViewportSize({ width: 1366, height: 860 });
    const guard = attachStabilityListeners(page);
    const suffix = Date.now().toString(36);
    const companyName = `Club S10 ${suffix}`;

    const s10 = new Sprint10Page(page);
    await s10.onboardGymTenantAndOpenShift(companyName, `adm_s10_${suffix}`, 'GymPass123!');
    await s10.verifyPlansInlineServiceAndMemberReceptionFlow(
      `Plan Elite ${suffix}`,
      `Mateo E2E ${suffix}`,
      `91${suffix.slice(-5)}`
    );
    await s10.verifyCoachesAndReportsCenter(`Coach Valeria ${suffix}`);
    await s10.verifyReportingV2TabsAndEditor(companyName);

    expect(guard.pageErrors).toEqual([]);
    expect(guard.serverErrors).toEqual([]);
  });
});
