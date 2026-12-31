import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { SchedulingService } from './scheduling.service';

describe('SchedulingService (TASK-1060)', () => {
  let service: SchedulingService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [SchedulingService, provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(SchedulingService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('consulta calendario con filtros y guarda suplencias u ocurrencias puntuales', () => {
    service
      .getCalendar({
        branchId: 'branch-1',
        from: '2026-12-14',
        to: '2026-12-20',
        disciplineId: 'disc-1',
      })
      .subscribe((rows) => {
        expect(rows.length).toBe(1);
        expect(rows[0].coverageStatusLabel).toBe('Programado');
      });

    const calReq = httpMock.expectOne(
      '/api/v1/scheduling/calendar?from=2026-12-14&to=2026-12-20&branchId=branch-1&disciplineId=disc-1'
    );
    expect(calReq.request.method).toBe('GET');
    calReq.flush([
      {
        shiftKey: 'tpl-1:2026-12-14',
        branchId: 'branch-1',
        title: 'Sala Mañana',
        shiftDate: '2026-12-14',
        startTime: '06:00:00',
        endTime: '10:00:00',
        disciplineId: 'disc-1',
        disciplineName: 'Musculación Abierta',
        disciplineColor: '#0EA5E9',
        disciplineMode: 'OPEN_AREA',
        isDefaultOpen: true,
        coverageStatus: 'SCHEDULED',
        coverageStatusLabel: 'Programado',
        hasOverlap: false,
        overlappingCount: 0,
        overlapReasons: [],
        adHoc: false,
      },
    ]);

    service
      .upsertOccurrence({
        branchId: 'branch-1',
        templateId: 'tpl-1',
        shiftDate: '2026-12-15',
        assignedStaffId: 'staff-2',
        coverageStatus: 'SUBSTITUTED',
        notes: 'Suplencia por viaje',
      })
      .subscribe((saved) => {
        expect(saved.coverageStatus).toBe('SUBSTITUTED');
      });

    const occReq = httpMock.expectOne('/api/v1/scheduling/occurrences');
    expect(occReq.request.method).toBe('POST');
    occReq.flush({
      shiftKey: 'tpl-1:2026-12-15',
      occurrenceId: 'occ-1',
      branchId: 'branch-1',
      title: 'Sala Mañana',
      shiftDate: '2026-12-15',
      startTime: '06:00:00',
      endTime: '10:00:00',
      disciplineId: 'disc-1',
      disciplineName: 'Musculación Abierta',
      disciplineColor: '#0EA5E9',
      disciplineMode: 'OPEN_AREA',
      isDefaultOpen: true,
      assignedStaffId: 'staff-2',
      coverageStatus: 'SUBSTITUTED',
      coverageStatusLabel: 'Suplencia',
      hasOverlap: false,
      overlappingCount: 0,
      overlapReasons: [],
      adHoc: false,
    });
  });

  it('administra disciplinas, salones y plantillas de turno con impacto de ciclo de vida', () => {
    service.listDisciplines('branch-1', 'ACTIVE').subscribe();
    httpMock.expectOne('/api/v1/scheduling/disciplines?branchId=branch-1&status=ACTIVE').flush([]);

    service
      .createSpace({ branchId: 'branch-1', name: 'Salón A', capacity: 25 })
      .subscribe((space) => expect(space.name).toBe('Salón A'));
    const spaceReq = httpMock.expectOne('/api/v1/scheduling/spaces');
    expect(spaceReq.request.method).toBe('POST');
    spaceReq.flush({
      id: 'space-1',
      tenantId: 't-1',
      branchId: 'branch-1',
      name: 'Salón A',
      capacity: 25,
      status: 'ACTIVE',
      statusLabel: 'Activo',
    });

    service.getTemplateLifecycleImpact('tpl-1', 'DELETE').subscribe((impact) => {
      expect(impact.canProceed).toBe(true);
    });
    const impactReq = httpMock.expectOne('/api/v1/scheduling/templates/tpl-1/lifecycle-impact?action=DELETE');
    expect(impactReq.request.method).toBe('GET');
    impactReq.flush({
      entityType: 'SHIFT_TEMPLATE',
      entityId: 'tpl-1',
      entityName: 'Turno Mañana',
      action: 'DELETE',
      canProceed: true,
      blockers: [],
      strictDependents: [],
      compatibleDependents: [],
      warnings: [],
      availableResolutions: [],
      hasLinkedInventory: false,
    });
  });
});
