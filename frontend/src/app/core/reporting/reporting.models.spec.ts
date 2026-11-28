import { describe, expect, it } from 'vitest';
import {
  ReportTemplate,
  formatCompactReceiptTemplateLabel,
  formatPaperFormatShortLabel,
} from './reporting.models';

function buildTemplate(overrides: Partial<ReportTemplate>): ReportTemplate {
  return {
    id: 'tpl-default',
    code: 'POS_DEFAULT',
    name: 'Ticket POS',
    moduleCode: 'POS',
    reportType: 'SALES_RECEIPT',
    paperFormat: 'ROLL_80MM',
    stylePreset: 'MINIMALIST',
    htmlTemplate: '<div></div>',
    cssStyles: '',
    isSystemPreset: true,
    isActive: true,
    ...overrides,
  };
}

describe('reporting.models helpers (BUG-901)', () => {
  it('mapea cada PaperFormat a una etiqueta corta en mm / Carta', () => {
    expect(formatPaperFormatShortLabel('ROLL_58MM')).toBe('58mm');
    expect(formatPaperFormatShortLabel('ROLL_80MM')).toBe('80mm');
    expect(formatPaperFormatShortLabel('LETTER')).toBe('Carta');
  });

  it('muestra solo el dato de mm / Carta cuando no hay colisión de formato', () => {
    const t58 = buildTemplate({ id: '1', name: 'Ticket POS 58mm Ultra Compacto', paperFormat: 'ROLL_58MM' });
    const t80 = buildTemplate({ id: '2', name: 'Ticket POS 80mm Compacto (Ahorrador)', paperFormat: 'ROLL_80MM' });
    const tLetter = buildTemplate({ id: '3', name: 'POS_RECEIPT_LETTER', paperFormat: 'LETTER', stylePreset: 'DETAILED' });
    const list = [t58, t80, tLetter];

    expect(formatCompactReceiptTemplateLabel(t58, list)).toBe('58mm');
    expect(formatCompactReceiptTemplateLabel(t80, list)).toBe('80mm');
    expect(formatCompactReceiptTemplateLabel(tLetter, list)).toBe('Carta');
  });

  it('desambigua plantillas con el mismo ancho en mm usando estilo corto o índice', () => {
    const t58 = buildTemplate({ id: '1', name: 'Ticket POS 58mm Ultra Compacto', paperFormat: 'ROLL_58MM', stylePreset: 'MINIMALIST' });
    const t80Min = buildTemplate({ id: '2', name: 'Ticket POS 80mm Compacto (Ahorrador)', paperFormat: 'ROLL_80MM', stylePreset: 'MINIMALIST' });
    const t80Det = buildTemplate({ id: '3', name: 'Ticket POS 80mm Detallado (Completo)', paperFormat: 'ROLL_80MM', stylePreset: 'DETAILED' });
    const tLetter = buildTemplate({ id: '4', name: 'Comprobante Carta', paperFormat: 'LETTER', stylePreset: 'DETAILED' });
    const presets = [t58, t80Min, t80Det, tLetter];

    expect(formatCompactReceiptTemplateLabel(t58, presets)).toBe('58mm');
    expect(formatCompactReceiptTemplateLabel(t80Min, presets)).toBe('80mm Comp.');
    expect(formatCompactReceiptTemplateLabel(t80Det, presets)).toBe('80mm Det.');
    expect(formatCompactReceiptTemplateLabel(tLetter, presets)).toBe('Carta');

    const samePresetA = buildTemplate({ id: 'a', name: '80mm A', paperFormat: 'ROLL_80MM', stylePreset: 'MINIMALIST' });
    const samePresetB = buildTemplate({ id: 'b', name: '80mm B', paperFormat: 'ROLL_80MM', stylePreset: 'MINIMALIST' });
    expect(formatCompactReceiptTemplateLabel(samePresetA, [samePresetA, samePresetB])).toBe('80mm Comp. #1');
    expect(formatCompactReceiptTemplateLabel(samePresetB, [samePresetA, samePresetB])).toBe('80mm Comp. #2');
  });
});
