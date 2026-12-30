import fs from 'node:fs/promises';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { chromium } from '@playwright/test';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const OUT_DIR = path.resolve(__dirname, '../public/assets/wiki/screenshots');

const BASE_URL = process.env.WIKI_CAPTURE_BASE_URL || 'http://app.localhost';
const TENANT_SLUG = process.env.WIKI_CAPTURE_TENANT || 'powerfit-demo';
const LOGIN = process.env.WIKI_CAPTURE_LOGIN || 'admin_powerfit';
const PASSWORD = process.env.WIKI_CAPTURE_PASSWORD || 'admin123';

const CAPTURES = [
  { name: 'pos_cobro.webp', route: '/pos' },
  { name: 'control_caja.webp', route: '/cash-control' },
  { name: 'catalogo_listas.webp', route: '/catalog' },
  { name: 'inventario_lotes.webp', route: '/inventory' },
  { name: 'gym_planes.webp', route: '/subscriptions/plans' },
  { name: 'gym_socios_qr.webp', route: '/customers' },
  { name: 'gym_recepcion.webp', route: '/subscriptions/reception' },
  { name: 'horarios_turnos.webp', route: '/scheduling' },
  { name: 'personal_pagos.webp', route: '/staff' },
];

async function pngBufferToWebp(page, pngBuffer, quality = 0.8) {
  const b64 = pngBuffer.toString('base64');
  const webpDataUrl = await page.evaluate(
    async ({ base64, q }) => {
      const img = new Image();
      img.src = `data:image/png;base64,${base64}`;
      await img.decode();
      const canvas = document.createElement('canvas');
      canvas.width = img.naturalWidth;
      canvas.height = img.naturalHeight;
      const ctx = canvas.getContext('2d');
      ctx.drawImage(img, 0, 0);
      return canvas.toDataURL('image/webp', q);
    },
    { base64: b64, q: quality }
  );
  const commaIdx = webpDataUrl.indexOf(',');
  return Buffer.from(webpDataUrl.slice(commaIdx + 1), 'base64');
}

async function run() {
  await fs.mkdir(OUT_DIR, { recursive: true });
  const browser = await chromium.launch({ headless: true });

  try {
    const context = await browser.newContext({
      viewport: { width: 1280, height: 800 },
      deviceScaleFactor: 1,
    });
    const page = await context.newPage();
    page.setDefaultTimeout(20000);

    // 1. Autenticación real via API para inyectar sesión limpia y ocultar Checklist de Primer Día
    console.log(`==> Autenticando en ${BASE_URL}/t/${TENANT_SLUG} como ${LOGIN}...`);
    await page.goto(`${BASE_URL}/t/${TENANT_SLUG}`, { waitUntil: 'networkidle' });
    const loginRes = await page.evaluate(
      async ({ slug, login, password }) => {
        const res = await fetch('/api/v1/auth/login', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ tenantSlug: slug, login, password }),
        });
        if (!res.ok) {
          throw new Error(`Login falló: HTTP ${res.status} ${await res.text()}`);
        }
        return res.json();
      },
      { slug: TENANT_SLUG, login: LOGIN, password: PASSWORD }
    );

    // Persistir sesión y cerrar Checklist de Primer Día para capturas limpias
    await page.evaluate((payload) => {
      localStorage.setItem('onboarding_tour_completed', 'true');
      localStorage.setItem('tecton_bound_tenant', JSON.stringify({ slug: 'powerfit-demo', commercialName: 'PowerFit Gym Demo' }));
      if (payload?.accessToken) {
        localStorage.setItem('access_token', payload.accessToken);
      }
      if (payload?.refreshToken) {
        localStorage.setItem('refresh_token', payload.refreshToken);
      }
      if (payload?.user) {
        localStorage.setItem('current_user', JSON.stringify(payload.user));
      }
    }, loginRes);

    // Intentar login también por formulario si el token key en storage difiere
    await page.goto(`${BASE_URL}/apps`, { waitUntil: 'networkidle' });
    if (page.url().includes('login') || page.url().includes('/t/')) {
      console.log('==> Usando formulario de login visible...');
      await page.goto(`${BASE_URL}/t/${TENANT_SLUG}`, { waitUntil: 'networkidle' });
      const userInput = page.locator('input[name="login"], input[formcontrolname="login"], input[type="text"]').first();
      const passInput = page.locator('input[type="password"]').first();
      await userInput.fill(LOGIN);
      await passInput.fill(PASSWORD);
      await page.locator('button[type="submit"]').first().click();
      await page.waitForURL((u) => !u.pathname.includes('login') && !u.pathname.startsWith('/t/'), { timeout: 15000 });
      await page.evaluate(() => localStorage.setItem('onboarding_tour_completed', 'true'));
    }

    // 2. Recorrer pantallas reales, capturar PNG y convertir a WebP optimizado
    const converterPage = await context.newPage();
    await converterPage.setContent('<html><body></body></html>');

    for (const shot of CAPTURES) {
      console.log(`==> Capturando ${shot.route} -> ${shot.name}`);
      await page.goto(`${BASE_URL}${shot.route}`, { waitUntil: 'networkidle' });
      await page.evaluate(() => document.fonts?.ready);
      // Limpiar toasts residuales antes de capturar
      await page.evaluate(() => {
        document.querySelectorAll('app-toast-portal').forEach((el) => {
          el.querySelectorAll('button').forEach((b) => b.click());
        });
      });
      // Desactivar animaciones para nitidez determinística
      await page.addStyleTag({
        content: '*, *::before, *::after { transition-duration: 0s !important; animation-duration: 0s !important; }',
      });
      await page.evaluate(() => new Promise((r) => requestAnimationFrame(() => requestAnimationFrame(r))));

      const pngBuf = await page.screenshot({ type: 'png', fullPage: false });
      const webpBuf = await pngBufferToWebp(converterPage, pngBuf, 0.78);
      const outPath = path.join(OUT_DIR, shot.name);
      await fs.writeFile(outPath, webpBuf);
      console.log(`    OK ${(webpBuf.length / 1024).toFixed(1)} KB`);
    }

    await converterPage.close();
  } finally {
    await browser.close();
  }
}

run().catch((err) => {
  console.error('Error capturando media de Wiki:', err);
  process.exit(1);
});
