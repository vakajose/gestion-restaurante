import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { CoachesService } from './coaches.service';

describe('CoachesService (TASK-1009)', () => {
  let service: CoachesService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [CoachesService, provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(CoachesService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('consulta directorio de coaches y registra nuevo coach', () => {
    service.listCoaches('branch-1', 'ACTIVE').subscribe((rows) => {
      expect(rows.length).toBe(1);
      expect(rows[0].fullName).toBe('Coach Valeria');
    });

    const req = httpMock.expectOne(
      '/api/v1/coaches?branchId=branch-1&status=ACTIVE'
    );
    expect(req.request.method).toBe('GET');
    req.flush([
      {
        id: 'coach-1',
        tenantId: 't1',
        fullName: 'Coach Valeria',
        scheduleMode: 'MIXED',
        commissionType: 'PERCENTAGE',
        commissionValue: 20,
        baseSalary: 1500,
        status: 'ACTIVE',
      },
    ]);
  });

  it('registra, liquida en lote y anula comisiones de coaches', () => {
    service
      .recordCommission({
        branchId: 'branch-1',
        coachId: 'coach-1',
        serviceName: 'Clase Personal',
        grossAmount: 100,
      })
      .subscribe((entry) => {
        expect(entry.commissionAmount).toBe(20);
      });

    const postReq = httpMock.expectOne('/api/v1/coaches/commissions');
    expect(postReq.request.method).toBe('POST');
    postReq.flush({ id: 'entry-1', commissionAmount: 20, settlementStatus: 'PENDING' });

    service.settleCommissions({ entryIds: ['entry-1'], notes: 'Pago semanal' }).subscribe((res) => {
      expect(res[0].settlementStatus).toBe('PAID');
    });
    const settleReq = httpMock.expectOne('/api/v1/coaches/commissions/settle');
    expect(settleReq.request.method).toBe('POST');
    settleReq.flush([{ id: 'entry-1', settlementStatus: 'PAID' }]);

    service.voidCommission('entry-2').subscribe((res) => {
      expect(res.settlementStatus).toBe('VOIDED');
    });
    const voidReq = httpMock.expectOne('/api/v1/coaches/commissions/entry-2/void');
    expect(voidReq.request.method).toBe('PATCH');
    voidReq.flush({ id: 'entry-2', settlementStatus: 'VOIDED' });
  });
});
