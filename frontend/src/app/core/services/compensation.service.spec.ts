import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { CompensationService } from './compensation.service';

describe('CompensationService (TASK-1061)', () => {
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

  it('gestiona políticas y evalúa asistencia/cobertura en rango de fechas', () => {
    service.listPolicies('staff-1').subscribe();
    const polGet = httpMock.expectOne('/api/v1/compensation/policies?staffMemberId=staff-1');
    expect(polGet.request.method).toBe('GET');
    polGet.flush([]);

    service
      .upsertPolicy({
        branchId: 'branch-1',
        staffMemberId: 'staff-1',
        compensationMode: 'HOURLY',
        rateAmount: 35,
      })
      .subscribe();
    const polPost = httpMock.expectOne('/api/v1/compensation/policies');
    expect(polPost.request.method).toBe('POST');
    polPost.flush({});

    service
      .evaluateStaff({
        branchId: 'branch-1',
        staffMemberId: 'staff-1',
        from: '2026-12-01',
        to: '2026-12-15',
      })
      .subscribe((snap) => {
        expect(snap.validAttendancesCount).toBe(14);
        expect(snap.suggestedAmount).toBe(280);
      });
    const evalGet = httpMock.expectOne(
      '/api/v1/compensation/evaluate?staffMemberId=staff-1&from=2026-12-01&to=2026-12-15&branchId=branch-1'
    );
    expect(evalGet.request.method).toBe('GET');
    evalGet.flush({
      staffMemberId: 'staff-1',
      validAttendancesCount: 14,
      suggestedAmount: 280,
      lines: [],
    });
  });

  it('crea, edita borrador, aprueba, paga y anula lotes de liquidación', () => {
    service
      .createSettlementBatch({
        branchId: 'branch-1',
        staffMemberId: 'staff-1',
        periodFrom: '2026-12-01',
        periodTo: '2026-12-15',
        manualAdjustment: 25,
      })
      .subscribe();
    const createReq = httpMock.expectOne('/api/v1/compensation/settlements');
    expect(createReq.request.method).toBe('POST');
    createReq.flush({ id: 'batch-1', status: 'DRAFT' });

    service.updateSettlementDraft('batch-1', { manualAdjustment: 50, notes: 'Bono puntualidad' }).subscribe();
    const putReq = httpMock.expectOne('/api/v1/compensation/settlements/batch-1');
    expect(putReq.request.method).toBe('PUT');
    putReq.flush({ id: 'batch-1', status: 'DRAFT' });

    service.approveSettlement('batch-1').subscribe();
    expect(httpMock.expectOne('/api/v1/compensation/settlements/batch-1/approve').request.method).toBe('PATCH');

    service.paySettlement('batch-1').subscribe();
    expect(httpMock.expectOne('/api/v1/compensation/settlements/batch-1/pay').request.method).toBe('PATCH');

    service.voidSettlement('batch-1').subscribe();
    expect(httpMock.expectOne('/api/v1/compensation/settlements/batch-1/void').request.method).toBe('PATCH');
  });
});
