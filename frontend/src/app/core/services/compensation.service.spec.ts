import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { CompensationService } from './compensation.service';

describe('CompensationService (TASK-1061 / TASK-1071)', () => {
  let service: CompensationService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [CompensationService, provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(CompensationService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('gestiona catálogo de políticas reutilizables y asignaciones históricas por colaborador', () => {
    service.listCatalogPolicies(true).subscribe();
    const catGet = httpMock.expectOne('/api/v1/compensation/policies/catalog?activeOnly=true');
    expect(catGet.request.method).toBe('GET');
    catGet.flush([]);

    service
      .createCatalogPolicy({
        name: 'Coach 40% Sesiones Efectivas',
        compensationMode: 'SUBSCRIPTION_SESSION_SHARE',
        rateAmount: 40,
        config: { sessionValuationBasis: 'EFFECTIVE_ATTENDANCES' },
      })
      .subscribe();
    const catPost = httpMock.expectOne('/api/v1/compensation/policies/catalog');
    expect(catPost.request.method).toBe('POST');
    catPost.flush({});

    service.listAssignments('staff-1', true).subscribe();
    const assignGet = httpMock.expectOne('/api/v1/compensation/assignments?includeHistory=true&staffMemberId=staff-1');
    expect(assignGet.request.method).toBe('GET');
    assignGet.flush([]);

    service
      .assignPolicy({
        branchId: 'branch-1',
        staffMemberId: 'staff-1',
        policyId: 'pol-1',
      })
      .subscribe();
    const assignPost = httpMock.expectOne('/api/v1/compensation/assignments');
    expect(assignPost.request.method).toBe('POST');
    assignPost.flush({});
  });

  it('evalúa asistencia con filtro de franja, crea corte con bonos/descuentos y consulta detalle guardado', () => {
    service
      .evaluateStaff({
        branchId: 'branch-1',
        staffMemberId: 'staff-1',
        from: '2026-12-01',
        to: '2026-12-15',
        timeRangeLabel: '08:00 - 10:00',
      })
      .subscribe((snap) => {
        expect(snap.validAttendancesCount).toBe(14);
        expect(snap.suggestedAmount).toBe(280);
      });
    const evalGet = httpMock.expectOne(
      '/api/v1/compensation/evaluate?staffMemberId=staff-1&from=2026-12-01&to=2026-12-15&branchId=branch-1&timeRangeLabel=08:00%20-%2010:00'
    );
    expect(evalGet.request.method).toBe('GET');
    evalGet.flush({
      staffMemberId: 'staff-1',
      validAttendancesCount: 14,
      suggestedAmount: 280,
      lines: [],
    });

    service
      .createSettlementBatch({
        branchId: 'branch-1',
        staffMemberId: 'staff-1',
        periodFrom: '2026-12-01',
        periodTo: '2026-12-15',
        markAsPaid: false,
        manualLines: [
          { itemType: 'MANUAL_BONUS', concept: 'Bono puntualidad', amount: 50 },
          { itemType: 'MANUAL_DEDUCTION', concept: 'Adelanto', amount: 20 },
        ],
      })
      .subscribe();
    const createReq = httpMock.expectOne('/api/v1/compensation/settlements');
    expect(createReq.request.method).toBe('POST');
    createReq.flush({ id: 'batch-1', status: 'APPROVED' });

    service.getSettlementBatch('batch-1').subscribe();
    expect(httpMock.expectOne('/api/v1/compensation/settlements/batch-1').request.method).toBe('GET');

    service.paySettlement('batch-1').subscribe();
    expect(httpMock.expectOne('/api/v1/compensation/settlements/batch-1/pay').request.method).toBe('PATCH');

    service.voidSettlement('batch-1').subscribe();
    expect(httpMock.expectOne('/api/v1/compensation/settlements/batch-1/void').request.method).toBe('PATCH');
  });
});
