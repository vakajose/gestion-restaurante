#!/usr/bin/env node
/**
 * Generador genérico de assets de marca (favicons, iconos PWA y logo WebP)
 * usando Chromium vía Playwright ya instalado en `frontend/node_modules`.
 *
 * Uso:
 *   node scripts/generate-brand-assets.mjs <ruta-imagen-fuente> [dir-salida...]
 *
 * Ejemplo:
 *   node scripts/generate-brand-assets.mjs tmp/icons/tecton_icon_3.png
 *   node scripts/generate-brand-assets.mjs tmp/icons/nuevo_logo.png frontend/public backoffice-frontend/public
 */
import fs from 'node:fs';
import path from 'node:path';
import { createRequire } from 'node:module';

const repoRoot = path.resolve(import.meta.dirname, '..');
const sourceArg = process.argv[2] ?? 'tmp/icons/tecton_icon_3.png';
const sourcePath = path.resolve(repoRoot, sourceArg);

const outputDirs = process.argv.slice(3).length > 0
  ? process.argv.slice(3).map((d) => path.resolve(repoRoot, d))
  : [
      path.join(repoRoot, 'frontend', 'public'),
      path.join(repoRoot, 'backoffice-frontend', 'public'),
    ];

if (!fs.existsSync(sourcePath)) {
  console.error(`Error: no existe el archivo fuente: ${sourcePath}`);
  process.exit(1);
}

const requireFromFrontend = createRequire(path.join(repoRoot, 'frontend', 'package.json'));
const { chromium } = requireFromFrontend('playwright');

function mimeTypeFor(filePath) {
  const ext = path.extname(filePath).toLowerCase();
  if (ext === '.svg') return 'image/svg+xml';
  if (ext === '.webp') return 'image/webp';
  if (ext === '.jpg' || ext === '.jpeg') return 'image/jpeg';
  return 'image/png';
}

/**
 * Construye un archivo ICO válido con imágenes PNG embebidas (16/32/48 px).
 */
function buildIcoFromPngs(entries) {
  const headerSize = 6;
  const dirEntrySize = 16;
  let offset = headerSize + dirEntrySize * entries.length;

  const header = Buffer.alloc(headerSize);
  header.writeUInt16LE(0, 0); // reserved
  header.writeUInt16LE(1, 2); // type: ICO
  header.writeUInt16LE(entries.length, 4);

  const dirBuffers = [];
  const dataBuffers = [];

  for (const { size, buffer } of entries) {
    const dir = Buffer.alloc(dirEntrySize);
    dir.writeUInt8(size >= 256 ? 0 : size, 0);
    dir.writeUInt8(size >= 256 ? 0 : size, 1);
    dir.writeUInt8(0, 2); // palette
    dir.writeUInt8(0, 3); // reserved
    dir.writeUInt16LE(1, 4); // color planes
    dir.writeUInt16LE(32, 6); // bpp
    dir.writeUInt32LE(buffer.length, 8);
    dir.writeUInt32LE(offset, 12);
    offset += buffer.length;
    dirBuffers.push(dir);
    dataBuffers.push(buffer);
  }

  return Buffer.concat([header, ...dirBuffers, ...dataBuffers]);
}

function dataUrlToBuffer(dataUrl) {
  const base64 = dataUrl.split(',')[1];
  return Buffer.from(base64, 'base64');
}

async function main() {
  const raw = fs.readFileSync(sourcePath);
  const dataUrl = `data:${mimeTypeFor(sourcePath)};base64,${raw.toString('base64')}`;

  const browser = await chromium.launch({ headless: true });
  try {
    const page = await browser.newPage();
    const generated = await page.evaluate(async (src) => {
      const img = new Image();
      img.src = src;
      await img.decode();

      function render(size, mime, quality) {
        const canvas = document.createElement('canvas');
        canvas.width = size;
        canvas.height = size;
        const ctx = canvas.getContext('2d');
        ctx.clearRect(0, 0, size, size);
        ctx.imageSmoothingEnabled = true;
        ctx.imageSmoothingQuality = 'high';

        // Recorte cuadrado centrado (cover) o ajuste proporcional (contain) para no deformar
        const scale = Math.min(size / img.naturalWidth, size / img.naturalHeight);
        const w = Math.round(img.naturalWidth * scale);
        const h = Math.round(img.naturalHeight * scale);
        const x = Math.round((size - w) / 2);
        const y = Math.round((size - h) / 2);
        ctx.drawImage(img, x, y, w, h);

        return canvas.toDataURL(mime, quality);
      }

      return {
        naturalWidth: img.naturalWidth,
        naturalHeight: img.naturalHeight,
        png512: render(512, 'image/png'),
        png192: render(192, 'image/png'),
        apple180: render(180, 'image/png'),
        webp256: render(256, 'image/webp', 0.86),
        ico48: render(48, 'image/png'),
        ico32: render(32, 'image/png'),
        ico16: render(16, 'image/png'),
      };
    }, dataUrl);

    const files = new Map([
      ['icon-512.png', dataUrlToBuffer(generated.png512)],
      ['icon-192.png', dataUrlToBuffer(generated.png192)],
      ['apple-touch-icon.png', dataUrlToBuffer(generated.apple180)],
      ['tecton-logo.webp', dataUrlToBuffer(generated.webp256)],
      [
        'favicon.ico',
        buildIcoFromPngs([
          { size: 16, buffer: dataUrlToBuffer(generated.ico16) },
          { size: 32, buffer: dataUrlToBuffer(generated.ico32) },
          { size: 48, buffer: dataUrlToBuffer(generated.ico48) },
        ]),
      ],
    ]);

    console.log(
      `Fuente: ${path.relative(repoRoot, sourcePath)} (${generated.naturalWidth}x${generated.naturalHeight}, ${(raw.length / 1024).toFixed(1)} KB)`
    );

    for (const dir of outputDirs) {
      fs.mkdirSync(dir, { recursive: true });
      for (const [name, buf] of files.entries()) {
        const dest = path.join(dir, name);
        fs.writeFileSync(dest, buf);
        console.log(`  ✓ ${path.relative(repoRoot, dest)} (${(buf.length / 1024).toFixed(1)} KB)`);
      }
    }
  } finally {
    await browser.close();
  }
}

main().catch((err) => {
  console.error(err);
  process.exit(1);
});
