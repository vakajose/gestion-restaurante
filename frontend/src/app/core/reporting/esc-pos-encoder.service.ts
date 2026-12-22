import { Injectable } from '@angular/core';
import { PaperFormat, SalesReceiptPrintData, StylePreset } from './reporting.models';

export interface EscPosEncodeOptions {
  paperFormat: PaperFormat;
  stylePreset?: StylePreset;
  openCashDrawer?: boolean;
  feedLines?: number;
  renderedHtml?: string;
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
    if (options.renderedHtml && options.renderedHtml.trim()) {
      return this.encodeHtmlReceipt(options.renderedHtml, options);
    }

    const cols = options.paperFormat === 'ROLL_58MM' ? 32 : 48;
    const isMinimal = options.stylePreset === 'MINIMALIST';
    const bytes: number[] = [];

    // Inicializar impresora (ESC @)
    bytes.push(EscPosEncoderService.ESC, 0x40);

    // Encabezado centrado
    this.pushAlign(bytes, 1);
    this.pushBold(bytes, true);
    this.pushLine(bytes, this.normalizeText(data.brandName || 'TECTON'), cols);
    this.pushBold(bytes, false);

    if (!isMinimal && data.companyName && data.companyName !== data.brandName) {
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
      this.pushTwoColumnsWrapped(bytes, `${qtyPrefix}${itemTitle}`, amountStr, cols);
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

    this.pushCutAndDrawer(bytes, options);
    return new Uint8Array(bytes);
  }

  /**
   * Codifica una plantilla HTML ya interpolada en comandos ESC/POS de 58mm (32 cols) u 80mm (48 cols),
   * respetando secciones, textos personalizados, alineación, negrita, divisores y tablas.
   */
  encodeHtmlReceipt(renderedHtml: string, options: EscPosEncodeOptions): Uint8Array {
    const cols = options.paperFormat === 'ROLL_58MM' ? 32 : 48;
    const bytes: number[] = [];

    // Inicializar impresora (ESC @)
    bytes.push(EscPosEncoderService.ESC, 0x40);

    const root = this.parseHtmlRoot(renderedHtml);
    if (root) {
      this.walkDomNode(root, bytes, cols, false, 0);
    } else {
      const fallbackText = this.normalizeText(renderedHtml.replace(/<[^>]+>/g, ' '));
      if (fallbackText) {
        this.pushLine(bytes, fallbackText, cols);
      }
    }

    this.pushCutAndDrawer(bytes, options);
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

  private pushCutAndDrawer(bytes: number[], options: EscPosEncodeOptions): void {
    const feed = options.feedLines ?? 3;
    for (let i = 0; i < feed; i++) {
      bytes.push(0x0a);
    }
    bytes.push(EscPosEncoderService.GS, 0x56, 0x42, 0x00);

    if (options.openCashDrawer) {
      bytes.push(EscPosEncoderService.ESC, 0x70, 0x00, 0x19, 0xfa);
    }
  }

  private parseHtmlRoot(html: string): Element | null {
    if (typeof DOMParser !== 'undefined') {
      const doc = new DOMParser().parseFromString(html, 'text/html');
      return doc.body;
    }
    if (typeof document === 'undefined') {
      return null;
    }
    const inertDoc = document.implementation.createHTMLDocument('');
    const container = inertDoc.createElement('div');
    container.innerHTML = html;
    return container;
  }

  private walkDomNode(
    el: Element,
    bytes: number[],
    cols: number,
    inheritedBold: boolean,
    inheritedAlign: 0 | 1 | 2
  ): void {
    const tag = el.tagName.toLowerCase();
    if (tag === 'script' || tag === 'style' || tag === 'img' || tag === 'svg') {
      return;
    }

    const classes = new Set(Array.from(el.classList || []).map((c) => c.toLowerCase()));
    if (tag === 'hr' || classes.has('divider')) {
      this.pushAlign(bytes, 0);
      this.pushSeparator(bytes, cols);
      return;
    }

    const align = this.resolveAlign(el, classes, inheritedAlign);
    const isBold = this.resolveBold(el, tag, classes, inheritedBold);

    if (tag === 'table') {
      this.encodeTableElement(el, bytes, cols);
      return;
    }

    // Filas flex de dos columnas (.meta-row, .totals-row, .pay-row)
    if (
      (classes.has('meta-row') || classes.has('totals-row') || classes.has('pay-row')) &&
      el.children.length >= 2
    ) {
      const leftEl = el.children[0];
      const rightEl = el.children[el.children.length - 1];
      const leftText = this.extractInlineText(leftEl);
      const rightText = this.extractInlineText(rightEl);
      if (leftText || rightText) {
        this.pushAlign(bytes, 0);
        if (isBold) this.pushBold(bytes, true);
        this.pushTwoColumnsWrapped(bytes, leftText, rightText, cols);
        if (isBold) this.pushBold(bytes, false);
      }
      return;
    }

    const blockTags = new Set([
      'div',
      'p',
      'h1',
      'h2',
      'h3',
      'h4',
      'h5',
      'h6',
      'li',
      'section',
      'header',
      'footer',
    ]);
    const hasBlockChild = Array.from(el.children).some((child) => {
      const cTag = child.tagName.toLowerCase();
      return blockTags.has(cTag) || cTag === 'table' || cTag === 'hr';
    });

    if (!hasBlockChild && blockTags.has(tag)) {
      const lines = this.extractLinesWithBreaks(el);
      if (lines.length > 0) {
        this.pushAlign(bytes, align);
        if (isBold) this.pushBold(bytes, true);
        for (const line of lines) {
          this.pushLine(bytes, line, cols);
        }
        if (isBold) this.pushBold(bytes, false);
        if (align !== 0) {
          this.pushAlign(bytes, 0);
        }
      }
      return;
    }

    for (const child of Array.from(el.childNodes)) {
      if (child.nodeType === 1) {
        this.walkDomNode(child as Element, bytes, cols, isBold, align);
      } else if (child.nodeType === 3) {
        const text = this.normalizeText(child.textContent || '');
        if (text) {
          this.pushAlign(bytes, align);
          if (isBold) this.pushBold(bytes, true);
          this.pushLine(bytes, text, cols);
          if (isBold) this.pushBold(bytes, false);
          if (align !== 0) {
            this.pushAlign(bytes, 0);
          }
        }
      }
    }
  }

  private encodeTableElement(tableEl: Element, bytes: number[], cols: number): void {
    const rows = Array.from(tableEl.querySelectorAll('tr'));
    if (rows.length > 0) {
      this.pushAlign(bytes, 0);
    }
    for (const row of rows) {
      const cells = Array.from(row.children).filter((c) => {
        const t = c.tagName.toLowerCase();
        return t === 'td' || t === 'th';
      });
      if (cells.length === 0) continue;

      const rowClasses = new Set(Array.from(row.classList || []).map((c) => c.toLowerCase()));
      const rowBold =
        this.resolveBold(row, 'tr', rowClasses, false) ||
        cells.some((c) => {
          const cClasses = new Set(Array.from(c.classList || []).map((cl) => cl.toLowerCase()));
          return (
            this.resolveBold(c, c.tagName.toLowerCase(), cClasses, false) ||
            Boolean(c.querySelector('strong, b, .bold'))
          );
        });

      if (rowBold) this.pushBold(bytes, true);

      if (cells.length === 1) {
        const text = this.extractCellMainText(cells[0]);
        if (text) {
          this.pushLine(bytes, text, cols);
        }
      } else if (cells.length === 2) {
        const leftText = this.extractCellMainText(cells[0]);
        const rightText = this.extractCellMainText(cells[1]);
        this.pushTwoColumnsWrapped(bytes, leftText, rightText, cols);
      } else {
        const leftText = this.extractCellMainText(cells[0]);
        const midText = this.extractCellMainText(cells[cells.length - 2]);
        const rightText = this.extractCellMainText(cells[cells.length - 1]);
        this.pushThreeColumns(bytes, leftText, midText, rightText, cols);
      }

      if (rowBold) this.pushBold(bytes, false);

      // Imprimir notas de ítem si existen dentro de la primera celda
      const noteEls = Array.from(cells[0].querySelectorAll('.item-note'));
      for (const noteEl of noteEls) {
        const noteText = this.normalizeText(noteEl.textContent || '');
        if (noteText) {
          this.pushLine(bytes, `  * ${noteText}`, cols);
        }
      }
    }
  }

  private resolveAlign(
    el: Element,
    classes: Set<string>,
    inherited: 0 | 1 | 2
  ): 0 | 1 | 2 {
    if (classes.has('center') || classes.has('text-center') || classes.has('reprint-banner')) {
      return 1;
    }
    if (classes.has('right') || classes.has('text-right')) {
      return 2;
    }
    if (classes.has('left') || classes.has('text-left')) {
      return 0;
    }
    const attrAlign = (el.getAttribute('align') || '').toLowerCase();
    if (attrAlign === 'center') return 1;
    if (attrAlign === 'right') return 2;
    if (attrAlign === 'left') return 0;

    const styleAttr = (el.getAttribute('style') || '').toLowerCase();
    if (styleAttr.includes('text-align: center') || styleAttr.includes('text-align:center')) return 1;
    if (styleAttr.includes('text-align: right') || styleAttr.includes('text-align:right')) return 2;
    if (styleAttr.includes('text-align: left') || styleAttr.includes('text-align:left')) return 0;

    return inherited;
  }

  private resolveBold(
    el: Element,
    tag: string,
    classes: Set<string>,
    inherited: boolean
  ): boolean {
    if (
      inherited ||
      tag === 'b' ||
      tag === 'strong' ||
      tag === 'th' ||
      tag === 'h1' ||
      tag === 'h2' ||
      tag === 'h3' ||
      classes.has('bold') ||
      classes.has('brand-name') ||
      classes.has('brand-title') ||
      classes.has('doc-title') ||
      classes.has('total-title') ||
      classes.has('total-amount') ||
      classes.has('total-final') ||
      classes.has('reprint-banner') ||
      classes.has('summary-row')
    ) {
      return true;
    }
    const styleAttr = (el.getAttribute('style') || '').toLowerCase();
    return /font-weight\s*:\s*(bold|[789]00)/.test(styleAttr);
  }

  private extractInlineText(el: Element): string {
    return this.normalizeText(el.textContent || '');
  }

  private extractCellMainText(cell: Element): string {
    const clone = cell.cloneNode(true) as Element;
    for (const note of Array.from(clone.querySelectorAll('.item-note'))) {
      note.remove();
    }
    return this.normalizeText(clone.textContent || '');
  }

  private extractLinesWithBreaks(el: Element): string[] {
    const rawHtml = el.innerHTML || '';
    const parts = rawHtml.split(/<br\s*\/?>/gi);
    return parts
      .map((part) => this.normalizeText(part.replace(/<[^>]+>/g, ' ')))
      .filter(Boolean);
  }

  private pushTwoColumnsWrapped(bytes: number[], left: string, right: string, cols: number): void {
    const cleanLeft = left.trim();
    const cleanRight = right.trim().slice(0, cols);
    if (!cleanRight) {
      this.pushLine(bytes, cleanLeft, cols);
      return;
    }
    const maxLeft = Math.max(1, cols - cleanRight.length - 1);
    if (cleanLeft.length <= maxLeft) {
      this.pushTwoColumns(bytes, cleanLeft, cleanRight, cols);
      return;
    }

    // Si la izquierda excede el ancho disponible, envolver sin perder texto y alinear derecha en la última línea
    let idx = 0;
    const chunks: string[] = [];
    while (idx < cleanLeft.length) {
      chunks.push(cleanLeft.slice(idx, idx + maxLeft).trimEnd());
      idx += maxLeft;
    }
    for (let i = 0; i < chunks.length - 1; i++) {
      if (chunks[i]) {
        this.pushLine(bytes, chunks[i], cols);
      }
    }
    const lastChunk = chunks[chunks.length - 1] || '';
    this.pushTwoColumns(bytes, lastChunk, cleanRight, cols);
  }

  private pushThreeColumns(
    bytes: number[],
    left: string,
    mid: string,
    right: string,
    cols: number
  ): void {
    const colW = cols >= 48 ? 8 : 6;
    const cleanMid = mid.trim().slice(0, colW).padStart(colW);
    const cleanRight = right.trim().slice(0, colW).padStart(colW);
    const rightBlock = `${cleanMid} ${cleanRight}`;
    this.pushTwoColumnsWrapped(bytes, left, rightBlock, cols);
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
      .replace(/º/g, 'o.')
      .replace(/[•·]/g, '-')
      .replace(/[—–]/g, '-')
      .replace(/[“”]/g, '"')
      .replace(/[‘’]/g, "'")
      .replace(/¡/g, '')
      .replace(/¿/g, '')
      .normalize('NFD')
      .replace(/[\u0300-\u036f]/g, '')
      .replace(/[^\x20-\x7E]/g, ' ')
      .replace(/\s+/g, ' ')
      .trim();
  }
}
