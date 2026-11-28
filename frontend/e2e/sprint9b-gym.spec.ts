import { test } from '@playwright/test';
import { GymPage } from './pages/gym.page';

test.describe('Sprint 9B — Vertical Gimnasio E2E (POM)', () => {
  test('Onboardings GYM_STANDARD, alta socio con QR, check-in y kiosco fullscreen con logout', async ({ page }) => {
    const suffix = Date.now().toString(36);
    const gymPage = new GymPage(page);

    await gymPage.onboardGymTenant(`Club Vital ${suffix}`, `owner_${suffix}`, 'GymPass123!');
    await gymPage.createMember(`Lucia Fernandez ${suffix}`, `88${suffix.slice(-5)}`);
    await gymPage.verifyReceptionAndKiosk(`88${suffix.slice(-5)}`);
  });
});
