import { Injectable } from '@angular/core';
import { PaperFormat, SalesReceiptPrintData, StylePreset } from './reporting.models';

export interface EscPosEncodeOptions {
  paperFormat: PaperFormat;
  stylePreset?: StylePreset;
  openCashDrawer?: boolean;
  feedLines?: number;
}

/**
 * Codificador ESC/POS puro (cero dependencias externas) para impresoras termicas de 58mm y 80mm.
 */
@Injectable({
  providedIn: 'root',
})
export class EscPosEncoderService {
  private static readonly ESC = 0x1b;
  private static readonly GS = 0x1d;

  encodeSalesReceipt(data: SalesReceiptPrintData, options: EscPosEncodeOptions): Uint8Array {
    const cols = options.paperFormat === 'ROLL_58MM' ? 32 : 48;
    const isMinimal = options.stylePreset === 'MINIMALIST';
    const bytes: number[] = [];

    // Inicializar impresora (ESC @) + tabla de caracteres estandar
    bytes.push(EscPosEncoderService.ESC, 0x40);

    // Encabezado centrado
    this.pushAlign(bytes, 1);
    this.pushBold(bytes, true);
    this.pushLine(bytes, this.normalizeText(data.brandName || 'TECTON'), cols);
    this.pushBold(bytes, false);

    if (!isMinimal && data.companyName) {
      this.pushLine(bytes, this.normalizeText(data.companyName), cols);
    }
    this.pushLine(bytes, this.normalizeText(data.branchName || 'Sucursal Principal'), cols);
    this.pushSeparator(bytes, cols);

    // Metadatos izquierda
    this.pushAlign(bytes, 0);
    this.pushTwoColumns(bytes, 'Ticket:', `#${this.normalizeText(String(data.ticketNumber ?? ''))}`, cols);
    this.pushTwoColumns(bytes, 'Fecha:', this.normalizeText(data.issuedAt || ''), cols);
    if (!isMinimal && data.cashierName) {
      this.pushTwoColumns(bytes, 'Cajero:', this.normalizeText(data.cashierName), cols);
    }
    if (!isMinimal && data.modalityLabel) {
      this.pushTwoColumns(bytes, 'Modalidad:', this.normalizeText(data.modalityLabel), cols);
    }
    this.pushTwoColumns(bytes, 'Cliente:', this.normalizeText(data.customerName || 'Consumidor Final'), cols);
    this.pushSeparator(bytes, cols);

    // Detalle de items
    for (const item of data.items || []) {
      const qtyPrefix = `${item.quantity}x `;
      const amountStr = item.total.toFixed(2);
      const itemTitle = this.normalizeText(item.name);
      this.pushTwoColumns(bytes, `${qtyPrefix}${itemTitle}`, amountStr, cols);
      if (!isMinimal && item.notes) {
        this.pushLine(bytes, `  * ${this.normalizeText(item.notes)}`, cols);
      }
    }
    this.pushSeparator(bytes, cols);

    // Subtotal y descuentos
    if (data.discounts && data.discounts.length > 0) {
      if (data.subtotal !== undefined) {
        this.pushTwoColumns(bytes, 'Subtotal:', `Bs. ${data.subtotal.toFixed(2)}`, cols);
      }
      for (const disc of data.discounts) {
        this.pushTwoColumns(bytes, this.normalizeText(disc.label), `-Bs. ${disc.amount.toFixed(2)}`, cols);
      }
    }

    // Total en negrita
    this.pushBold(bytes, true);
    this.pushTwoColumns(bytes, 'TOTAL:', `Bs. ${data.total.toFixed(2)}`, cols);
    this.pushBold(bytes, false);
    this.pushTwoColumns(bytes, 'Pago:', this.normalizeText(data.paymentMethod || 'EFECTIVO'), cols);

    if (!isMinimal && data.notes) {
      this.pushSeparator(bytes, cols);
      this.pushLine(bytes, `Nota: ${this.normalizeText(data.notes)}`, cols);
    }

    this.pushSeparator(bytes, cols);
    this.pushAlign(bytes, 1);
    this.pushLine(bytes, 'Gracias por su compra!', cols);

    // Avance de papel y corte parcial (GS V 66 0)
    const feed = options.feedLines ?? 3;
    for (let i = 0; i < feed; i++) {
      bytes.push(0x0a);
    }
    bytes.push(EscPosEncoderService.GS, 0x56, 0x42, 0x00);

    // Pulso de apertura de gaveta opcional (ESC p 0 25 250)
    if (options.openCashDrawer) {
      bytes.push(EscPosEncoderService.ESC, 0x70, 0x00, 0x19, 0xfa);
    }

    return new Uint8Array(bytes);
  }

  toBase64(bytes: Uint8Array): string {
    if (typeof btoa === 'function') {
      let binary = '';
      for (const byte of bytes) {
        binary += String.fromCharCode(byte);
      }
      return btoa(binary);
    }

    const alphabet = 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/';
    let out = '';
    for (let i = 0; i < bytes.length; i += 3) {
      const b0 = bytes[i];
      const b1 = i + 1 < bytes.length ? bytes[i + 1] : 0;
      const b2 = i + 2 < bytes.length ? bytes[i + 2] : 0;
      const triplet = (b0 << 16) | (b1 << 8) | b2;
      out += alphabet[(triplet >> 18) & 0x3f];
      out += alphabet[(triplet >> 12) & 0x3f];
      out += i + 1 < bytes.length ? alphabet[(triplet >> 6) & 0x3f] : '=';
      out += i + 2 < bytes.length ? alphabet[triplet & 0x3f] : '=';
    }
    return out;
  }

  private pushAlign(bytes: number[], mode: 0 | 1 | 2): void {
    bytes.push(EscPosEncoderService.ESC, 0x61, mode);
  }

  private pushBold(bytes: number[], enabled: boolean): void {
    bytes.push(EscPosEncoderService.ESC, 0x45, enabled ? 1 : 0);
  }

  private pushSeparator(bytes: number[], cols: number): void {
    this.pushLine(bytes, '-'.repeat(cols), cols);
  }

  private pushTwoColumns(bytes: number[], left: string, right: string, cols: number): void {
    const cleanRight = right.slice(0, cols);
    const maxLeft = Math.max(1, cols - cleanRight.length - 1);
    const cleanLeft = left.length > maxLeft ? left.slice(0, maxLeft) : left;
    const spaces = Math.max(1, cols - cleanLeft.length - cleanRight.length);
    this.pushRawAscii(bytes, `${cleanLeft}${' '.repeat(spaces)}${cleanRight}\n`);
  }

  private pushLine(bytes: number[], text: string, cols: number): void {
    const clean = text.trim();
    if (!clean) {
      return;
    }
    let idx = 0;
    while (idx < clean.length) {
      const slice = clean.slice(idx, idx + cols);
      this.pushRawAscii(bytes, `${slice}\n`);
      idx += cols;
    }
  }

  private pushRawAscii(bytes: number[], text: string): void {
    for (let i = 0; i < text.length; i++) {
      const code = text.charCodeAt(i);
      bytes.push(code <= 0x7f ? code : 0x3f);
    }
  }

  private normalizeText(input: string): string {
    return (input || '')
      .normalize('NFD')
      .replace(/[\u0300-\u036f]/g, '')
      .replace(/[^\x20-\x7E]/g, ' ')
      .replace(/\s+/g, ' ')
      .trim();
  }
}
