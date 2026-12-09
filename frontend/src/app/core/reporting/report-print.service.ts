import { Injectable, inject } from '@angular/core';
import {
  AnalyticsTablePrintData,
  PaperFormat,
  ReceiptDiscountPrintData,
  ReceiptItemPrintData,
  ReceiptPaymentLineData,
  ReportTemplate,
  SalesReceiptPrintData,
  ShiftSummaryPrintData,
} from './reporting.models';
import { CashShiftDto, ShiftAuditDetailDto } from '../models/finance.models';
import { BranchDto, TenantDto } from '../models/company.models';
import { OrderDto } from '../models/pos.models';
import { ThermalPrinterService } from './thermal-printer.service';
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

export const FALLBACK_POS_RECEIPT_TEMPLATE: ReportTemplate = {
  id: 'a0000000-0000-0000-0000-000000000001',
  code: 'POS_RECEIPT_80MM_MINIMAL',
  name: 'Ticket POS 80mm Compacto (Productivo)',
  moduleCode: 'POS',
  reportType: 'SALES_RECEIPT',
  paperFormat: 'ROLL_80MM',
  stylePreset: 'MINIMALIST',
  htmlTemplate:
    '<div class="receipt">{{#if company.logoUrl}}<div class="center logo-wrap"><img class="logo-img" src="{{company.logoUrl}}" alt="Logo" /></div>{{/if}}<div class="center bold brand-name">{{company.legalName}}</div>{{#if company.nit}}<div class="center meta-sub">NIT: {{company.nit}}</div>{{/if}}<div class="center branch-name">{{branch.name}}</div>{{#if branch.phone}}<div class="center meta-sub">Tel: {{branch.phone}}</div>{{/if}}{{#if isReprint}}<div class="reprint-banner">*** COPIA / REIMPRESIÓN #{{receiptPrintCount}} ***</div>{{/if}}<div class="divider"></div><div class="meta-row"><span>Ticket:</span><span class="bold">#{{ticketNumber}}</span></div><div class="meta-row"><span>Fecha:</span><span>{{issuedAt}}</span></div><div class="meta-row"><span>Cliente:</span><span>{{customerName}}</span></div><div class="divider"></div><table class="items-table"><thead><tr><th align="left">Cant / Ítem</th><th align="right">Importe</th></tr></thead><tbody>{{#each items}}<tr><td>{{quantity}}x {{name}}</td><td class="right">{{totalFormatted}}</td></tr>{{/each}}</tbody></table><div class="divider"></div><table class="totals-table">{{#each discounts}}<tr><td>Desc. {{label}}:</td><td class="right">-{{currency}} {{amountFormatted}}</td></tr>{{/each}}<tr><td class="bold">TOTAL:</td><td class="right bold">{{currency}} {{totalFormatted}}</td></tr></table><div class="payments-block"><div class="meta-row"><span>Pago:</span><span class="bold">{{paymentMethod}}</span></div>{{#each payments}}<div class="meta-row payment-line"><span>• {{label}}</span><span>{{currency}} {{amountFormatted}}</span></div>{{/each}}{{#if changeAmountFormatted}}<div class="meta-row"><span>Vuelto:</span><span>{{currency}} {{changeAmountFormatted}}</span></div>{{/if}}</div><div class="divider"></div><div class="center footer-msg">{{footerMessage}}</div></div>',
  cssStyles:
    "@page { size: 80mm auto; margin: 2mm; } body { font-family: 'Courier New', Courier, monospace; font-size: 11px; line-height: 1.25; margin: 0; padding: 2mm; width: 76mm; color: #000; background: #fff; } .center { text-align: center; } .right { text-align: right; } .bold { font-weight: bold; } .logo-wrap { margin-bottom: 4px; } .logo-img { max-height: 36px; max-width: 120px; object-fit: contain; } .brand-name { font-size: 14px; } .branch-name { font-size: 11px; } .meta-sub { font-size: 10px; } .reprint-banner { margin: 4px 0; padding: 2px 4px; border: 1px dashed #000; text-align: center; font-weight: bold; font-size: 10px; } .divider { border-top: 1px dashed #000; margin: 4px 0; } .meta-row { display: flex; justify-content: space-between; } .payment-line { padding-left: 6px; font-size: 10px; } table { width: 100%; border-collapse: collapse; } td, th { padding: 2px 0; font-size: 11px; } .footer-msg { margin-top: 5px; font-size: 10px; }",
  isSystemPreset: true,
  isActive: true,
};

export const FALLBACK_SHIFT_SUMMARY_TEMPLATE: ReportTemplate = {
  id: 'a0000000-0000-0000-0000-000000000005',
  code: 'FINANCE_SHIFT_80MM',
  name: 'Resumen Térmico de Cierre de Caja 80mm',
  moduleCode: 'FINANCE',
  reportType: 'SHIFT_SUMMARY',
  paperFormat: 'ROLL_80MM',
  stylePreset: 'DETAILED',
  htmlTemplate:
    '<div class="receipt"><div class="center bold brand-name">{{company.legalName}}</div>{{#if company.nit}}<div class="center meta-sub">NIT: {{company.nit}}</div>{{/if}}<div class="center branch-name">{{branch.name}}</div><div class="center doc-title">{{docTitle}}</div><div class="divider"></div><div class="meta-row"><span>Turno:</span><span class="bold">#{{shiftCode}} ({{statusLabel}})</span></div><div class="meta-row"><span>Cajero:</span><span>{{cashierName}}</span></div><div class="meta-row"><span>Apertura:</span><span>{{openedAt}}</span></div><div class="meta-row"><span>Cierre:</span><span>{{closedAt}}</span></div><div class="divider"></div><table>{{#each salesByMethod}}<tr><td>{{label}}:</td><td class="right bold">{{currency}} {{amountFormatted}}</td></tr>{{/each}}<tr class="top-line"><td class="bold">TOTAL VENTAS:</td><td class="right bold">{{currency}} {{totalSalesFormatted}}</td></tr></table><div class="divider"></div><table><tr><td>Fondo Inicial:</td><td class="right">{{currency}} {{initialCashFormatted}}</td></tr><tr><td>(+) Efectivo:</td><td class="right">{{currency}} {{totalCashSalesFormatted}}</td></tr><tr><td>(-) Gastos:</td><td class="right">-{{currency}} {{totalCashExpensesFormatted}}</td></tr><tr><td>(-) Reembolsos:</td><td class="right">-{{currency}} {{totalCashRefundsFormatted}}</td></tr><tr class="top-line"><td class="bold">Esperado:</td><td class="right bold">{{currency}} {{expectedCashFormatted}}</td></tr>{{#if actualCashFormatted}}<tr><td>Declarado:</td><td class="right">{{currency}} {{actualCashFormatted}}</td></tr><tr><td class="bold">Diferencia:</td><td class="right bold">{{currency}} {{differenceFormatted}}</td></tr>{{/if}}</table>{{#if closingNotes}}<div class="notes-container">{{closingNotes}}</div>{{/if}}<div class="divider"></div><div class="center footer-msg">{{footerMessage}}</div></div>',
  cssStyles:
    "@page { size: 80mm auto; margin: 2mm; } body { font-family: 'Courier New', Courier, monospace; font-size: 11px; width: 76mm; margin: 0; padding: 2mm; color: #000; background: #fff; } .center { text-align: center; } .right { text-align: right; } .bold { font-weight: bold; } .brand-name { font-size: 13px; } .divider { border-top: 1px dashed #000; margin: 4px 0; } .meta-row { display: flex; justify-content: space-between; } table { width: 100%; border-collapse: collapse; } td { padding: 2px 0; } tr.top-line td { border-top: 1px solid #000; }",
  isSystemPreset: true,
  isActive: true,
};

export const FALLBACK_ANALYTICS_TABLE_TEMPLATE: ReportTemplate = {
  id: 'a0000000-0000-0000-0000-000000000007',
  code: 'REPORTS_ANALYTICS_LETTER',
  name: 'Reporte Ejecutivo Corporativo (Carta)',
  moduleCode: 'REPORTS',
  reportType: 'ANALYTICS_TABLE',
  paperFormat: 'LETTER',
  stylePreset: 'DETAILED',
  htmlTemplate:
    '<div class="analytics-report"><div class="header"><div><div class="brand-title">{{company.legalName}}</div>{{#if company.nit}}<div class="company-sub">NIT: {{company.nit}}</div>{{/if}}<div class="company-sub">{{branch.name}}</div></div><div class="header-right"><div class="doc-title">{{reportTitle}}</div><div class="subtitle">{{reportSubtitle}}</div><div class="generated-at">Generado: {{generatedAt}}</div></div></div>{{#if kpis}}<div class="kpi-grid">{{#each kpis}}<div class="kpi-card"><div class="kpi-label">{{label}}</div><div class="kpi-value">{{value}}</div></div>{{/each}}</div>{{/if}}<table class="data-table"><thead><tr>{{#each columns}}<th>{{this}}</th>{{/each}}</tr></thead><tbody>{{#each rows}}<tr>{{#each this}}<td>{{this}}</td>{{/each}}</tr>{{/each}}</tbody></table><div class="footer">{{footerMessage}}</div></div>',
  cssStyles:
    '@page { size: letter; margin: 12mm; } body { font-family: system-ui, -apple-system, sans-serif; font-size: 11px; color: #0f172a; margin: 0; padding: 8mm; background: #fff; } .header { display: flex; justify-content: space-between; border-bottom: 2px solid #2563eb; padding-bottom: 10px; margin-bottom: 14px; } .brand-title { font-size: 17px; font-weight: 800; color: #1e3a8a; } .company-sub, .subtitle, .generated-at { font-size: 10px; color: #475569; } .header-right { text-align: right; } .doc-title { font-size: 15px; font-weight: 800; } .kpi-grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 8px; margin-bottom: 12px; } .kpi-card { border: 1px solid #cbd5e1; border-radius: 6px; padding: 8px; background: #f8fafc; } table.data-table { width: 100%; border-collapse: collapse; } table.data-table th, table.data-table td { border: 1px solid #cbd5e1; padding: 6px 8px; text-align: left; } table.data-table th { background: #f1f5f9; } .footer { margin-top: 16px; text-align: center; font-size: 10px; color: #64748b; }',
  isSystemPreset: true,
  isActive: true,
};

@Injectable({
  providedIn: 'root',
})
export class ReportPrintService {
  private readonly thermalPrinterService = inject(ThermalPrinterService, { optional: true });

  /**
   * Transforma una orden (OrderDto) al modelo agnóstico SalesReceiptPrintData,
   * incluyendo desglose granular de descuentos (TASK-714/TASK-715) y branding institucional.
   */
  buildSalesReceiptData(
    order: OrderDto,
    options: {
      brandName?: string;
      companyName?: string;
      branchName?: string;
      cashierName?: string;
      company?: TenantDto | null;
      branch?: BranchDto | null;
      customerDocument?: string;
      amountTendered?: number;
      changeAmount?: number;
    } = {}
  ): SalesReceiptPrintData {
    const items: ReceiptItemPrintData[] = (order.items || []).map((item) => ({
      name: item.dishName,
      quantity: item.quantity,
      unitPrice: item.unitPrice,
      total: item.subtotal,
      notes: item.notes,
    }));

    const discounts: ReceiptDiscountPrintData[] = [];

    // 1. Descuentos por ítem
    for (const item of order.items || []) {
      if (item.discountAmount && item.discountAmount > 0) {
        let label = `Desc. ${item.dishName}`;
        if (item.discountType === 'PERCENTAGE' && item.discountValue) {
          label += ` (${item.discountValue}%)`;
        }
        discounts.push({
          label,
          amount: Number(item.discountAmount.toFixed(2)),
        });
      }
    }

    // 2. Si no hubo desglose individual de ítems pero existe itemDiscountsTotal
    if (discounts.length === 0 && order.itemDiscountsTotal && order.itemDiscountsTotal > 0) {
      discounts.push({
        label: 'Descuentos en ítems',
        amount: Number(order.itemDiscountsTotal.toFixed(2)),
      });
    }

    // 3. Descuento global en cabecera de orden y reglas aplicadas (TASK-714/TASK-715)
    if (order.orderDiscountAmount && order.orderDiscountAmount > 0) {
      let label = 'Desc. Global';
      if (order.appliedRuleIds && order.appliedRuleIds.trim()) {
        label += ` [Regla: ${order.appliedRuleIds}]`;
      } else if (order.orderDiscountType === 'PERCENTAGE' && order.orderDiscountValue) {
        label += ` (${order.orderDiscountValue}%)`;
      }
      discounts.push({
        label,
        amount: Number(order.orderDiscountAmount.toFixed(2)),
      });
    }

    const totalDiscounts = discounts.reduce((acc, d) => acc + d.amount, 0);
    const subtotal =
      order.subtotalBeforeDiscounts && order.subtotalBeforeDiscounts > 0
        ? order.subtotalBeforeDiscounts
        : Number((order.totalAmount + totalDiscounts).toFixed(2));

    let modalityLabel = 'En Mesa';
    if (order.orderType === 'TAKEOUT') {
      modalityLabel = 'Para Llevar';
    } else if (order.orderType === 'DELIVERY') {
      modalityLabel = 'Delivery';
    } else if (order.orderType === 'SCHEDULED_PICKUP') {
      modalityLabel = 'Recojo Programado';
    }

    const currency = resolveCurrencySymbol(options.branch?.currency);

    const paymentLabels: Record<string, string> = {
      CASH: 'EFECTIVO',
      QR: 'PAGO QR',
      CARD: 'TARJETA',
      TRANSFER: 'TRANSFERENCIA',
      MIXED: 'MIXTO',
    };
    const shortLabels: Record<string, string> = {
      CASH: 'Efectivo',
      QR: 'QR',
      CARD: 'Tarjeta',
      TRANSFER: 'Transferencia',
    };
    let paymentMethod = paymentLabels[order.paymentMethod] || order.paymentMethod || 'EFECTIVO';
    const paymentLines: ReceiptPaymentLineData[] = (order.payments || []).map((p) => ({
      method: p.paymentMethod,
      label: shortLabels[p.paymentMethod] || p.paymentMethod,
      amount: Number(p.amount),
      amountFormatted: Number(p.amount).toFixed(2),
    }));
    if (paymentLines.length > 1) {
      const breakdown = paymentLines
        .map((p) => `${p.label} ${currency} ${p.amountFormatted}`)
        .join(' + ');
      paymentMethod = `MIXTO (${breakdown})`;
    } else if (paymentLines.length === 0) {
      paymentLines.push({
        method: order.paymentMethod || 'CASH',
        label: shortLabels[order.paymentMethod || 'CASH'] || order.paymentMethod || 'Efectivo',
        amount: Number(order.totalAmount),
        amountFormatted: Number(order.totalAmount).toFixed(2),
      });
    }

    let issuedAt: string;
    try {
      issuedAt = order.createdAt
        ? new Date(order.createdAt).toLocaleString('es-BO')
        : new Date().toLocaleString('es-BO');
    } catch {
      issuedAt = order.createdAt || new Date().toISOString();
    }

    const legalName =
      options.company?.legalName || options.companyName || options.brandName || 'Tecton';
    const branchName = options.branch?.name || options.branchName || 'Sucursal Principal';
    const receiptPrintCount = order.receiptPrintCount ?? 0;

    return {
      brandName: options.brandName || legalName,
      companyName: legalName,
      branchName,
      company: {
        legalName,
        nit: options.company?.nitOrTaxId ?? null,
        logoUrl: options.company?.logoUrl ?? null,
      },
      branch: {
        name: branchName,
        address: options.branch?.address ?? null,
        phone: options.branch?.phone ?? null,
        currency: options.branch?.currency ?? 'BOB',
      },
      currency,
      ticketNumber: order.ticketNumber,
      issuedAt,
      cashierName: order.cashierName || options.cashierName || 'Cajero',
      modalityLabel,
      customerName: order.customerName || 'Consumidor Final',
      customerDocument: options.customerDocument,
      items,
      subtotal,
      discounts,
      total: order.totalAmount,
      paymentMethod,
      payments: paymentLines,
      amountTendered: options.amountTendered ?? order.amountTendered,
      changeAmount: options.changeAmount ?? order.changeAmount,
      receiptPrintCount,
      isReprint: receiptPrintCount > 1,
      notes: order.notes,
    };
  }

  /**
   * Escapa caracteres especiales de HTML para prevenir inyección de código.
   */
  escapeHtml(raw?: string | number | null): string {
    if (raw === null || raw === undefined) return '';
    const str = String(raw);
    return str
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#039;');
  }

  /**
   * Sanitiza código HTML removiendo tags y atributos peligrosos.
   */
  sanitizeHtml(html: string): string {
    if (!html) return '';
    return html
      .replace(/<script\b[^<]*(?:(?!<\/script>)<[^<]*)*<\/script>/gi, '')
      .replace(/<iframe\b[^<]*(?:(?!<\/iframe>)<[^<]*)*<\/iframe>/gi, '')
      .replace(/<object\b[^<]*(?:(?!<\/object>)<[^<]*)*<\/object>/gi, '')
      .replace(/<embed\b[^>]*>/gi, '')
      .replace(/\s+on\w+\s*=\s*(?:'[^']*'|"[^"]*"|[^\s>]+)/gi, '')
      .replace(/(?:href|src)\s*=\s*(?:'javascript:[^']*'|"javascript:[^"]*"|javascript:[^\s>]+)/gi, '');
  }

  /**
   * Genera el bloque @page estándar y estricto para cada formato de papel físico.
   */
  getExactPageCss(format: PaperFormat): string {
    switch (format) {
      case 'ROLL_58MM':
        return '@page { size: 58mm auto; margin: 1.5mm; }';
      case 'ROLL_80MM':
        return '@page { size: 80mm auto; margin: 2mm; }';
      case 'LETTER':
        return '@page { size: letter; margin: 12mm; }';
      default:
        return '@page { size: 80mm auto; margin: 2mm; }';
    }
  }

  /**
   * Renderiza las filas HTML de items según el formato y template.
   */
  renderItemsRows(items: SalesReceiptPrintData['items'], format: PaperFormat, isDetailed: boolean): string {
    if (!items || items.length === 0) {
      return '<tr><td colspan="4" class="center">Sin items</td></tr>';
    }

    return items
      .map((item) => {
        const qty = item.quantity;
        const name = this.escapeHtml(item.name);
        const pu = (item.unitPrice ?? (item.total / (qty || 1))).toFixed(2);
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

  /**
   * Renderiza las filas de descuentos si existen.
   */
  renderDiscountsRows(discounts?: SalesReceiptPrintData['discounts']): string {
    if (!discounts || discounts.length === 0) return '';
    return discounts
      .map(
        (d) =>
          `<tr><td>Descuento (${this.escapeHtml(d.label)}):</td><td class="right text-rose">-Bs. ${d.amount.toFixed(2)}</td></tr>`
      )
      .join('\n');
  }

  /**
   * Interpolador AST seguro (compatible con Mustache/Handlebars y placeholders legacy)
   * que alimenta plantillas de comprobantes sin eval().
   */
  interpolateTemplate(template: ReportTemplate, data: SalesReceiptPrintData): string {
    const isDetailed = template.stylePreset === 'DETAILED';
    const itemsHtml = this.renderItemsRows(data.items, template.paperFormat, isDetailed);
    const discountsHtml = this.renderDiscountsRows(data.discounts);

    let notesHtml = '';
    if (data.notes && data.notes.trim()) {
      notesHtml = `<div class="notes-container"><strong>Nota:</strong> ${this.escapeHtml(data.notes.trim())}</div>`;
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
      // Legacy pre-rendered HTML slots
      itemsRows: itemsHtml,
      discountsRows: discountsHtml,
      notes: notesHtml,
    };

    // Mantener compatibilidad con templates legacy que usan {{itemsRows}} (doble llave)
    let normalizedTpl = template.htmlTemplate;
    for (const rawKey of ['itemsRows', 'discountsRows', 'notes']) {
      normalizedTpl = normalizedTpl.replace(
        new RegExp(`(?<!{){{\\s*${rawKey}\\s*}}(?!})`, 'g'),
        `{{{${rawKey}}}}`
      );
    }

    const rendered = renderTemplate(normalizedTpl, context);
    return this.sanitizeHtml(rendered);
  }

  /**
   * Renderiza cualquier plantilla genérica (p. ej. FINANCE/SHIFT_SUMMARY o REPORTS/ANALYTICS_TABLE).
   */
  renderDocument(template: ReportTemplate, context: Record<string, unknown>): string {
    const rendered = renderTemplate(template.htmlTemplate, context);
    return this.sanitizeHtml(rendered);
  }

  buildGenericHtmlDocument(
    template: ReportTemplate,
    context: Record<string, unknown>,
    title: string
  ): string {
    const pageRule = this.getExactPageCss(template.paperFormat);
    const bodyContent = this.renderDocument(template, context);

    return `<!DOCTYPE html>
<html>
<head>
  <meta charset="utf-8">
  <title>${this.escapeHtml(title)}</title>
  <style>
    ${pageRule}
    ${template.cssStyles || ''}
  </style>
</head>
<body>
  ${bodyContent}
</body>
</html>`;
  }

  buildShiftSummaryData(
    shift: CashShiftDto,
    options: {
      auditDetail?: ShiftAuditDetailDto | null;
      company?: TenantDto | null;
      branch?: BranchDto | null;
      cashierName?: string;
    } = {}
  ): ShiftSummaryPrintData {
    const currency = resolveCurrencySymbol(options.branch?.currency);
    const audit = options.auditDetail;
    const cashSales = audit ? audit.cashSales : shift.salesByPaymentMethod?.['CASH'] ?? shift.totalCashSales;
    const qrSales = audit ? audit.qrSales : shift.salesByPaymentMethod?.['QR'] ?? 0;
    const cardSales = audit ? audit.cardSales : shift.salesByPaymentMethod?.['CARD'] ?? shift.totalCardSales;
    const transferSales = audit
      ? audit.transferSales
      : shift.salesByPaymentMethod?.['TRANSFER'] ??
        Math.max(0, (shift.totalOtherSales || 0) - qrSales);
    const totalSales = cashSales + qrSales + cardSales + transferSales;

    const statusLabels: Record<string, string> = {
      OPEN: 'ABIERTO',
      CLOSED: 'CERRADO',
      CONSOLIDATED: 'CONSOLIDADO',
    };

    const formatDt = (raw?: string | null): string => {
      if (!raw) return 'En curso';
      try {
        return new Date(raw).toLocaleString('es-BO');
      } catch {
        return raw;
      }
    };

    return {
      company: {
        legalName: options.company?.legalName || 'Empresa',
        nit: options.company?.nitOrTaxId ?? null,
        logoUrl: options.company?.logoUrl ?? null,
      },
      branch: {
        name: options.branch?.name || 'Sucursal Principal',
        address: options.branch?.address ?? null,
        phone: options.branch?.phone ?? null,
        currency: options.branch?.currency ?? 'BOB',
      },
      currency,
      docTitle: 'ACTA DE ARQUEO Y CIERRE DE TURNO',
      footerMessage: 'Comprobante interno de control financiero.',
      shiftCode: shift.id.substring(0, 8).toUpperCase(),
      statusLabel: statusLabels[shift.status] || shift.status,
      cashierName: shift.openedByName || options.cashierName || 'Cajero',
      openedAt: formatDt(shift.openedAt),
      closedAt: formatDt(shift.closedAt),
      salesByMethod: [
        { label: 'Efectivo (CASH)', amountFormatted: cashSales.toFixed(2) },
        { label: 'Pago QR', amountFormatted: qrSales.toFixed(2) },
        { label: 'Tarjeta (CARD)', amountFormatted: cardSales.toFixed(2) },
        { label: 'Transferencia', amountFormatted: transferSales.toFixed(2) },
      ],
      totalSalesFormatted: totalSales.toFixed(2),
      initialCashFormatted: (shift.initialCash || 0).toFixed(2),
      totalCashSalesFormatted: (shift.totalCashSales || 0).toFixed(2),
      totalCashExpensesFormatted: (shift.totalCashExpenses || 0).toFixed(2),
      totalCashRefundsFormatted: (shift.totalCashRefunds || 0).toFixed(2),
      expectedCashFormatted: (shift.expectedCash || 0).toFixed(2),
      actualCashFormatted:
        typeof shift.actualCash === 'number' ? shift.actualCash.toFixed(2) : undefined,
      differenceFormatted:
        typeof shift.difference === 'number' ? shift.difference.toFixed(2) : undefined,
      closingNotes: shift.consolidationNotes || undefined,
    };
  }

  buildAnalyticsTableData(params: {
    reportTitle: string;
    reportSubtitle: string;
    columns: string[];
    rows: string[][];
    kpis?: { label: string; value: string }[];
    company?: TenantDto | null;
    branch?: BranchDto | null;
  }): AnalyticsTablePrintData {
    return {
      company: {
        legalName: params.company?.legalName || 'Empresa',
        nit: params.company?.nitOrTaxId ?? null,
        logoUrl: params.company?.logoUrl ?? null,
      },
      branch: {
        name: params.branch?.name || 'Sucursal Principal',
        address: params.branch?.address ?? null,
        phone: params.branch?.phone ?? null,
        currency: params.branch?.currency ?? 'BOB',
      },
      currency: resolveCurrencySymbol(params.branch?.currency),
      reportTitle: params.reportTitle,
      reportSubtitle: params.reportSubtitle,
      generatedAt: new Date().toLocaleString('es-BO'),
      footerMessage: 'Reporte emitido desde el Centro de Reportería.',
      kpis: params.kpis,
      columns: params.columns,
      rows: params.rows,
    };
  }

  async printDocument(
    template: ReportTemplate,
    context: Record<string, unknown>,
    title: string
  ): Promise<void> {
    const fullHtml = this.buildGenericHtmlDocument(template, context, title);
    return this.printRawHtmlDocument(fullHtml);
  }

  /**
   * Construye el documento HTML completo listo para impresión o previsualización.
   */
  buildFullHtmlDocument(template: ReportTemplate, data: SalesReceiptPrintData): string {
    const pageRule = this.getExactPageCss(template.paperFormat);
    const bodyContent = this.interpolateTemplate(template, data);

    return `<!DOCTYPE html>
<html>
<head>
  <meta charset="utf-8">
  <title>Comprobante #${this.escapeHtml(data.ticketNumber)}</title>
  <style>
    ${pageRule}
    ${template.cssStyles || ''}
  </style>
</head>
<body>
  ${bodyContent}
</body>
</html>`;
  }

  /**
   * Despacha impresion por hardware termico ESC/POS si esta configurado y aplica,
   * o realiza impresion silenciosa nativa a traves de un iframe oculto.
   */
  async printReceipt(template: ReportTemplate, data: SalesReceiptPrintData, branchId?: string): Promise<void> {
    if (this.thermalPrinterService) {
      const handledByHardware = await this.thermalPrinterService.tryPrintHardware(template, data, branchId);
      if (handledByHardware) {
        return;
      }
    }

    const fullHtml = this.buildFullHtmlDocument(template, data);
    return this.printRawHtmlDocument(fullHtml);
  }

  private printRawHtmlDocument(fullHtml: string): Promise<void> {
    return new Promise((resolve, reject) => {
      try {
        const iframe = document.createElement('iframe');
        iframe.style.position = 'fixed';
        iframe.style.right = '0';
        iframe.style.bottom = '0';
        iframe.style.width = '0';
        iframe.style.height = '0';
        iframe.style.border = '0';
        iframe.style.visibility = 'hidden';

        document.body.appendChild(iframe);

        const doc = iframe.contentWindow?.document;
        if (!doc) {
          document.body.removeChild(iframe);
          reject(new Error('No se pudo inicializar el contexto de impresión del iframe.'));
          return;
        }

        doc.open();
        doc.write(fullHtml);
        doc.close();

        // Esperar a que los estilos se apliquen
        setTimeout(() => {
          try {
            iframe.contentWindow?.focus();
            iframe.contentWindow?.print();
            resolve();
          } catch (printErr) {
            reject(printErr);
          } finally {
            setTimeout(() => {
              if (document.body.contains(iframe)) {
                document.body.removeChild(iframe);
              }
            }, 1000);
          }
        }, 250);
      } catch (err) {
        reject(err);
      }
    });
  }
}
