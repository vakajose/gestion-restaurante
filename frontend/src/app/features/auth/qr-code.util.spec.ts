import { describe, expect, it } from 'vitest';
import { buildQrSvgString, generateQrCode } from './qr-code.util';

describe('qr-code.util', () => {
  it('debe generar una matriz QR válida con patrones de búsqueda y temporización ISO/IEC 18004', () => {
    const qr = generateQrCode('https://app.tecton.pos/t/bella-napoli');

    expect(qr.version).toBeGreaterThanOrEqual(2);
    expect(qr.size).toBe(17 + 4 * qr.version);
    expect(qr.totalSize).toBe(qr.size + 8);
    expect(qr.viewBox).toBe(`0 0 ${qr.totalSize} ${qr.totalSize}`);
    expect(qr.pathData.length).toBeGreaterThan(20);

    // Verificar esquina superior izquierda del patrón de búsqueda 7x7 + separador blanco
    expect(qr.modules[0][0]).toBe(true);
    expect(qr.modules[0][6]).toBe(true);
    expect(qr.modules[1][1]).toBe(false);
    expect(qr.modules[3][3]).toBe(true);
    expect(qr.modules[0][7]).toBe(false);
    expect(qr.modules[7][0]).toBe(false);

    // Verificar módulo oscuro fijo en (4*version + 9, 8)
    expect(qr.modules[4 * qr.version + 9][8]).toBe(true);
  });

  it('debe escalar de versión automáticamente para URLs largas y producir SVG válido', () => {
    const longUrl = 'https://restaurante.mi-dominio-empresarial.com/t/pizzeria-artesanal-bella-napoli-central-2026';
    const qr = generateQrCode(longUrl);
    expect(qr.version).toBeGreaterThanOrEqual(4);

    const svg = buildQrSvgString(longUrl);
    expect(svg).toContain('<svg xmlns="http://www.w3.org/2000/svg"');
    expect(svg).toContain(`viewBox="0 0 ${qr.totalSize} ${qr.totalSize}"`);
    expect(svg).toContain('<path d="M');
  });
});
