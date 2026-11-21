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
});
