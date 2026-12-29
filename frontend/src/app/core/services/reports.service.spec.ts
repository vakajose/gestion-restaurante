import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ReportsService } from './reports.service';

describe('ReportsService (TASK-1009)', () => {
  let service: ReportsService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [ReportsService, provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(ReportsService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('consulta reportes interactivos de accesos, comisiones de coaches y stock', () => {
    service.getAccessReport('b-1', '2026-12-01', '2026-12-08').subscribe((res) => {
      expect(res.totalCheckIns).toBe(42);
    });
    const accessReq = httpMock.expectOne(
      '/api/v1/reports/access?branchId=b-1&from=2026-12-01&to=2026-12-08'
    );
    expect(accessReq.request.method).toBe('GET');
    accessReq.flush({
      fromDate: '2026-12-01',
      toDate: '2026-12-08',
      timezone: 'America/La_Paz',
      totalCheckIns: 42,
      grantedCount: 38,
      graceCount: 2,
      deniedCount: 2,
      offlineCount: 0,
      uniqueMembers: 20,
      dailySeries: [],
      hourlyDistribution: [],
      recentLogs: [],
    });

    service.getCoachCommissionsReport('b-1', 'coach-1', '2026-12-01', '2026-12-08').subscribe((res) => {
      expect(res.pendingCommissionAmount).toBe(150);
    });
    const commReq = httpMock.expectOne(
      '/api/v1/reports/coach-commissions?branchId=b-1&coachId=coach-1&from=2026-12-01&to=2026-12-08'
    );
    commReq.flush({
      fromDate: '2026-12-01',
      toDate: '2026-12-08',
      totalEntries: 3,
      totalGrossAmount: 750,
      totalCommissionAmount: 150,
      pendingCommissionAmount: 150,
      paidCommissionAmount: 0,
      byCoach: [],
      entries: [],
    });

    service.getStockReport('b-1', true).subscribe((res) => {
      expect(res.lowStockCount).toBe(4);
    });
    const stockReq = httpMock.expectOne(
      '/api/v1/reports/stock?branchId=b-1&lowStockOnly=true'
    );
    stockReq.flush({
      branchId: 'b-1',
      totalItems: 10,
      healthyCount: 6,
      lowStockCount: 4,
      outOfStockCount: 1,
      totalInventoryValue: 1200,
      items: [],
    });
  });

  it('envía filtros opcionales de socio, franja horaria y estado en getAccessReport', () => {
    service
      .getAccessReport('b-1', '2026-12-01', '2026-12-08', {
        customerId: 'cust-99',
        fromHour: 8,
        toHour: 12,
        decision: 'DENIED',
      })
      .subscribe((res) => {
        expect(res.deniedCount).toBe(3);
      });

    const req = httpMock.expectOne(
      '/api/v1/reports/access?branchId=b-1&from=2026-12-01&to=2026-12-08&customerId=cust-99&fromHour=8&toHour=12&decision=DENIED'
    );
    expect(req.request.method).toBe('GET');
    req.flush({
      fromDate: '2026-12-01',
      toDate: '2026-12-08',
      timezone: 'America/La_Paz',
      totalCheckIns: 3,
      grantedCount: 0,
      graceCount: 0,
      deniedCount: 3,
      offlineCount: 0,
      uniqueMembers: 1,
      dailySeries: [],
      hourlyDistribution: [],
      recentLogs: [],
    });
  });

  it('consulta reportes de inventario consolidado, lotes duales y movimientos valorizados (PB-100)', () => {
    service
      .getStockReport({
        branchId: 'b-1',
        categoryId: 'cat-1',
        itemNature: 'MERCHANDISE',
        lowStockOnly: false,
        consolidated: true,
      })
      .subscribe((res) => {
        expect(res.consolidated).toBe(true);
      });
    const stockReq = httpMock.expectOne(
      '/api/v1/reports/stock?categoryId=cat-1&itemNature=MERCHANDISE&lowStockOnly=false&consolidated=true'
    );
    expect(stockReq.request.method).toBe('GET');
    stockReq.flush({
      branchId: null,
      totalItems: 5,
      healthyCount: 5,
      lowStockCount: 0,
      outOfStockCount: 0,
      totalInventoryValue: 500,
      items: [],
      consolidated: true,
    });

    service
      .getInventoryLotsReport({
        branchId: 'b-1',
        expiringWithinDays: 30,
        expiredOnly: false,
      })
      .subscribe((res) => {
        expect(res.totalActiveLots).toBe(2);
      });
    const lotsReq = httpMock.expectOne(
      '/api/v1/reports/inventory-lots?branchId=b-1&expiringWithinDays=30'
    );
    expect(lotsReq.request.method).toBe('GET');
    lotsReq.flush({
      branchId: 'b-1',
      totalActiveLots: 2,
      expiredLotsCount: 0,
      expiredValue: 0,
      expiringSoonCount: 1,
      expiringSoonValue: 120,
      totalLotValuation: 400,
      totalWacValuation: 390,
      lots: [],
    });

    service
      .getInventoryMovementsReport({
        branchId: 'b-1',
        from: '2026-12-01',
        to: '2026-12-15',
        movementReason: 'EXPIRED_WRITE_OFF',
      })
      .subscribe((res) => {
        expect(res.wasteAndExpiredTotalValue).toBe(80);
      });
    const movReq = httpMock.expectOne(
      '/api/v1/reports/inventory-movements?branchId=b-1&from=2026-12-01&to=2026-12-15&movementReason=EXPIRED_WRITE_OFF'
    );
    expect(movReq.request.method).toBe('GET');
    movReq.flush({
      branchId: 'b-1',
      fromInclusive: '2026-12-01T04:00:00Z',
      toExclusive: '2026-12-16T04:00:00Z',
      purchasesTotalValue: 0,
      posSalesTotalValue: 0,
      operationalConsumptionTotalValue: 0,
      wasteAndExpiredTotalValue: 80,
      countAdjustmentNetValue: 0,
      otherTotalValue: 0,
      movements: [],
    });
  });
});
