import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { vi } from 'vitest';
import { ReportsComponent, buildPrintableReportHtml } from './reports.component';
import { ReportsService } from '../../core/services/reports.service';
import { CoachesService } from '../../core/services/coaches.service';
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
            decision: 'GRANTED',
            checkedInAt: '2026-12-08T18:10:00Z',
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
            ingredientId: 'ing-1',
            ingredientName: 'Proteína Whey 1kg',
            unitOfMeasure: 'UNIT',
            currentQuantity: 2,
            averageUnitCost: 220,
            totalValue: 440,
            minStockAlert: 5,
            isLowStock: true,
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
        { provide: CoachesService, useValue: { listCoaches: vi.fn().mockReturnValue(of([])) } },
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
});
