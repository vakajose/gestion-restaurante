import { PaperFormat, StylePreset } from './reporting.models';

export type TemplateSectionKey =
  | 'header'
  | 'meta'
  | 'kpis'
  | 'items'
  | 'totals'
  | 'payments'
  | 'notes'
  | 'customNote'
  | 'signatures'
  | 'footer';

export interface VisualTemplateConfig {
  title: string;
  subtitle: string;
  footerMessage: string;
  customNote: string;
  fontScale: 'compact' | 'normal' | 'large';
  accentColor: string;
  showLogo: boolean;
  showLegalName: boolean;
  showNit: boolean;
  showBranchName: boolean;
  showBranchAddress: boolean;
  showBranchPhone: boolean;
  showCashier: boolean;
  showModality: boolean;
  showCustomer: boolean;
  showUnitPrice: boolean;
  showSubtotal: boolean;
  showDiscounts: boolean;
  showPaymentBreakdown: boolean;
  showChangeAmount: boolean;
  showNotes: boolean;
  showCustomNote: boolean;
  showReprintBadge: boolean;
  showKpis: boolean;
  showSignatures: boolean;
  sectionOrder: TemplateSectionKey[];
}

export const TEMPLATE_SECTION_LABELS: Record<TemplateSectionKey, string> = {
  header: 'Cabecera / Empresa y Marca',
  meta: 'Datos del Documento / Cliente',
  kpis: 'Tarjetas Resumen (KPIs)',
  items: 'Detalle de Ítems / Tabla Principal',
  totals: 'Subtotales, Descuentos y Total',
  payments: 'Desglose de Pagos y Vuelto',
  notes: 'Nota de la Venta (Observación)',
  customNote: 'Nota Personalizada Fija',
  signatures: 'Bloque de Firmas',
  footer: 'Pie de Página / Mensaje Legal',
};

export function getAvailableSectionsForDocument(
  moduleCode: string,
  reportType: string
): TemplateSectionKey[] {
  const mod = moduleCode.toUpperCase();
  const rep = reportType.toUpperCase();
  if (mod === 'FINANCE' || rep === 'SHIFT_SUMMARY') {
    return ['header', 'meta', 'payments', 'totals', 'notes', 'customNote', 'signatures', 'footer'];
  }
  if (mod === 'REPORTS' || rep === 'ANALYTICS_TABLE') {
    return ['header', 'kpis', 'items', 'customNote', 'footer'];
  }
  return ['header', 'meta', 'items', 'totals', 'payments', 'notes', 'customNote', 'footer'];
}

export function getDefaultVisualConfig(
  moduleCode: string,
  reportType: string,
  stylePreset: StylePreset = 'DETAILED'
): VisualTemplateConfig {
  const mod = moduleCode.toUpperCase();
  const rep = reportType.toUpperCase();

  if (mod === 'FINANCE' || rep === 'SHIFT_SUMMARY') {
    return {
      title: 'ACTA DE ARQUEO Y CIERRE DE TURNO',
      subtitle: '',
      footerMessage: 'Comprobante interno de control financiero.',
      customNote: '',
      fontScale: 'normal',
      accentColor: '#0f766e',
      showLogo: stylePreset === 'DETAILED',
      showLegalName: true,
      showNit: true,
      showBranchName: true,
      showBranchAddress: stylePreset === 'DETAILED',
      showBranchPhone: stylePreset === 'DETAILED',
      showCashier: true,
      showModality: false,
      showCustomer: false,
      showUnitPrice: false,
      showSubtotal: false,
      showDiscounts: false,
      showPaymentBreakdown: true,
      showChangeAmount: false,
      showNotes: true,
      showCustomNote: false,
      showReprintBadge: false,
      showKpis: false,
      showSignatures: true,
      sectionOrder: ['header', 'meta', 'payments', 'totals', 'notes', 'signatures', 'footer'],
    };
  }

  if (mod === 'REPORTS' || rep === 'ANALYTICS_TABLE') {
    return {
      title: 'REPORTE DE CONSULTA',
      subtitle: '',
      footerMessage: 'Reporte emitido desde el Centro de Reportería.',
      customNote: '',
      fontScale: 'normal',
      accentColor: '#2563eb',
      showLogo: true,
      showLegalName: true,
      showNit: true,
      showBranchName: true,
      showBranchAddress: false,
      showBranchPhone: true,
      showCashier: false,
      showModality: false,
      showCustomer: false,
      showUnitPrice: false,
      showSubtotal: false,
      showDiscounts: false,
      showPaymentBreakdown: false,
      showChangeAmount: false,
      showNotes: false,
      showCustomNote: false,
      showReprintBadge: false,
      showKpis: true,
      showSignatures: false,
      sectionOrder: ['header', 'kpis', 'items', 'footer'],
    };
  }

  const isDetailed = stylePreset === 'DETAILED';
  return {
    title: 'COMPROBANTE DE VENTA',
    subtitle: '',
    footerMessage: isDetailed
      ? 'Documento interno de control. ¡Gracias por su preferencia!'
      : '¡Gracias por su compra!',
    customNote: '',
    fontScale: isDetailed ? 'normal' : 'compact',
    accentColor: '#1e3a8a',
    showLogo: true,
    showLegalName: true,
    showNit: true,
    showBranchName: true,
    showBranchAddress: isDetailed,
    showBranchPhone: true,
    showCashier: isDetailed,
    showModality: isDetailed,
    showCustomer: true,
    showUnitPrice: isDetailed,
    showSubtotal: true,
    showDiscounts: true,
    showPaymentBreakdown: true,
    showChangeAmount: true,
    showNotes: isDetailed,
    showCustomNote: false,
    showReprintBadge: true,
    showKpis: false,
    showSignatures: false,
    sectionOrder: isDetailed
      ? ['header', 'meta', 'items', 'totals', 'payments', 'notes', 'footer']
      : ['header', 'meta', 'items', 'totals', 'payments', 'footer'],
  };
}

export function serializeVisualConfig(config: VisualTemplateConfig): string {
  return JSON.stringify(config);
}

export function parseVisualConfig(
  raw: string | null | undefined,
  moduleCode: string,
  reportType: string,
  stylePreset: StylePreset = 'DETAILED'
): VisualTemplateConfig {
  const base = getDefaultVisualConfig(moduleCode, reportType, stylePreset);
  if (!raw || !raw.trim()) {
    return base;
  }
  try {
    const parsed = JSON.parse(raw) as Partial<VisualTemplateConfig>;
    return {
      ...base,
      ...parsed,
      sectionOrder:
        Array.isArray(parsed.sectionOrder) && parsed.sectionOrder.length > 0
          ? (parsed.sectionOrder.filter((s): s is TemplateSectionKey => s in TEMPLATE_SECTION_LABELS))
          : base.sectionOrder,
    };
  } catch {
    return base;
  }
}

function escapeLiteral(val: string): string {
  return (val || '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;');
}

function getFontSizePx(paperFormat: PaperFormat, fontScale: VisualTemplateConfig['fontScale']): number {
  const base = paperFormat === 'ROLL_58MM' ? 10 : paperFormat === 'ROLL_80MM' ? 11 : 12;
  if (fontScale === 'compact') return Math.max(9, base - 1);
  if (fontScale === 'large') return base + 1;
  return base;
}

export function buildTemplateFromVisualConfig(
  moduleCode: string,
  reportType: string,
  paperFormat: PaperFormat,
  stylePreset: StylePreset,
  config: VisualTemplateConfig
): { htmlTemplate: string; cssStyles: string } {
  const mod = moduleCode.toUpperCase();
  const rep = reportType.toUpperCase();
  const fontSize = getFontSizePx(paperFormat, config.fontScale);
  const accent = /^#[0-9a-fA-F]{3,6}$/.test(config.accentColor) ? config.accentColor : '#1e3a8a';

  if (mod === 'FINANCE' || rep === 'SHIFT_SUMMARY') {
    return buildShiftSummaryTemplate(paperFormat, config, fontSize, accent);
  }
  if (mod === 'REPORTS' || rep === 'ANALYTICS_TABLE') {
    return buildAnalyticsTemplate(paperFormat, config, fontSize, accent);
  }
  return buildPosReceiptTemplate(paperFormat, stylePreset, config, fontSize, accent);
}

function buildPosReceiptTemplate(
  paperFormat: PaperFormat,
  _stylePreset: StylePreset,
  cfg: VisualTemplateConfig,
  fontSize: number,
  accent: string
): { htmlTemplate: string; cssStyles: string } {
  const isLetter = paperFormat === 'LETTER';
  const showPU = cfg.showUnitPrice;
  const showBranch = cfg.showBranchName !== false;
  const showSubtotal = cfg.showSubtotal !== false;
  const titleText = escapeLiteral(cfg.title || 'COMPROBANTE DE VENTA');
  const subtitleHtml = cfg.subtitle?.trim()
    ? `<div class="${isLetter ? 'company-sub' : 'center meta-sub'}">${escapeLiteral(cfg.subtitle.trim())}</div>`
    : '';
  const footerText = escapeLiteral(cfg.footerMessage || '¡Gracias por su preferencia!');
  const customNoteText = cfg.showCustomNote && cfg.customNote?.trim()
    ? `<div class="custom-note-box${isLetter ? '' : ' center'}">${escapeLiteral(cfg.customNote.trim())}</div>`
    : '';

  const blocks: Record<TemplateSectionKey, string> = {
    header: isLetter
      ? `<div class="header"><div class="header-left">${cfg.showLogo ? '{{#if company.logoUrl}}<img class="logo-img" src="{{company.logoUrl}}" alt="Logo" />{{/if}}' : ''}<div>${cfg.showLegalName ? '<div class="brand-title">{{company.legalName}}</div>' : ''}${cfg.showNit ? '{{#if company.nit}}<div class="company-sub"><strong>NIT:</strong> {{company.nit}}</div>{{/if}}' : ''}${showBranch ? `<div class="company-sub"><strong>Sucursal:</strong> {{branch.name}}${cfg.showBranchPhone ? '{{#if branch.phone}} · Tel: {{branch.phone}}{{/if}}' : ''}</div>` : cfg.showBranchPhone ? '{{#if branch.phone}}<div class="company-sub">Tel: {{branch.phone}}</div>{{/if}}' : ''}${cfg.showBranchAddress ? '{{#if branch.address}}<div class="company-sub">{{branch.address}}</div>{{/if}}' : ''}</div></div><div class="header-right"><div class="doc-title">${titleText}</div>${subtitleHtml}<div><strong>Nº:</strong> #{{ticketNumber}}</div><div><strong>Emisión:</strong> {{issuedAt}}</div>${cfg.showReprintBadge ? '{{#if isReprint}}<div class="reprint-pill">COPIA / REIMPRESIÓN #{{receiptPrintCount}}</div>{{/if}}' : ''}</div></div>`
      : `<div class="header-block">${cfg.showLogo ? '{{#if company.logoUrl}}<div class="center logo-wrap"><img class="logo-img" src="{{company.logoUrl}}" alt="Logo" /></div>{{/if}}' : ''}${cfg.showLegalName ? '<div class="center bold brand-name">{{company.legalName}}</div>' : ''}${cfg.showNit ? '{{#if company.nit}}<div class="center meta-sub">NIT: {{company.nit}}</div>{{/if}}' : ''}${showBranch ? '<div class="center branch-name">{{branch.name}}</div>' : ''}${cfg.showBranchAddress ? '{{#if branch.address}}<div class="center meta-sub">{{branch.address}}</div>{{/if}}' : ''}${cfg.showBranchPhone ? '{{#if branch.phone}}<div class="center meta-sub">Tel: {{branch.phone}}</div>{{/if}}' : ''}<div class="center doc-title">${titleText}</div>${subtitleHtml}${cfg.showReprintBadge ? '{{#if isReprint}}<div class="reprint-banner">*** COPIA / REIMPRESIÓN #{{receiptPrintCount}} ***</div>{{/if}}' : ''}<div class="divider"></div></div>`,
    meta: isLetter
      ? `<div class="meta-block meta-grid">${cfg.showCustomer ? '<div><strong>Cliente:</strong> {{customerName}}</div><div><strong>CI/NIT:</strong> {{#if customerDocument}}{{customerDocument}}{{else}}S/N{{/if}}</div>' : ''}${cfg.showModality ? '<div><strong>Modalidad:</strong> {{modalityLabel}}</div>' : ''}${cfg.showCashier ? '<div><strong>Atendido por:</strong> {{cashierName}}</div>' : ''}</div>`
      : `<div class="meta-block"><div class="meta-row"><span>Ticket:</span><span class="bold">#{{ticketNumber}}</span></div><div class="meta-row"><span>Fecha:</span><span>{{issuedAt}}</span></div>${cfg.showCashier ? '<div class="meta-row"><span>Cajero:</span><span>{{cashierName}}</span></div>' : ''}${cfg.showModality ? '<div class="meta-row"><span>Modalidad:</span><span>{{modalityLabel}}</span></div>' : ''}${cfg.showCustomer ? '<div class="meta-row"><span>Cliente:</span><span>{{customerName}}</span></div>{{#if customerDocument}}<div class="meta-row"><span>CI/NIT:</span><span>{{customerDocument}}</span></div>{{/if}}' : ''}<div class="divider"></div></div>`,
    items: isLetter
      ? `<table class="data-table items-table"><thead><tr><th align="left">Detalle / Concepto</th><th align="center">Cant.</th>${showPU ? '<th align="right">P.U.</th>' : ''}<th align="right">Importe</th></tr></thead><tbody>{{#each items}}<tr><td>{{name}}{{#if notes}}<div class="item-note">{{notes}}</div>{{/if}}</td><td align="center">{{quantity}}</td>${showPU ? '<td align="right">{{currency}} {{unitPriceFormatted}}</td>' : ''}<td align="right">{{currency}} {{totalFormatted}}</td></tr>{{/each}}</tbody></table>`
      : `<table class="items-table"><thead><tr><th align="left">Cant / Ítem</th>${showPU ? '<th align="right">P.U.</th>' : ''}<th align="right">Total</th></tr></thead><tbody>{{#each items}}<tr><td>{{quantity}}x {{name}}{{#if notes}}<div class="item-note">{{notes}}</div>{{/if}}</td>${showPU ? '<td class="right">{{unitPriceFormatted}}</td>' : ''}<td class="right">{{totalFormatted}}</td></tr>{{/each}}</tbody></table><div class="divider"></div>`,
    totals: isLetter
      ? `<div class="totals-box">${showSubtotal ? '<div class="totals-row"><span>Subtotal:</span><span>{{currency}} {{subtotalFormatted}}</span></div>' : ''}${cfg.showDiscounts ? '{{#each discounts}}<div class="totals-row"><span>Desc. ({{label}}):</span><span>-{{currency}} {{amountFormatted}}</span></div>{{/each}}' : ''}<div class="totals-row total-final"><span>TOTAL A PAGAR:</span><span>{{currency}} {{totalFormatted}}</span></div></div>`
      : `<table class="totals-table">${showSubtotal ? '<tr><td>Subtotal:</td><td class="right">{{currency}} {{subtotalFormatted}}</td></tr>' : ''}${cfg.showDiscounts ? '{{#each discounts}}<tr><td>Desc. {{label}}:</td><td class="right">-{{currency}} {{amountFormatted}}</td></tr>{{/each}}' : ''}<tr><td class="bold total-title">TOTAL:</td><td class="right bold total-amount">{{currency}} {{totalFormatted}}</td></tr></table><div class="divider"></div>`,
    payments: isLetter
      ? `<div class="payment-box"><div class="box-title">Forma de Pago</div><div><strong>Método:</strong> {{paymentMethod}}</div>${cfg.showPaymentBreakdown ? '{{#each payments}}<div class="pay-row"><span>{{label}}</span><span>{{currency}} {{amountFormatted}}</span></div>{{/each}}' : ''}${cfg.showChangeAmount ? '{{#if amountTenderedFormatted}}<div class="pay-row"><span>Recibido:</span><span>{{currency}} {{amountTenderedFormatted}}</span></div>{{/if}}{{#if changeAmountFormatted}}<div class="pay-row bold"><span>Vuelto:</span><span>{{currency}} {{changeAmountFormatted}}</span></div>{{/if}}' : ''}</div>`
      : `<div class="payments-block"><div class="meta-row"><span>Pago:</span><span class="bold">{{paymentMethod}}</span></div>${cfg.showPaymentBreakdown ? '{{#each payments}}<div class="meta-row payment-line"><span>• {{label}}</span><span>{{currency}} {{amountFormatted}}</span></div>{{/each}}' : ''}${cfg.showChangeAmount ? '{{#if amountTenderedFormatted}}<div class="meta-row"><span>Recibido:</span><span>{{currency}} {{amountTenderedFormatted}}</span></div>{{/if}}{{#if changeAmountFormatted}}<div class="meta-row bold"><span>Vuelto:</span><span>{{currency}} {{changeAmountFormatted}}</span></div>{{/if}}' : ''}</div>`,
    notes: cfg.showNotes ? '{{{notes}}}' : '',
    customNote: customNoteText,
    footer: `<div class="footer-msg${isLetter ? ' footer' : ' center'}">${footerText}</div>`,
    kpis: '',
    signatures: '',
  };

  const body = cfg.sectionOrder.map((k) => blocks[k] || '').filter(Boolean).join('');
  const htmlTemplate = `<div class="${isLetter ? 'formal-receipt' : 'receipt'}">${body}</div>`;

  const widthCss = paperFormat === 'ROLL_58MM' ? 'width: 54mm; padding: 1.5mm;' : 'width: 76mm; padding: 2mm;';
  const pageRule =
    paperFormat === 'ROLL_58MM'
      ? '@page { size: 58mm auto; margin: 1.5mm; }'
      : paperFormat === 'ROLL_80MM'
      ? '@page { size: 80mm auto; margin: 2mm; }'
      : '@page { size: letter; margin: 12mm; }';

  const cssStyles = isLetter
    ? `${pageRule} body { font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Helvetica, Arial, sans-serif; font-size: ${fontSize}px; line-height: 1.4; margin: 0; padding: 10mm; color: #0f172a; background: #fff; } .header { display: flex; justify-content: space-between; align-items: flex-start; border-bottom: 2px solid ${accent}; padding-bottom: 12px; margin-bottom: 14px; gap: 16px; } .header-left { display: flex; align-items: flex-start; gap: 12px; } .logo-img { max-height: 54px; max-width: 120px; object-fit: contain; } .brand-title { font-size: ${fontSize + 6}px; font-weight: 800; color: ${accent}; } .company-sub { font-size: ${fontSize - 1}px; color: #475569; margin-top: 2px; } .header-right { text-align: right; min-width: 170px; } .doc-title { font-size: ${fontSize + 3}px; font-weight: 800; margin-bottom: 4px; } .reprint-pill { display: inline-block; margin-top: 4px; padding: 2px 8px; border-radius: 999px; background: #fef3c7; border: 1px solid #f59e0b; color: #92400e; font-size: 10px; font-weight: 700; } .meta-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 8px; margin-bottom: 14px; background: #f8fafc; padding: 10px 12px; border-radius: 6px; border: 1px solid #cbd5e1; } table.data-table { width: 100%; border-collapse: collapse; margin-bottom: 14px; } table.data-table th { background: #f1f5f9; border: 1px solid #cbd5e1; padding: 8px; font-size: ${fontSize - 1}px; text-transform: uppercase; font-weight: 700; } table.data-table td { border: 1px solid #cbd5e1; padding: 8px; } .item-note { font-size: 10px; color: #475569; } .payment-box, .totals-box { border: 1px solid #cbd5e1; border-radius: 6px; padding: 10px; background: #f8fafc; margin-bottom: 12px; } .box-title { font-weight: 700; text-transform: uppercase; font-size: 10px; color: #475569; margin-bottom: 4px; } .pay-row, .totals-row { display: flex; justify-content: space-between; padding: 2px 0; } .total-final { font-size: ${fontSize + 2}px; font-weight: 800; border-top: 2px solid #94a3b8; margin-top: 6px; padding-top: 6px; } .notes-container { margin-top: 10px; padding: 10px; background: #f8fafc; border-left: 4px solid ${accent}; } .custom-note-box { margin-top: 10px; padding: 8px 10px; border: 1px dashed ${accent}; border-radius: 6px; background: #f8fafc; font-size: ${Math.max(10, fontSize - 1)}px; } .footer { margin-top: 20px; text-align: center; font-size: 11px; color: #64748b; border-top: 1px solid #e2e8f0; padding-top: 8px; }`
    : `${pageRule} body { font-family: 'Courier New', Courier, monospace; font-size: ${fontSize}px; line-height: 1.25; margin: 0; ${widthCss} color: #000; background: #fff; } .center { text-align: center; } .right { text-align: right; } .bold { font-weight: bold; } .logo-wrap { margin-bottom: 4px; } .logo-img { max-height: 38px; max-width: 120px; object-fit: contain; } .brand-name { font-size: ${fontSize + 3}px; } .branch-name { font-size: ${fontSize}px; font-weight: bold; } .meta-sub { font-size: ${Math.max(9, fontSize - 1)}px; } .doc-title { margin-top: 3px; font-weight: bold; } .reprint-banner { margin: 4px 0; padding: 2px 4px; border: 1px dashed #000; text-align: center; font-weight: bold; font-size: 10px; } .divider { border-top: 1px dashed #000; margin: 4px 0; } .meta-row { display: flex; justify-content: space-between; gap: 6px; } .payment-line { padding-left: 6px; font-size: ${Math.max(9, fontSize - 1)}px; } table { width: 100%; border-collapse: collapse; } td, th { padding: 2px 0; font-size: ${fontSize}px; vertical-align: top; } .item-note { font-size: 9px; font-style: italic; } .total-title, .total-amount { font-size: ${fontSize + 2}px; } .notes-container { font-style: italic; margin-top: 4px; padding: 3px 4px; border-left: 2px solid #000; background: #f5f5f5; } .custom-note-box { margin-top: 4px; padding: 3px 4px; border: 1px dashed #000; font-size: ${Math.max(9, fontSize - 1)}px; } .footer-msg { margin-top: 6px; font-size: ${Math.max(9, fontSize - 1)}px; }`;

  return { htmlTemplate, cssStyles };
}

function buildShiftSummaryTemplate(
  paperFormat: PaperFormat,
  cfg: VisualTemplateConfig,
  fontSize: number,
  accent: string
): { htmlTemplate: string; cssStyles: string } {
  const isLetter = paperFormat === 'LETTER';
  const titleText = escapeLiteral(cfg.title || 'ACTA DE ARQUEO Y CIERRE DE TURNO');
  const footerText = escapeLiteral(cfg.footerMessage || 'Comprobante interno de control financiero.');
  const customNoteText = cfg.showCustomNote && cfg.customNote?.trim()
    ? `<div class="custom-note-box${isLetter ? '' : ' center'}">${escapeLiteral(cfg.customNote.trim())}</div>`
    : '';
  const blocks: Record<TemplateSectionKey, string> = {
    header: `<div class="header-block">${cfg.showLogo ? '{{#if company.logoUrl}}<div class="logo-wrap"><img class="logo-img" src="{{company.logoUrl}}" alt="Logo" /></div>{{/if}}' : ''}${cfg.showLegalName ? '<div class="bold brand-name">{{company.legalName}}</div>' : ''}${cfg.showNit ? '{{#if company.nit}}<div class="meta-sub">NIT: {{company.nit}}</div>{{/if}}' : ''}${cfg.showBranchName !== false ? '<div class="branch-name">{{branch.name}}</div>' : ''}<div class="doc-title">${titleText}</div>${cfg.subtitle?.trim() ? `<div class="meta-sub">${escapeLiteral(cfg.subtitle.trim())}</div>` : ''}</div>`,
    meta: `<div class="meta-block"><div><strong>Turno:</strong> #{{shiftCode}} ({{statusLabel}})</div>${cfg.showCashier ? '<div><strong>Cajero:</strong> {{cashierName}}</div>' : ''}<div><strong>Apertura:</strong> {{openedAt}} | <strong>Cierre:</strong> {{closedAt}}</div></div>`,
    payments: cfg.showPaymentBreakdown
      ? `<div class="panel"><h3>Ingresos por Método de Pago</h3><table class="data-table"><tbody>{{#each salesByMethod}}<tr><td>{{label}}</td><td class="right">{{currency}} {{amountFormatted}}</td></tr>{{/each}}<tr class="summary-row"><td><strong>Total Vendido</strong></td><td class="right"><strong>{{currency}} {{totalSalesFormatted}}</strong></td></tr></tbody></table></div>`
      : '',
    totals: `<div class="panel"><h3>Conciliación de Efectivo</h3><table class="data-table"><tbody><tr><td>Fondo Inicial</td><td class="right">{{currency}} {{initialCashFormatted}}</td></tr><tr><td>(+) Ventas Efectivo</td><td class="right">{{currency}} {{totalCashSalesFormatted}}</td></tr><tr><td>(-) Gastos Efectivo</td><td class="right">-{{currency}} {{totalCashExpensesFormatted}}</td></tr><tr><td>(-) Reembolsos Efectivo</td><td class="right">-{{currency}} {{totalCashRefundsFormatted}}</td></tr><tr class="summary-row"><td><strong>Efectivo Esperado</strong></td><td class="right"><strong>{{currency}} {{expectedCashFormatted}}</strong></td></tr>{{#if actualCashFormatted}}<tr><td>Efectivo Declarado</td><td class="right">{{currency}} {{actualCashFormatted}}</td></tr><tr class="summary-row"><td><strong>Diferencia</strong></td><td class="right"><strong>{{currency}} {{differenceFormatted}}</strong></td></tr>{{/if}}</tbody></table></div>`,
    notes: cfg.showNotes ? '{{#if closingNotes}}<div class="notes-container"><strong>Observaciones:</strong> {{closingNotes}}</div>{{/if}}' : '',
    customNote: customNoteText,
    signatures: cfg.showSignatures
      ? '<div class="signatures"><div class="sig-line">Firma Cajero: {{cashierName}}</div><div class="sig-line">VºBº Supervisor</div></div>'
      : '',
    footer: `<div class="footer">${footerText}</div>`,
    items: '',
    kpis: '',
  };

  const body = cfg.sectionOrder.map((k) => blocks[k] || '').filter(Boolean).join('');
  const pageRule = isLetter ? '@page { size: letter; margin: 14mm; }' : '@page { size: 80mm auto; margin: 2mm; }';
  const cssStyles = isLetter
    ? `${pageRule} body { font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif; font-size: ${fontSize}px; color: #0f172a; margin: 0; padding: 10mm; background: #fff; } .header-block { border-bottom: 2px solid ${accent}; padding-bottom: 10px; margin-bottom: 12px; } .logo-img { max-height: 46px; } .brand-name { font-size: ${fontSize + 5}px; color: ${accent}; } .doc-title { font-size: ${fontSize + 2}px; margin-top: 4px; } .meta-block { background: #f8fafc; border: 1px solid #cbd5e1; border-radius: 6px; padding: 10px; margin-bottom: 12px; } .panel { margin-bottom: 12px; } .panel h3 { font-size: 11px; text-transform: uppercase; margin: 0 0 6px; } table.data-table { width: 100%; border-collapse: collapse; } table.data-table td { border: 1px solid #cbd5e1; padding: 6px 8px; } .right { text-align: right; } .summary-row td { background: #f1f5f9; } .notes-container { padding: 8px; border-left: 4px solid ${accent}; background: #f8fafc; margin-top: 10px; } .custom-note-box { margin-top: 10px; padding: 8px; border: 1px dashed ${accent}; background: #f8fafc; font-size: 11px; } .signatures { display: grid; grid-template-columns: 1fr 1fr; gap: 36px; margin-top: 40px; text-align: center; } .sig-line { border-top: 1px solid #334155; padding-top: 6px; font-size: 11px; } .footer { margin-top: 20px; text-align: center; font-size: 11px; color: #64748b; }`
    : `${pageRule} body { font-family: 'Courier New', Courier, monospace; font-size: ${fontSize}px; width: 76mm; margin: 0; padding: 2mm; color: #000; background: #fff; } .header-block { text-align: center; border-bottom: 1px dashed #000; padding-bottom: 4px; margin-bottom: 4px; } .brand-name { font-size: ${fontSize + 2}px; } .meta-block { border-bottom: 1px dashed #000; padding-bottom: 4px; margin-bottom: 4px; } .panel h3 { font-size: 10px; text-transform: uppercase; margin: 4px 0 2px; text-decoration: underline; } table.data-table { width: 100%; border-collapse: collapse; } td { padding: 2px 0; } .right { text-align: right; } .summary-row td { border-top: 1px solid #000; } .signatures { margin-top: 18px; text-align: center; } .sig-line { border-top: 1px solid #000; padding-top: 3px; margin-top: 14px; font-size: 10px; } .custom-note-box { margin-top: 6px; padding: 3px 4px; border: 1px dashed #000; font-size: 10px; } .footer { margin-top: 8px; text-align: center; font-size: 10px; border-top: 1px dashed #000; padding-top: 4px; }`;

  return { htmlTemplate: `<div class="shift-report">${body}</div>`, cssStyles };
}

function buildAnalyticsTemplate(
  paperFormat: PaperFormat,
  cfg: VisualTemplateConfig,
  fontSize: number,
  accent: string
): { htmlTemplate: string; cssStyles: string } {
  const footerText = escapeLiteral(cfg.footerMessage || 'Reporte emitido desde el Centro de Reportería.');
  const customNoteText = cfg.showCustomNote && cfg.customNote?.trim()
    ? `<div class="custom-note-box">${escapeLiteral(cfg.customNote.trim())}</div>`
    : '';
  const blocks: Record<TemplateSectionKey, string> = {
    header: `<div class="header"><div class="header-left">${cfg.showLogo ? '{{#if company.logoUrl}}<img class="logo-img" src="{{company.logoUrl}}" alt="Logo" />{{/if}}' : ''}<div>${cfg.showLegalName ? '<div class="brand-title">{{company.legalName}}</div>' : ''}${cfg.showNit ? '{{#if company.nit}}<div class="company-sub">NIT: {{company.nit}}</div>{{/if}}' : ''}${cfg.showBranchName !== false ? `<div class="company-sub">{{branch.name}}${cfg.showBranchPhone ? '{{#if branch.phone}} · Tel: {{branch.phone}}{{/if}}' : ''}</div>` : ''}</div></div><div class="header-right"><div class="doc-title">{{reportTitle}}</div><div class="subtitle">{{reportSubtitle}}</div><div class="generated-at">Generado: {{generatedAt}}</div></div></div>`,
    kpis: cfg.showKpis
      ? '{{#if kpis}}<div class="kpi-grid">{{#each kpis}}<div class="kpi-card"><div class="kpi-label">{{label}}</div><div class="kpi-value">{{value}}</div></div>{{/each}}</div>{{/if}}'
      : '',
    items: '<table class="data-table items-table"><thead><tr>{{#each columns}}<th>{{this}}</th>{{/each}}</tr></thead><tbody>{{#each rows}}<tr>{{#each this}}<td>{{this}}</td>{{/each}}</tr>{{/each}}</tbody></table>',
    customNote: customNoteText,
    footer: `<div class="footer">${footerText}</div>`,
    meta: '',
    totals: '',
    payments: '',
    notes: '',
    signatures: '',
  };

  const body = cfg.sectionOrder.map((k) => blocks[k] || '').filter(Boolean).join('');
  const pageRule = paperFormat === 'LETTER' ? '@page { size: letter; margin: 12mm; }' : '@page { size: 80mm auto; margin: 2mm; }';
  const cssStyles = `${pageRule} body { font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif; font-size: ${fontSize}px; color: #0f172a; margin: 0; padding: 8mm; background: #fff; } .header { display: flex; justify-content: space-between; align-items: flex-start; border-bottom: 2px solid ${accent}; padding-bottom: 10px; margin-bottom: 14px; } .header-left { display: flex; gap: 10px; align-items: flex-start; } .logo-img { max-height: 46px; max-width: 110px; object-fit: contain; } .brand-title { font-size: ${fontSize + 5}px; font-weight: 800; color: ${accent}; } .company-sub, .subtitle, .generated-at { font-size: 10px; color: #475569; margin-top: 2px; } .header-right { text-align: right; } .doc-title { font-size: ${fontSize + 3}px; font-weight: 800; } .kpi-grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 8px; margin-bottom: 14px; } .kpi-card { background: #f8fafc; border: 1px solid #cbd5e1; border-radius: 6px; padding: 8px; } .kpi-label { font-size: 10px; text-transform: uppercase; color: #64748b; font-weight: 700; } .kpi-value { font-size: 14px; font-weight: 800; } table.data-table { width: 100%; border-collapse: collapse; } table.data-table th { background: #f1f5f9; border: 1px solid #cbd5e1; padding: 6px 8px; text-align: left; font-size: 10px; text-transform: uppercase; } table.data-table td { border: 1px solid #cbd5e1; padding: 6px 8px; } table.data-table tbody tr:nth-child(even) { background: #f8fafc; } .custom-note-box { margin-top: 12px; padding: 8px 10px; border: 1px dashed ${accent}; background: #f8fafc; font-size: 11px; } .footer { margin-top: 16px; text-align: center; font-size: 10px; color: #64748b; border-top: 1px solid #e2e8f0; padding-top: 8px; }`;

  return { htmlTemplate: `<div class="analytics-report">${body}</div>`, cssStyles };
}
