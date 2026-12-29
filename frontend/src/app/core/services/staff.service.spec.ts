import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { StaffService } from './staff.service';

describe('StaffService (TASK-1061)', () => {
  let service: StaffService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [StaffService, provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(StaffService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('consulta directorio de colaboradores con filtros y crea nuevo registro', () => {
    service
      .listStaff({
        branchId: 'branch-1',
        status: 'ACTIVE',
        category: 'COACH',
        engagementType: 'INTERNAL',
      })
      .subscribe((rows) => {
        expect(rows.length).toBe(1);
        expect(rows[0].fullName).toBe('Valeria Rojas');
      });

    const getReq = httpMock.expectOne(
      '/api/v1/staff?branchId=branch-1&status=ACTIVE&category=COACH&engagementType=INTERNAL'
    );
    expect(getReq.request.method).toBe('GET');
    getReq.flush([
      {
        id: 'staff-1',
        tenantId: 't-1',
        branchId: 'branch-1',
        fullName: 'Valeria Rojas',
        staffCategory: 'COACH',
        staffCategoryLabel: 'Instructor / Coach',
        engagementType: 'INTERNAL',
        engagementTypeLabel: 'Personal interno',
        status: 'ACTIVE',
        statusLabel: 'Activo',
      },
    ]);

    service
      .createStaffMember({
        branchId: 'branch-1',
        fullName: 'Carlos Méndez',
        staffCategory: 'RECEPTIONIST',
        engagementType: 'INTERNAL',
      })
      .subscribe();
    const postReq = httpMock.expectOne('/api/v1/staff');
    expect(postReq.request.method).toBe('POST');
    postReq.flush({});
  });

  it('actualiza estado, evalúa impacto y archiva colaborador', () => {
    service.updateStatus('staff-1', 'INACTIVE').subscribe();
    const patchReq = httpMock.expectOne('/api/v1/staff/staff-1/status');
    expect(patchReq.request.method).toBe('PATCH');
    expect(patchReq.request.body).toEqual({ status: 'INACTIVE' });
    patchReq.flush({});

    service.getLifecycleImpact('staff-1', 'DELETE').subscribe();
    const impactReq = httpMock.expectOne('/api/v1/staff/staff-1/lifecycle-impact?action=DELETE');
    expect(impactReq.request.method).toBe('GET');
    impactReq.flush({ entityId: 'staff-1', canProceed: true });

    service.archiveStaffMember('staff-1').subscribe();
    const delReq = httpMock.expectOne('/api/v1/staff/staff-1');
    expect(delReq.request.method).toBe('DELETE');
    delReq.flush(null);
  });
});
