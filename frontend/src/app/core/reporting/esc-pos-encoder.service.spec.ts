import { TestBed } from '@angular/core/testing';
import { EscPosEncoderService } from './esc-pos-encoder.service';
import { SalesReceiptPrintData } from './reporting.models';

describe('EscPosEncoderService (TASK-803 / PB-008)', () => {
  let service: EscPosEncoderService;

  const sampleData: SalesReceiptPrintData = {
    brandName: 'Tecton Bistro',
    companyName: 'Bistro S.R.L.',
    branchName: 'Casa Matriz',
    ticketNumber: '0042',
    issuedAt: '21/11/2026 12:30',
    cashierName: 'María',
    modalityLabel: 'Mesa 4',
    customerName: 'Consumidor Final',
    items: [
      { name: 'Hamburguesa Clásica', quantity: 2, unitPrice: 35, total: 70 },
    ],
    subtotal: 70,
    discounts: [{ label: 'Promo Mediodía', amount: 10 }],
    total: 60,
    paymentMethod: 'EFECTIVO',
    notes: 'Sin cebolla',
  };

  beforeEach(() => {
    TestBed.configureTestingModule({});
    service = TestBed.inject(EscPosEncoderService);
  });

  it('debe codificar secuencia ESC/POS válida con INIT (0x1B 0x40), corte parcial (0x1D 0x56 0x42 0x00) y formato 80mm/58mm', () => {
    const bytes80 = service.encodeSalesReceipt(sampleData, {
      paperFormat: 'ROLL_80MM',
      stylePreset: 'DETAILED',
      openCashDrawer: false,
    });

    expect(bytes80[0]).toBe(0x1b);
    expect(bytes80[1]).toBe(0x40);
    // Termina en GS V 66 0 (partial cut)
    expect(bytes80.slice(-4)).toEqual(new Uint8Array([0x1d, 0x56, 0x42, 0x00]));

    const text80 = new TextDecoder('ascii').decode(bytes80);
    expect(text80).toContain('Tecton Bistro');
    expect(text80).toContain('#0042');
    expect(text80).toContain('Hamburguesa Clasica');
    expect(text80).toContain('Bs. 60.00');

    const bytes58 = service.encodeSalesReceipt(sampleData, {
      paperFormat: 'ROLL_58MM',
      stylePreset: 'MINIMALIST',
      openCashDrawer: true,
    });
    // Con gaveta activa termina en ESC p 0 25 250
    expect(bytes58.slice(-5)).toEqual(new Uint8Array([0x1b, 0x70, 0x00, 0x19, 0xfa]));

    const b64 = service.toBase64(bytes58);
    expect(b64.length).toBeGreaterThan(20);
  });

  it('debe codificar fielmente una plantilla personalizada HTML (encabezado, columnas, descuentos y pie exactos)', () => {
    const renderedCustomHtml = `
      <div class="receipt">
        <div class="header-block">
          <div class="center bold brand-name">Punto de sabor</div>
          <div class="center doc-title">TICKET DE VENTA</div>
          <div class="divider"></div>
        </div>
        <div class="meta-block">
          <div class="meta-row"><span>Ticket:</span><span class="bold">#T-1011</span></div>
          <div class="meta-row"><span>Fecha:</span><span>9/12/2026, 6:23:09 p. m.</span></div>
          <div class="divider"></div>
        </div>
        <table class="items-table">
          <thead><tr><th align="left">Cant / Ítem</th><th align="right">Total</th></tr></thead>
          <tbody>
            <tr><td>1x Bife Chorizo a la Carta</td><td class="right">65.00</td></tr>
            <tr><td>1x Bife con huevo</td><td class="right">20.00</td></tr>
            <tr><td>1x Chuleta de Res</td><td class="right">20.00</td></tr>
          </tbody>
        </table>
        <div class="divider"></div>
        <table class="totals-table">
          <tr><td>Subtotal:</td><td class="right">Bs. 105.00</td></tr>
          <tr><td class="bold total-title">TOTAL:</td><td class="right bold total-amount">Bs. 105.00</td></tr>
        </table>
        <div class="divider"></div>
        <div class="payments-block">
          <div class="meta-row"><span>Pago:</span><span class="bold">EFECTIVO</span></div>
        </div>
        <div class="footer-msg center">Vuelva pronto!</div>
      </div>
    `;

    const bytes = service.encodeHtmlReceipt(renderedCustomHtml, {
      paperFormat: 'ROLL_58MM',
      stylePreset: 'DETAILED',
      openCashDrawer: false,
    });

    const text = new TextDecoder('ascii').decode(bytes);
    expect(text).toContain('TICKET DE VENTA');
    expect(text).toContain('#T-1011');
    expect(text).toContain('Subtotal:');
    expect(text).toContain('1x Bife Chorizo a la Carta 65.00');
    expect(text).toContain('Vuelva pronto!');
    // No debe inyectar campos ocultos ni mensajes hardcodeados que la plantilla no incluye
    expect(text).not.toContain('Cajero:');
    expect(text).not.toContain('Modalidad:');
    expect(text).not.toContain('Casa Matriz');
    expect(text).not.toContain('Gracias por su compra!');
  });

  it('alinea columnas P.U. y Total en tablas 80mm detalladas de 3 columnas', () => {
    const html80 = `
      <div class="receipt">
        <table class="items-table">
          <thead><tr><th>Cant / Descripción</th><th align="right">P.U.</th><th align="right">Total</th></tr></thead>
          <tbody>
            <tr><td>2x Hamburguesa</td><td class="right">35.00</td><td class="right">70.00</td></tr>
            <tr><td>1x Jugo</td><td class="right">5.00</td><td class="right">5.00</td></tr>
          </tbody>
        </table>
      </div>
    `;
    const bytes = service.encodeHtmlReceipt(html80, {
      paperFormat: 'ROLL_80MM',
      stylePreset: 'DETAILED',
    });
    const text = new TextDecoder('ascii').decode(bytes);
    const lines = text.split('\n');
    const rawRow1 = lines.find((l) => l.includes('2x Hamburguesa')) || '';
    const rawRow2 = lines.find((l) => l.includes('1x Jugo')) || '';
    const row1 = rawRow1.slice(rawRow1.indexOf('2x Hamburguesa'));
    const row2 = rawRow2.slice(rawRow2.indexOf('1x Jugo'));
    expect(row1.length).toBe(48);
    expect(row2.length).toBe(48);
    expect(row1.indexOf('35.00') + '35.00'.length).toBe(row2.indexOf('5.00') + '5.00'.length);
  });

  it('parsea HTML en documento inerte sin ejecutar scripts ni handlers inline y omite script/img/svg', () => {
    const maliciousHtml = `
      <div class="receipt">
        <script>window.__xssExecuted = true;</script>
        <img src="x" onerror="window.__xssExecuted = true" />
        <svg onload="window.__xssExecuted = true"><text>ignored</text></svg>
        <div class="center">Ticket Seguro</div>
      </div>
    `;
    const bytes = service.encodeHtmlReceipt(maliciousHtml, {
      paperFormat: 'ROLL_80MM',
      stylePreset: 'MINIMALIST',
      openCashDrawer: false,
    });
    const text = new TextDecoder('ascii').decode(bytes);
    expect(text).toContain('Ticket Seguro');
    expect(text).not.toContain('__xssExecuted');
    expect(text).not.toContain('ignored');
    expect((window as unknown as Record<string, unknown>)['__xssExecuted']).toBeUndefined();
  });
});
