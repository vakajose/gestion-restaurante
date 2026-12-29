import { TestBed } from '@angular/core/testing';
import { ThermalPrinterService } from './thermal-printer.service';
import { ReportTemplate, SalesReceiptPrintData } from './reporting.models';

describe('ThermalPrinterService', () => {
  let service: ThermalPrinterService;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({});
    service = TestBed.inject(ThermalPrinterService);
  });

  afterEach(() => {
    localStorage.clear();
  });

  it('imprime vía Bluetooth usando el contenido real de la plantilla personalizada y no el layout hardcodeado', async () => {
    const writtenChunks: Uint8Array[] = [];
    const mockCharacteristic = {
      properties: { writeWithoutResponse: true },
      writeValueWithoutResponse: vi.fn(async (buf: BufferSource) => {
        writtenChunks.push(new Uint8Array(buf as ArrayBuffer));
      }),
    };

    const mockDevice = {
      name: 'Printer-58mm',
      gatt: {
        connected: true,
        connect: vi.fn(),
      },
    };

    (service as unknown as { bluetoothCharacteristic: unknown; bluetoothDevice: unknown }).bluetoothCharacteristic =
      mockCharacteristic;
    (service as unknown as { bluetoothDevice: unknown }).bluetoothDevice = mockDevice;
    service.updateConfig({ mode: 'WEB_BLUETOOTH', fallbackToBrowser: false });

    const customTemplate: ReportTemplate = {
      id: 'custom-1',
      code: 'CUSTOM_58',
      name: 'Mi Ticket 58mm',
      moduleCode: 'POS',
      reportType: 'SALES_RECEIPT',
      paperFormat: 'ROLL_58MM',
      stylePreset: 'DETAILED',
      htmlTemplate:
        '<div class="receipt">' +
        '<div class="center bold brand-name">{{company.legalName}}</div>' +
        '<div class="center doc-title">{{docTitle}}</div>' +
        '<div class="divider"></div>' +
        '<div class="meta-row"><span>Ticket:</span><span class="bold">#{{ticketNumber}}</span></div>' +
        '<table class="items-table"><tbody>{{#each items}}<tr><td>{{quantity}}x {{name}}</td><td class="right">{{totalFormatted}}</td></tr>{{/each}}</tbody></table>' +
        '<table class="totals-table"><tr><td>Subtotal:</td><td class="right">{{currency}} {{subtotalFormatted}}</td></tr><tr><td class="bold">TOTAL:</td><td class="right bold">{{currency}} {{totalFormatted}}</td></tr></table>' +
        '<div class="footer-msg center">{{footerMessage}}</div>' +
        '</div>',
      cssStyles: '',
      visualConfig: JSON.stringify({
        title: 'TICKET PERSONALIZADO',
        footerMessage: 'Pie Customizado',
        showCashier: false,
        showModality: false,
        showCustomer: false,
      }),
      isSystemPreset: false,
      isActive: true,
    };

    const data: SalesReceiptPrintData = {
      brandName: 'Punto de sabor',
      companyName: 'Punto de sabor',
      branchName: 'Casa Matriz',
      company: { legalName: 'Punto de sabor' },
      branch: { name: 'Casa Matriz', currency: 'BOB' },
      currency: 'Bs.',
      ticketNumber: 'T-1011',
      issuedAt: '9/12/2026',
      cashierName: 'admin',
      modalityLabel: 'En Mesa',
      customerName: 'Consumidor Final',
      items: [{ name: 'Bife Chorizo', quantity: 1, unitPrice: 65, total: 65 }],
      subtotal: 65,
      total: 65,
      paymentMethod: 'EFECTIVO',
    };

    const handled = await service.tryPrintHardware(customTemplate, data);
    expect(handled).toBe(true);
    expect(writtenChunks.length).toBeGreaterThan(0);

    const totalBytes = writtenChunks.reduce((sum, c) => sum + c.length, 0);
    const merged = new Uint8Array(totalBytes);
    let offset = 0;
    for (const chunk of writtenChunks) {
      merged.set(chunk, offset);
      offset += chunk.length;
    }
    const decoded = new TextDecoder('ascii').decode(merged);

    expect(decoded).toContain('TICKET PERSONALIZADO');
    expect(decoded).toContain('1x Bife Chorizo');
    expect(decoded).toContain('Pie Customizado');
    expect(decoded).not.toContain('Cajero:');
    expect(decoded).not.toContain('Casa Matriz');
    expect(decoded).not.toContain('Gracias por su compra!');
  });

  it('reconecta automáticamente GATT cuando la impresora Bluetooth se desconectó entre ventas', async () => {
    const writtenChunks: Uint8Array[] = [];
    const freshCharacteristic = {
      properties: { writeWithoutResponse: true },
      writeValueWithoutResponse: vi.fn(async (buf: BufferSource) => {
        writtenChunks.push(new Uint8Array(buf as ArrayBuffer));
      }),
    };
    const mockDevice = {
      name: 'Printer-58mm',
      gatt: {
        connected: false,
        connect: vi.fn(async () => {
          mockDevice.gatt.connected = true;
          return {
            getPrimaryServices: async () => [
              {
                getCharacteristics: async () => [freshCharacteristic],
              },
            ],
          };
        }),
      },
    };

    (service as unknown as { bluetoothDevice: unknown; bluetoothCharacteristic: unknown }).bluetoothDevice =
      mockDevice;
    (service as unknown as { bluetoothCharacteristic: unknown }).bluetoothCharacteristic = {
      writeValueWithoutResponse: vi.fn(async () => {
        throw new Error('GATT Server is disconnected');
      }),
    };
    service.updateConfig({ mode: 'WEB_BLUETOOTH', fallbackToBrowser: false });

    const tpl: ReportTemplate = {
      id: 't1',
      code: 'T1',
      name: 'T1',
      moduleCode: 'POS',
      reportType: 'SALES_RECEIPT',
      paperFormat: 'ROLL_58MM',
      stylePreset: 'MINIMALIST',
      htmlTemplate: '<div class="receipt"><div class="center">OK #{{ticketNumber}}</div></div>',
      cssStyles: '',
      isSystemPreset: false,
      isActive: true,
    };

    const handled = await service.tryPrintHardware(tpl, {
      ticketNumber: '99',
      items: [],
      total: 10,
      paymentMethod: 'EFECTIVO',
    });

    expect(handled).toBe(true);
    expect(mockDevice.gatt.connect).toHaveBeenCalled();
    expect(freshCharacteristic.writeValueWithoutResponse).toHaveBeenCalled();
  });
});
