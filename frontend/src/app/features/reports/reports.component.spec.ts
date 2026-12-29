import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { vi } from 'vitest';
import { ReportsComponent, buildPrintableReportHtml } from './reports.component';
import { ReportsService } from '../../core/services/reports.service';
import { StaffService } from '../../core/services/staff.service';
import { CustomerService } from '../../core/services/customer.service';
import { BranchContextService } from '../../core/services/branch-context.service';
import { ReportingService } from '../../core/reporting/reporting.service';
import { ReportPrintService, FALLBACK_ANALYTICS_TABLE_TEMPLATE } from '../../core/reporting/report-print.service';

describe('ReportsComponent (TASK-1009 / PB-103 Screen-First)', () => {
  const reportsMock = {
    getAccessReport: vi.fn().mockReturnValue(
      of({
        fromDate: '2026-12-01',
        toDate: '2026-12-08',
        timezone: 'America/La_Paz',
        totalCheckIns: 15,
        grantedCount: 12,
        graceCount: 1,
        deniedCount: 2,
        offlineCount: 0,
        uniqueMembers: 10,
        dailySeries: [{ date: '2026-12-08', total: 15, granted: 13, grace: 1, denied: 2 }],
        hourlyDistribution: [{ hour: 18, count: 8 }],
        recentLogs: [
          {
            id: 'log-1',
            tenantId: 't1',
            branchId: 'b1',
            customerName: 'Mateo Morales',
            credentialType: 'QR_CAMERA',
            credentialTypeLabel: 'QR',
            decision: 'GRANTED',
            decisionLabel: 'Permitido',
            checkedInAt: '2026-12-08T18:10:00Z',
          },
          {
            id: 'log-2',
            tenantId: 't1',
            branchId: 'b1',
            customerName: 'Lucía Denegada',
            credentialType: 'CI',
            credentialTypeLabel: 'Carnet (CI)',
            decision: 'DENIED',
            decisionLabel: 'Denegado',
            denialReason: 'NO_SUBSCRIPTIONS',
            denialReasonLabel: 'Sin suscripción vigente',
            checkedInAt: '2026-12-08T18:20:00Z',
          },
        ],
      })
    ),
    getCoachCommissionsReport: vi.fn().mockReturnValue(
      of({
        fromDate: '2026-12-01',
        toDate: '2026-12-08',
        totalEntries: 2,
        totalGrossAmount: 400,
        totalCommissionAmount: 100,
        pendingCommissionAmount: 60,
        paidCommissionAmount: 40,
        byCoach: [
          {
            coachId: 'coach-1',
            coachName: 'Coach Valeria',
            specialty: 'CrossFit',
            entriesCount: 2,
            grossAmount: 400,
            totalCommission: 100,
            pendingCommission: 60,
            paidCommission: 40,
            commissionValue: 25,
          },
        ],
        entries: [],
      })
    ),
    getStockReport: vi.fn().mockReturnValue(
      of({
        branchId: 'b1',
        totalItems: 3,
        healthyCount: 2,
        lowStockCount: 1,
        outOfStockCount: 0,
        totalInventoryValue: 850,
        items: [
          {
            id: 'sb-1',
            inventoryItemId: 'item-1',
            itemCode: 'SUP-001',
            itemName: 'Proteína Whey 1kg',
            unit: 'UNIT',
            currentQuantity: 2,
            averageUnitCost: 220,
            totalValue: 440,
            minStock: 5,
            isLowStock: true,
          },
        ],
      })
    ),
    getInventoryLotsReport: vi.fn().mockReturnValue(
      of({
        branchId: 'b1',
        totalActiveLots: 2,
        expiredLotsCount: 1,
        expiredValue: 220,
        expiringSoonCount: 1,
        expiringSoonValue: 440,
        totalLotValuation: 660,
        totalWacValuation: 640,
        lots: [
          {
            lotId: 'lot-1',
            branchId: 'b1',
            inventoryItemId: 'item-1',
            itemCode: 'SUP-001',
            itemName: 'Proteína Whey 1kg',
            unit: 'UNIT',
            lotCode: 'LOTE-A',
            receivedDate: '2026-10-01',
            expirationDate: '2027-01-15',
            daysToExpiration: 17,
            expirySemaphore: 'WARNING',
            currentQuantity: 2,
            lotUnitCost: 220,
            wacUnitCost: 210,
            lotTotalValue: 440,
            wacTotalValue: 420,
            status: 'ACTIVE',
          },
        ],
      })
    ),
    getInventoryMovementsReport: vi.fn().mockReturnValue(
      of({
        branchId: 'b1',
        fromInclusive: '2026-12-01T04:00:00Z',
        toExclusive: '2026-12-15T04:00:00Z',
        purchasesTotalValue: 1000,
        posSalesTotalValue: 450,
        operationalConsumptionTotalValue: 120,
        wasteAndExpiredTotalValue: 80,
        countAdjustmentNetValue: -20,
        otherTotalValue: 0,
        movements: [
          {
            movementId: 'mov-1',
            branchId: 'b1',
            inventoryItemId: 'item-1',
            itemCode: 'SUP-001',
            itemName: 'Proteína Whey 1kg',
            unit: 'UNIT',
            movementType: 'ADJUSTMENT_OUT',
            movementReason: 'EXPIRED_WRITE_OFF',
            quantity: 1,
            unitCost: 80,
            totalCost: 80,
            balanceQuantity: 5,
            movementDate: '2026-12-05T15:00:00Z',
            notes: 'Lote vencido',
          },
        ],
      })
    ),
  };

  const reportingMock = {
    resolveTemplate: vi.fn().mockReturnValue(of(FALLBACK_ANALYTICS_TABLE_TEMPLATE)),
  };

  const reportPrintMock = {
    buildAnalyticsTableData: vi.fn().mockReturnValue({
      company: { legalName: 'Empresa Test' },
      branch: { name: 'Sucursal Norte' },
      reportTitle: 'Reporte',
      reportSubtitle: 'Hoy',
      generatedAt: '09/12/2026',
      columns: ['Col'],
      rows: [['Val']],
    }),
    printDocument: vi.fn().mockResolvedValue(undefined),
  };

  beforeEach(async () => {
    vi.clearAllMocks();
    await TestBed.configureTestingModule({
      imports: [ReportsComponent],
      providers: [
        provideRouter([]),
        { provide: ReportsService, useValue: reportsMock },
        { provide: StaffService, useValue: { listStaff: vi.fn().mockReturnValue(of([])) } },
        {
          provide: CustomerService,
          useValue: {
            loadDirectory: vi.fn().mockReturnValue(
              of([
                {
                  id: 'cust-1',
                  documentType: 'CI',
                  documentNumber: '8392012',
                  fullName: 'Mateo Morales',
                  status: 'ACTIVE',
                },
              ])
            ),
          },
        },
        {
          provide: BranchContextService,
          useValue: {
            activeBranchId: () => 'b1',
            activeBranch: () => ({ id: 'b1', name: 'Sucursal Norte', timezone: 'America/La_Paz' }),
          },
        },
        { provide: ReportingService, useValue: reportingMock },
        { provide: ReportPrintService, useValue: reportPrintMock },
      ],
    }).compileComponents();
  });

  it('renderiza reporte interactivo Screen-First con gráfico SVG, KPIs y tabla antes de imprimir', () => {
    const fixture = TestBed.createComponent(ReportsComponent);
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('svg')).toBeTruthy();
    expect(fixture.nativeElement.textContent).toContain('Mateo Morales');
    expect(fixture.nativeElement.textContent).toContain('Permitido');
    expect(fixture.nativeElement.textContent).toContain('Sin suscripción vigente');
    expect(fixture.nativeElement.textContent).toContain('Carnet (CI)');
    expect(fixture.nativeElement.querySelector('[data-testid="reports-print-btn"]')).toBeTruthy();

    const coachesTab = fixture.nativeElement.querySelector('[data-testid="reports-tab-coaches"]') as HTMLButtonElement;
    coachesTab.click();
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Coach Valeria');

    const stockTab = fixture.nativeElement.querySelector('[data-testid="reports-tab-stock"]') as HTMLButtonElement;
    stockTab.click();
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Proteína Whey 1kg');
  });

  it('buildPrintableReportHtml escapa valores HTML y refleja la consulta activa en pantalla', () => {
    const html = buildPrintableReportHtml({
      title: 'Reporte de <Accesos>',
      subtitle: 'Sucursal Norte',
      columns: ['Socio', 'Estado'],
      rows: [['Ana <Test>', 'GRANTED']],
    });

    expect(html).toContain('Reporte de &lt;Accesos&gt;');
    expect(html).toContain('Ana &lt;Test&gt;');
    expect(html).not.toContain('<script>');
  });

  it('printActiveReport resuelve REPORTS / ANALYTICS_TABLE y despacha ReportPrintService.printDocument (TASK-1020)', async () => {
    const fixture = TestBed.createComponent(ReportsComponent);
    fixture.detectChanges();

    fixture.componentInstance.printActiveReport();
    await Promise.resolve();

    expect(reportingMock.resolveTemplate).toHaveBeenCalledWith('REPORTS', 'ANALYTICS_TABLE', 'b1');
    expect(reportPrintMock.buildAnalyticsTableData).toHaveBeenCalled();
    expect(reportPrintMock.printDocument).toHaveBeenCalledWith(
      FALLBACK_ANALYTICS_TABLE_TEMPLATE,
      expect.anything(),
      expect.stringContaining('Accesos')
    );
  });

  it('agrupa reportes por módulo, explica cada reporte y filtra accesos por socio, hora y estado', () => {
    const fixture = TestBed.createComponent(ReportsComponent);
    fixture.detectChanges();

    // Agrupación por módulo visible
    expect(fixture.nativeElement.querySelector('[data-testid="reports-module-gym"]')).toBeTruthy();
    expect(fixture.nativeElement.querySelector('[data-testid="reports-module-coaches"]')).toBeTruthy();
    expect(fixture.nativeElement.querySelector('[data-testid="reports-module-inventory"]')).toBeTruthy();

    // Explicación útil en reporte de accesos + gráfico por franja horaria
    const descBanner = fixture.nativeElement.querySelector('[data-testid="reports-active-description"]') as HTMLElement;
    expect(descBanner).toBeTruthy();
    expect(descBanner.textContent).toContain('horas pico');
    expect(fixture.nativeElement.querySelector('[data-testid="reports-hourly-chart"]')).toBeTruthy();

    // Cambiar filtros de hora y estado y validar parámetros despachados a ReportsService
    const fromHourSelect = fixture.nativeElement.querySelector('[data-testid="reports-filter-from-hour"]') as HTMLSelectElement;
    const toHourSelect = fixture.nativeElement.querySelector('[data-testid="reports-filter-to-hour"]') as HTMLSelectElement;
    const decisionSelect = fixture.nativeElement.querySelector('[data-testid="reports-filter-decision"]') as HTMLSelectElement;

    fromHourSelect.value = '8';
    fromHourSelect.dispatchEvent(new Event('change'));
    toHourSelect.value = '18';
    toHourSelect.dispatchEvent(new Event('change'));
    decisionSelect.value = 'DENIED';
    decisionSelect.dispatchEvent(new Event('change'));
    fixture.detectChanges();

    // Seleccionar socio desde componente SearchableSelect
    const customerTrigger = fixture.nativeElement.querySelector('[data-testid="reports-filter-customer-trigger"]') as HTMLButtonElement;
    customerTrigger.click();
    fixture.detectChanges();
    const customerOpt = fixture.nativeElement.querySelector('[data-testid="reports-filter-customer-option-cust-1"]') as HTMLButtonElement;
    customerOpt.click();
    fixture.detectChanges();

    expect(reportsMock.getAccessReport).toHaveBeenLastCalledWith(
      'b1',
      expect.any(String),
      expect.any(String),
      {
        customerId: 'cust-1',
        fromHour: 8,
        toHour: 18,
        decision: 'DENIED',
      }
    );

    // Al cambiar a Stock debe mostrar Existencias y Valorización y habilitar las 3 pestañas de Inventario
    const stockTab = fixture.nativeElement.querySelector('[data-testid="reports-tab-stock"]') as HTMLButtonElement;
    expect(stockTab.textContent).toContain('Existencias y Valorización');
    stockTab.click();
    fixture.detectChanges();
    expect(descBanner.textContent).toContain('valorización');

    // Cambiar a Lotes, Vencimientos y Costos Duales
    const lotsTab = fixture.nativeElement.querySelector('[data-testid="reports-tab-inventory-lots"]') as HTMLButtonElement;
    lotsTab.click();
    fixture.detectChanges();
    expect(reportsMock.getInventoryLotsReport).toHaveBeenCalled();
    const lotsTable = fixture.nativeElement.querySelector('[data-testid="reports-lots-table"]') as HTMLElement;
    expect(lotsTable.textContent).toContain('LOTE-A');
    expect(lotsTable.textContent).toContain('Por vencer');
    expect(lotsTable.textContent).toContain('220.00');
    expect(lotsTable.textContent).toContain('210.00');

    // Cambiar a Movimientos y Mermas
    const movTab = fixture.nativeElement.querySelector('[data-testid="reports-tab-inventory-movements"]') as HTMLButtonElement;
    movTab.click();
    fixture.detectChanges();
    expect(reportsMock.getInventoryMovementsReport).toHaveBeenCalled();
    expect(fixture.nativeElement.querySelector('[data-testid="reports-movements-table"]')?.textContent).toContain('EXPIRED_WRITE_OFF');
  });
});
