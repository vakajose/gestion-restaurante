import {
  PaperFormat,
  ReportTemplate,
  SalesReceiptPrintData,
} from './reporting.models';
import { renderTemplate } from './template-engine';
import { parseVisualConfig } from './template-visual-builder';

export function resolveCurrencySymbol(currency?: string | null): string {
  const code = (currency || 'BOB').trim().toUpperCase();
  if (code === 'BOB' || code === 'BS' || code === 'BS.') return 'Bs.';
  if (code === 'USD' || code === '$') return '$';
  if (code === 'EUR') return '€';
  if (code === 'PEN') return 'S/';
  return code;
}

export function escapeTemplateDataHtml(raw?: string | number | null): string {
  if (raw === null || raw === undefined) return '';
  return String(raw)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#039;');
}

export function sanitizeRenderedHtml(html: string): string {
  if (!html) return '';
  return html
    .replace(/<script\b[^<]*(?:(?!<\/script>)<[^<]*)*<\/script>/gi, '')
    .replace(/<iframe\b[^<]*(?:(?!<\/iframe>)<[^<]*)*<\/iframe>/gi, '')
    .replace(/<object\b[^<]*(?:(?!<\/object>)<[^<]*)*<\/object>/gi, '')
    .replace(/<embed\b[^>]*>/gi, '')
    .replace(/\s+on\w+\s*=\s*(?:'[^']*'|"[^"]*"|[^\s>]+)/gi, '')
    .replace(/(?:href|src)\s*=\s*(?:'javascript:[^']*'|"javascript:[^"]*"|javascript:[^\s>]+)/gi, '');
}

export function renderReceiptItemsRows(
  items: SalesReceiptPrintData['items'],
  format: PaperFormat,
  isDetailed: boolean
): string {
  if (!items || items.length === 0) {
    return '<tr><td colspan="4" class="center">Sin items</td></tr>';
  }

  return items
    .map((item) => {
      const qty = item.quantity;
      const name = escapeTemplateDataHtml(item.name);
      const pu = (item.unitPrice ?? item.total / (qty || 1)).toFixed(2);
      const tot = item.total.toFixed(2);

      if (format === 'LETTER') {
        return `<tr><td>${name}</td><td align="center">${qty}</td><td align="right">${pu}</td><td align="right">${tot}</td></tr>`;
      }

      if (isDetailed) {
        return `<tr><td>${qty}x ${name}</td><td align="right">${pu}</td><td align="right">${tot}</td></tr>`;
      }

      return `<tr><td>${qty}x ${name}</td><td align="right">${tot}</td></tr>`;
    })
    .join('\n');
}

export function renderReceiptDiscountsRows(
  discounts?: SalesReceiptPrintData['discounts']
): string {
  if (!discounts || discounts.length === 0) return '';
  return discounts
    .map(
      (d) =>
        `<tr><td>Descuento (${escapeTemplateDataHtml(d.label)}):</td><td class="right text-rose">-Bs. ${d.amount.toFixed(2)}</td></tr>`
    )
    .join('\n');
}

/**
 * Interpola una plantilla POS/SALES_RECEIPT con sus datos reales y visualConfig,
 * reparando automáticamente loops afectados por HTML5 foster-parenting.
 * Función pura compartida entre vista previa/navegador e impresión térmica ESC/POS.
 */
export function renderSalesReceiptHtml(
  template: ReportTemplate,
  data: SalesReceiptPrintData
): string {
  const isDetailed = template.stylePreset === 'DETAILED';
  const itemsHtml = renderReceiptItemsRows(data.items, template.paperFormat, isDetailed);
  const discountsHtml = renderReceiptDiscountsRows(data.discounts);

  let notesHtml = '';
  if (data.notes && data.notes.trim()) {
    notesHtml = `<div class="notes-container"><strong>Nota:</strong> ${escapeTemplateDataHtml(data.notes.trim())}</div>`;
  }

  const visualCfg = parseVisualConfig(
    template.visualConfig,
    template.moduleCode,
    template.reportType,
    template.stylePreset
  );
  const currency = data.currency || resolveCurrencySymbol(data.branch?.currency);
  const subtotalFormatted = (data.subtotal ?? data.total).toFixed(2);
  const totalFormatted = data.total.toFixed(2);
  const companyLegalName = data.company?.legalName || data.companyName || data.brandName || 'RESTAURANTE';
  const branchName = data.branch?.name || data.branchName || 'Sucursal Principal';

  const itemsContext = (data.items || []).map((item) => {
    const qty = item.quantity || 1;
    const unitPrice = item.unitPrice ?? item.total / qty;
    return {
      name: item.name,
      quantity: item.quantity,
      unitPrice,
      unitPriceFormatted: unitPrice.toFixed(2),
      total: item.total,
      totalFormatted: item.total.toFixed(2),
      notes: item.notes || '',
    };
  });

  const discountsContext = (data.discounts || []).map((d) => ({
    label: d.label,
    amount: d.amount,
    amountFormatted: Number(d.amount).toFixed(2),
  }));

  const paymentsContext = (data.payments || []).map((p) => ({
    method: p.method,
    label: p.label,
    amount: p.amount,
    amountFormatted: p.amountFormatted || Number(p.amount).toFixed(2),
  }));

  const context: Record<string, unknown> = {
    brandName: data.brandName || companyLegalName,
    companyName: data.companyName || companyLegalName,
    branchName,
    company: {
      legalName: companyLegalName,
      nit: data.company?.nit || '',
      logoUrl: data.company?.logoUrl || '',
    },
    branch: {
      name: branchName,
      address: data.branch?.address || '',
      phone: data.branch?.phone || '',
      currency: data.branch?.currency || 'BOB',
    },
    currency,
    docTitle: data.docTitle || visualCfg.title || 'COMPROBANTE DE VENTA',
    footerMessage: data.footerMessage || visualCfg.footerMessage || '¡Gracias por su preferencia!',
    ticketNumber: data.ticketNumber,
    issuedAt: data.issuedAt || new Date().toLocaleString('es-BO'),
    cashierName: data.cashierName || 'Caja',
    modalityLabel: data.modalityLabel || 'Venta',
    customerName: data.customerName || 'Consumidor Final',
    customerDocument: data.customerDocument || '',
    receiptPrintCount: data.receiptPrintCount ?? 1,
    isReprint: Boolean(data.isReprint || (data.receiptPrintCount ?? 0) > 1),
    items: itemsContext,
    discounts: discountsContext,
    payments: paymentsContext,
    subtotal: subtotalFormatted,
    subtotalFormatted,
    total: totalFormatted,
    totalFormatted,
    paymentMethod: data.paymentMethod || 'EFECTIVO',
    amountTenderedFormatted:
      typeof data.amountTendered === 'number' && data.amountTendered > 0
        ? data.amountTendered.toFixed(2)
        : '',
    changeAmountFormatted:
      typeof data.changeAmount === 'number' && data.changeAmount > 0
        ? data.changeAmount.toFixed(2)
        : '',
    itemsRows: itemsHtml,
    discountsRows: discountsHtml,
    notes: notesHtml,
    notesText: data.notes?.trim() || '',
  };

  let normalizedTpl = template.htmlTemplate;
  for (const rawKey of ['itemsRows', 'discountsRows', 'notes']) {
    normalizedTpl = normalizedTpl.replace(
      new RegExp(`(?<!{){{\\s*${rawKey}\\s*}}(?!})`, 'g'),
      `{{{${rawKey}}}}`
    );
  }

  return sanitizeRenderedHtml(renderTemplate(normalizedTpl, context));
}
