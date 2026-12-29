import { describe, expect, it } from 'vitest';
import {
  buildTemplateFromVisualConfig,
  getAvailableSectionsForDocument,
  getDefaultVisualConfig,
  parseVisualConfig,
  serializeVisualConfig,
} from './template-visual-builder';

describe('template-visual-builder (Constructor Visual Paramétrico, TASK-1020)', () => {
  it('genera configuración por defecto por tipo de documento y la serializa/parsea idempotentemente', () => {
    const posCfg = getDefaultVisualConfig('POS', 'SALES_RECEIPT', 'DETAILED');
    expect(posCfg.showNit).toBe(true);
    expect(posCfg.sectionOrder).toContain('items');
    expect(posCfg.sectionOrder).toContain('payments');

    const json = serializeVisualConfig(posCfg);
    const parsed = parseVisualConfig(json, 'POS', 'SALES_RECEIPT', 'DETAILED');
    expect(parsed).toEqual(posCfg);
  });

  it('respeta los toggles de visibilidad (NIT, Logo, Pago Mixto, Reimpresión y Pie) al compilar HTML', () => {
    const cfg = getDefaultVisualConfig('POS', 'SALES_RECEIPT', 'DETAILED');
    cfg.title = 'RECIBO OFICIAL GYM';
    cfg.footerMessage = '¡Nos vemos en el próximo entreno!';
    cfg.showNit = false;
    cfg.showLogo = false;
    cfg.showPaymentBreakdown = false;
    cfg.showReprintBadge = false;

    const compiled = buildTemplateFromVisualConfig('POS', 'SALES_RECEIPT', 'ROLL_80MM', 'DETAILED', cfg);

    expect(compiled.htmlTemplate).toContain('RECIBO OFICIAL GYM');
    expect(compiled.htmlTemplate).toContain('¡Nos vemos en el próximo entreno!');
    expect(compiled.htmlTemplate).not.toContain('{{company.nit}}');
    expect(compiled.htmlTemplate).not.toContain('{{company.logoUrl}}');
    expect(compiled.htmlTemplate).not.toContain('{{#each payments}}');
    expect(compiled.htmlTemplate).not.toContain('isReprint');
  });

  it('aplica exactamente el orden personalizado de sectionOrder en el HTML resultante', () => {
    const cfg = getDefaultVisualConfig('POS', 'SALES_RECEIPT', 'DETAILED');
    cfg.sectionOrder = ['header', 'items', 'totals', 'meta', 'payments', 'notes', 'footer'];

    const compiled = buildTemplateFromVisualConfig('POS', 'SALES_RECEIPT', 'ROLL_80MM', 'DETAILED', cfg);
    const itemsPos = compiled.htmlTemplate.indexOf('items-table');
    const metaPos = compiled.htmlTemplate.indexOf('meta-block');

    expect(itemsPos).toBeGreaterThan(-1);
    expect(metaPos).toBeGreaterThan(itemsPos);
  });

  it('compila plantillas productivas válidas para FINANCE/SHIFT_SUMMARY y REPORTS/ANALYTICS_TABLE', () => {
    const shiftCfg = getDefaultVisualConfig('FINANCE', 'SHIFT_SUMMARY', 'DETAILED');
    const shiftTpl = buildTemplateFromVisualConfig('FINANCE', 'SHIFT_SUMMARY', 'LETTER', 'DETAILED', shiftCfg);
    expect(shiftTpl.htmlTemplate).toContain('{{#each salesByMethod}}');
    expect(shiftTpl.htmlTemplate).toContain('{{expectedCashFormatted}}');
    expect(shiftTpl.cssStyles).toContain('size: letter');

    const analyticsCfg = getDefaultVisualConfig('REPORTS', 'ANALYTICS_TABLE', 'DETAILED');
    const analyticsTpl = buildTemplateFromVisualConfig('REPORTS', 'ANALYTICS_TABLE', 'LETTER', 'DETAILED', analyticsCfg);
    expect(analyticsTpl.htmlTemplate).toContain('{{#each columns}}');
    expect(analyticsTpl.htmlTemplate).toContain('{{#each rows}}');
    expect(analyticsTpl.htmlTemplate).toContain('{{#each kpis}}');
  });

  it('permite configurar todos los campos (incluyendo showUnitPrice=false en DETAILED, subtítulo, nota de venta y nota personalizada fija)', () => {
    const sections = getAvailableSectionsForDocument('POS', 'SALES_RECEIPT');
    expect(sections).toContain('notes');
    expect(sections).toContain('customNote');

    const cfg = getDefaultVisualConfig('POS', 'SALES_RECEIPT', 'DETAILED');
    cfg.subtitle = 'Sucursal Gourmet';
    cfg.showLegalName = false;
    cfg.showBranchName = false;
    cfg.showCustomer = false;
    cfg.showModality = false;
    cfg.showUnitPrice = false;
    cfg.showSubtotal = false;
    cfg.showDiscounts = false;
    cfg.showNotes = true;
    cfg.showCustomNote = true;
    cfg.customNote = 'WiFi Clientes: Tecton2026';
    cfg.sectionOrder = ['header', 'items', 'totals', 'notes', 'customNote', 'footer'];

    const compiled = buildTemplateFromVisualConfig('POS', 'SALES_RECEIPT', 'ROLL_80MM', 'DETAILED', cfg);

    expect(compiled.htmlTemplate).toContain('Sucursal Gourmet');
    expect(compiled.htmlTemplate).not.toContain('{{company.legalName}}');
    expect(compiled.htmlTemplate).not.toContain('{{branch.name}}');
    expect(compiled.htmlTemplate).not.toContain('{{customerName}}');
    expect(compiled.htmlTemplate).not.toContain('{{modalityLabel}}');
    expect(compiled.htmlTemplate).not.toContain('{{unitPriceFormatted}}');
    expect(compiled.htmlTemplate).not.toContain('{{subtotalFormatted}}');
    expect(compiled.htmlTemplate).not.toContain('{{#each discounts}}');
    expect(compiled.htmlTemplate).toContain('{{{notes}}}');
    expect(compiled.htmlTemplate).toContain('WiFi Clientes: Tecton2026');
  });
});
