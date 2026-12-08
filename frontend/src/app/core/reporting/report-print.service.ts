import { Injectable, inject } from '@angular/core';
import {
  PaperFormat,
  ReceiptDiscountPrintData,
  ReceiptItemPrintData,
  ReportTemplate,
  SalesReceiptPrintData,
} from './reporting.models';
import { OrderDto } from '../models/pos.models';
import { ThermalPrinterService } from './thermal-printer.service';

export const FALLBACK_POS_RECEIPT_TEMPLATE: ReportTemplate = {
  id: 'a0000000-0000-0000-0000-000000000001',
  code: 'POS_RECEIPT_80MM_MINIMAL',
  name: 'Ticket POS 80mm Compacto (Ahorrador)',
  moduleCode: 'POS',
  reportType: 'SALES_RECEIPT',
  paperFormat: 'ROLL_80MM',
  stylePreset: 'MINIMALIST',
  htmlTemplate: '<div class="receipt"><div class="center bold brand-name">{{brandName}}</div><div class="center branch-name">{{branchName}}</div><div class="divider"></div><div class="meta-row"><span>Ticket:</span> <span class="bold">#{{ticketNumber}}</span></div><div class="meta-row"><span>Fecha:</span> <span>{{issuedAt}}</span></div><div class="meta-row"><span>Cliente:</span> <span>{{customerName}}</span></div><div class="divider"></div><table class="items-table"><thead><tr><th align="left">Cant Item</th><th align="right">Total</th></tr></thead><tbody>{{itemsRows}}</tbody></table><div class="divider"></div><table class="totals-table">{{discountsRows}}<tr><td class="bold">TOTAL:</td><td class="right bold">Bs. {{total}}</td></tr><tr><td>Pago:</td><td class="right">{{paymentMethod}}</td></tr></table><div class="divider"></div><div class="center footer-msg">¡Gracias por su compra!</div></div>',
  cssStyles: '@page { size: 80mm auto; margin: 2mm; } body { font-family: \'Courier New\', Courier, monospace; font-size: 11px; line-height: 1.2; margin: 0; padding: 2mm; width: 76mm; color: #000; background: #fff; } .center { text-align: center; } .right { text-align: right; } .bold { font-weight: bold; } .brand-name { font-size: 14px; margin-bottom: 2px; } .branch-name { font-size: 11px; } .divider { border-top: 1px dashed #000; margin: 4px 0; } .meta-row { display: flex; justify-content: space-between; } table { width: 100%; border-collapse: collapse; } td, th { padding: 2px 0; font-size: 11px; } .footer-msg { margin-top: 5px; font-size: 11px; }',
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
    const subtotal = order.subtotalBeforeDiscounts && order.subtotalBeforeDiscounts > 0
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
    if (order.payments && order.payments.length > 1) {
      const breakdown = order.payments
        .map((p) => `${shortLabels[p.paymentMethod] || p.paymentMethod} Bs. ${Number(p.amount).toFixed(2)}`)
        .join(' + ');
      paymentMethod = `MIXTO (${breakdown})`;
    }

    let issuedAt: string;
    try {
      issuedAt = order.createdAt ? new Date(order.createdAt).toLocaleString('es-BO') : new Date().toLocaleString('es-BO');
    } catch {
      issuedAt = order.createdAt || new Date().toISOString();
    }

    return {
      brandName: options.brandName || 'Tecton',
      companyName: options.companyName,
      branchName: options.branchName,
      ticketNumber: order.ticketNumber,
      issuedAt,
      cashierName: order.cashierName || options.cashierName || 'Cajero',
      modalityLabel,
      customerName: order.customerName || 'Consumidor Final',
      items,
      subtotal,
      discounts,
      total: order.totalAmount,
      paymentMethod,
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
   * Interpolador seguro de placeholders en la plantilla HTML.
   */
  interpolateTemplate(template: ReportTemplate, data: SalesReceiptPrintData): string {
    const isDetailed = template.stylePreset === 'DETAILED';
    const itemsHtml = this.renderItemsRows(data.items, template.paperFormat, isDetailed);
    const discountsHtml = this.renderDiscountsRows(data.discounts);

    let notesHtml = '';
    if (data.notes && data.notes.trim()) {
      notesHtml = `<div class="notes-container"><strong>Nota:</strong> ${this.escapeHtml(data.notes.trim())}</div>`;
    }

    const subtotalFormatted = (data.subtotal ?? data.total).toFixed(2);
    const totalFormatted = data.total.toFixed(2);

    const valuesMap: Record<string, string> = {
      brandName: this.escapeHtml(data.brandName || 'RESTAURANTE'),
      companyName: this.escapeHtml(data.companyName || ''),
      branchName: this.escapeHtml(data.branchName || 'Sucursal Principal'),
      ticketNumber: this.escapeHtml(data.ticketNumber),
      issuedAt: this.escapeHtml(data.issuedAt || new Date().toLocaleString()),
      cashierName: this.escapeHtml(data.cashierName || 'Caja'),
      modalityLabel: this.escapeHtml(data.modalityLabel || 'Venta'),
      customerName: this.escapeHtml(data.customerName || 'Consumidor Final'),
      itemsRows: itemsHtml,
      subtotal: subtotalFormatted,
      discountsRows: discountsHtml,
      total: totalFormatted,
      paymentMethod: this.escapeHtml(data.paymentMethod || 'EFECTIVO'),
      notes: notesHtml,
    };

    let result = template.htmlTemplate;
    for (const [key, value] of Object.entries(valuesMap)) {
      const regex = new RegExp(`{{\\s*${key}\\s*}}`, 'g');
      result = result.replace(regex, value);
    }

    return this.sanitizeHtml(result);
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

    return new Promise((resolve, reject) => {
      try {
        const fullHtml = this.buildFullHtmlDocument(template, data);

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
