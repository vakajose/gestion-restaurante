import { TestBed } from '@angular/core/testing';
import { ReportPrintService } from './report-print.service';
import { ReportTemplate, SalesReceiptPrintData } from './reporting.models';
import { OrderDto } from '../models/pos.models';

describe('ReportPrintService', () => {
  let service: ReportPrintService;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [ReportPrintService],
    });
    service = TestBed.inject(ReportPrintService);
  });

  it('debe crearse correctamente', () => {
    expect(service).toBeTruthy();
  });

  describe('escapeHtml y sanitizeHtml', () => {
    it('debe escapar caracteres peligrosos para prevenir XSS', () => {
      const malicious = '<script>alert("hack")</script>&<img src="x" onerror="evil()"/>';
      const escaped = service.escapeHtml(malicious);

      expect(escaped).not.toContain('<script>');
      expect(escaped).toContain('&lt;script&gt;');
      expect(escaped).toContain('&amp;');
      expect(escaped).toContain('&quot;');
    });

    it('debe sanitizar tags script, iframe y eventos inline en HTML', () => {
      const rawHtml = `
        <div>
          <script>alert(1)</script>
          <iframe src="evil.com"></iframe>
          <button onclick="steal()">Click</button>
          <a href="javascript:void(0)">Link</a>
          <span>Válido</span>
        </div>
      `;
      const sanitized = service.sanitizeHtml(rawHtml);

      expect(sanitized).not.toContain('<script');
      expect(sanitized).not.toContain('<iframe');
      expect(sanitized).not.toContain('onclick=');
      expect(sanitized).not.toContain('javascript:');
      expect(sanitized).toContain('<span>Válido</span>');
    });
  });

  describe('getExactPageCss', () => {
    it('debe emitir @page exacto para ROLL_58MM', () => {
      const css = service.getExactPageCss('ROLL_58MM');
      expect(css).toContain('size: 58mm auto;');
      expect(css).toContain('margin: 1.5mm;');
    });

    it('debe emitir @page exacto para ROLL_80MM', () => {
      const css = service.getExactPageCss('ROLL_80MM');
      expect(css).toContain('size: 80mm auto;');
      expect(css).toContain('margin: 2mm;');
    });

    it('debe emitir @page exacto para LETTER', () => {
      const css = service.getExactPageCss('LETTER');
      expect(css).toContain('size: letter;');
      expect(css).toContain('margin: 12mm;');
    });
  });

  describe('interpolateTemplate', () => {
    const mockTemplate80: ReportTemplate = {
      id: 'tpl-1',
      code: 'POS_80_TEST',
      name: 'Ticket Test 80mm',
      moduleCode: 'POS',
      reportType: 'SALES_RECEIPT',
      paperFormat: 'ROLL_80MM',
      stylePreset: 'DETAILED',
      htmlTemplate: `
        <div class="ticket">
          <h1>{{brandName}}</h1>
          <p>Tck: #{{ticketNumber}} - {{branchName}}</p>
          <p>Cliente: {{customerName}} | Atendido: {{cashierName}}</p>
          <table>{{itemsRows}}</table>
          <p>Subtotal: {{subtotal}} | Total: {{total}}</p>
          <p>Pago: {{paymentMethod}}</p>
          {{notes}}
        </div>
      `,
      cssStyles: '@page { size: 80mm auto; }',
      isSystemPreset: true,
      isActive: true,
    };

    const mockData: SalesReceiptPrintData = {
      brandName: 'Restaurante El Gaucho <script>evil()</script>',
      branchName: 'Sucursal Central',
      ticketNumber: '1024',
      issuedAt: '2026-11-20 18:30',
      cashierName: 'Juan Pérez',
      modalityLabel: 'Mesa 4',
      customerName: 'Carlos <img src=x onerror=alert(1)>',
      items: [
        { name: 'Hamburguesa Especial', quantity: 2, unitPrice: 35.0, total: 70.0 },
        { name: 'Gaseosa 500ml', quantity: 1, unitPrice: 10.0, total: 10.0 },
      ],
      subtotal: 80.0,
      total: 80.0,
      paymentMethod: 'EFECTIVO',
      notes: 'Sin cebolla <script>drop()</script>',
    };

    it('debe interpolar correctamente todos los placeholders escapando datos de usuario', () => {
      const rendered = service.interpolateTemplate(mockTemplate80, mockData);

      expect(rendered).toContain('Restaurante El Gaucho');
      expect(rendered).not.toContain('<script>evil()</script>');
      expect(rendered).toContain('#1024');
      expect(rendered).toContain('Carlos &lt;img');
      expect(rendered).not.toContain('onerror=alert(1)');
      expect(rendered).toContain('2x Hamburguesa Especial');
      expect(rendered).toContain('80.00');
      expect(rendered).toContain('EFECTIVO');
      expect(rendered).toContain('Sin cebolla');
      expect(rendered).not.toContain('<script>drop()</script>');
    });

    it('expone notesText seguro en contexto además de {{{notes}}}', () => {
      const tplWithNotesText: ReportTemplate = {
        ...mockTemplate80,
        htmlTemplate: '<div>Obs: {{notesText}}</div>',
      };
      const rendered = service.interpolateTemplate(tplWithNotesText, mockData);
      expect(rendered).toContain('Obs: Sin cebolla');
      expect(rendered).not.toContain('<script>');
    });

    it('debe construir el documento HTML completo con estilos y @page', () => {
      const fullDoc = service.buildFullHtmlDocument(mockTemplate80, mockData);

      expect(fullDoc).toContain('<!DOCTYPE html>');
      expect(fullDoc).toContain('@page { size: 80mm auto; margin: 2mm; }');
      expect(fullDoc).toContain('Restaurante El Gaucho');
    });
  });

  describe('buildSalesReceiptData', () => {
    it('debe mapear un OrderDto a SalesReceiptPrintData con branding y desglose de descuentos', () => {
      const mockOrder = {
        id: 'ord-123',
        branchId: 'b-1',
        ticketNumber: '105',
        orderStatus: 'PAID',
        paymentMethod: 'CASH',
        totalAmount: 90,
        subtotalBeforeDiscounts: 110,
        itemDiscountsTotal: 10,
        orderDiscountAmount: 10,
        appliedRuleIds: 'RULE-COMBO-PROMO',
        customerName: 'María Pérez',
        cashierName: 'Cajero 1',
        createdAt: '2026-11-20T20:00:00.000Z',
        items: [
          {
            dishName: 'Hamburguesa Triple',
            quantity: 2,
            unitPrice: 50,
            subtotal: 90,
            discountAmount: 10,
            discountType: 'PERCENTAGE',
            discountValue: 10,
          },
          {
            dishName: 'Gaseosa',
            quantity: 1,
            unitPrice: 10,
            subtotal: 10,
            discountAmount: 0,
          },
        ],
      } as unknown as OrderDto;

      const result = service.buildSalesReceiptData(mockOrder, {
        brandName: 'Mi Restaurante Gourmet',
        branchName: 'Sucursal Norte',
        companyName: 'Holding Gastronómico',
      });

      expect(result.brandName).toBe('Mi Restaurante Gourmet');
      expect(result.branchName).toBe('Sucursal Norte');
      expect(result.ticketNumber).toBe('105');
      expect(result.customerName).toBe('María Pérez');
      expect(result.items.length).toBe(2);
      expect(result.total).toBe(90);
      expect(result.subtotal).toBe(110);
      expect(result.discounts?.length).toBe(2);
      expect(result.discounts?.[0].label).toContain('Desc. Hamburguesa Triple (10%)');
      expect(result.discounts?.[0].amount).toBe(10);
      expect(result.discounts?.[1].label).toContain('RULE-COMBO-PROMO');
      expect(result.discounts?.[1].amount).toBe(10);
    });

    it('debe formatear desglose legible cuando la orden tiene pagos mixtos (TASK-1002)', () => {
      const mixedOrder = {
        id: 'ord-mix-1',
        branchId: 'b-1',
        ticketNumber: 'T-202',
        orderStatus: 'PAID',
        paymentMethod: 'MIXED',
        payments: [
          { paymentMethod: 'CASH', amount: 40 },
          { paymentMethod: 'QR', amount: 60 },
        ],
        totalAmount: 100,
        createdAt: '2026-12-08T15:00:00.000Z',
        items: [],
      } as unknown as OrderDto;

      const result = service.buildSalesReceiptData(mixedOrder, { brandName: 'Tecton' });
      expect(result.paymentMethod).toContain('MIXTO');
      expect(result.paymentMethod).toContain('Efectivo Bs. 40.00');
      expect(result.paymentMethod).toContain('QR Bs. 60.00');
    });

    it('hidrata empresa, sucursal, NIT, vuelto y sello de reimpresión y construye ShiftSummary / AnalyticsTable (TASK-1020)', () => {
      const order = {
        id: 'ord-real',
        branchId: 'b-1',
        ticketNumber: 'T-555',
        orderStatus: 'PAID',
        paymentMethod: 'CASH',
        totalAmount: 100,
        amountTendered: 120,
        changeAmount: 20,
        receiptPrintCount: 2,
        createdAt: '2026-12-09T15:00:00Z',
        items: [{ dishName: 'Mensualidad Gym', quantity: 1, unitPrice: 100, subtotal: 100 }],
      } as unknown as OrderDto;

      const receiptData = service.buildSalesReceiptData(order, {
        company: {
          id: 't-1',
          legalName: 'PowerFit Bolivia S.R.L.',
          nitOrTaxId: '458963021',
          slug: 'powerfit',
          logoUrl: '/uploads/logo-gym.png',
          isActive: true,
          createdAt: '',
          updatedAt: '',
        },
        branch: {
          id: 'b-1',
          tenantId: 't-1',
          name: 'Sede Norte',
          address: 'Av. América #1200',
          phone: '+591 4 4401234',
          currency: 'BOB',
          timezone: 'America/La_Paz',
          isActive: true,
          createdAt: '',
        },
      });

      expect(receiptData.company?.nit).toBe('458963021');
      expect(receiptData.branch?.phone).toBe('+591 4 4401234');
      expect(receiptData.isReprint).toBe(true);
      expect(receiptData.changeAmount).toBe(20);

      const shiftData = service.buildShiftSummaryData({
        id: 'shift-abc12345',
        tenantId: 't-1',
        branchId: 'b-1',
        openedBy: 'u-1',
        openedByName: 'Cajero Mario',
        openedAt: '2026-12-09T08:00:00Z',
        initialCash: 200,
        totalCashSales: 500,
        totalCardSales: 100,
        totalOtherSales: 150,
        totalCashExpenses: 50,
        expectedCash: 650,
        status: 'OPEN',
        salesByPaymentMethod: { CASH: 500, QR: 150, CARD: 100, TRANSFER: 0 },
      });
      expect(shiftData.shiftCode).toBe('SHIFT-AB');
      expect(shiftData.expectedCashFormatted).toBe('650.00');

      const analyticsData = service.buildAnalyticsTableData({
        reportTitle: 'Reporte de Accesos',
        reportSubtitle: 'Hoy',
        columns: ['Socio', 'Estado'],
        rows: [['Carlos', 'GRANTED']],
        kpis: [{ label: 'Total', value: '1' }],
      });
      expect(analyticsData.columns).toEqual(['Socio', 'Estado']);
      expect(analyticsData.kpis?.[0].value).toBe('1');
    });
  });
});
