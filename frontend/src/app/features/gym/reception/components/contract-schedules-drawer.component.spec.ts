import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { beforeEach, describe, expect, it } from 'vitest';

import { ContractSchedulesDrawerComponent } from './contract-schedules-drawer.component';

describe('Horarios del contrato (TASK-1125)', () => {
  let fixture: ComponentFixture<ContractSchedulesDrawerComponent>;
  let http: HttpTestingController;

  const contract = { id: 'sub-1', planId: 'plan-1', customerName: 'Ana Soto', planName: 'Combo' };

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(ContractSchedulesDrawerComponent);
    fixture.componentRef.setInput('contract', contract);
    fixture.componentRef.setInput('branchId', 'b-1');
    fixture.detectChanges();
  });

  const el = (testId: string) => fixture.nativeElement.querySelector(`[data-testid="${testId}"]`) as HTMLElement;
  const click = (testId: string) => {
    el(testId).click();
    fixture.detectChanges();
  };

  function answer(planDisciplines: unknown[]) {
    http.expectOne('/api/v1/subscription-plans/plan-1/disciplines').flush(planDisciplines);
    http.expectOne('/api/v1/subscriptions/sub-1/schedules').flush([]);
    http.expectOne((r) => r.url === '/api/v1/scheduling/disciplines').flush([{ id: 'cf', name: 'CrossFit' }]);
    http.expectOne((r) => r.url === '/api/v1/scheduling/templates').flush([]);
    http.expectOne((r) => r.url === '/api/v1/scheduling/spaces').flush([{ id: 'room-1', name: 'Salón Principal' }]);
    fixture.detectChanges();
  }

  it('agrega un horario propio con sus días y lo guarda', () => {
    answer([{ disciplineId: 'cf', scheduleMode: 'REFERENTIAL', revenueWeightPct: 100 }]);
    expect(fixture.nativeElement.textContent).toContain('Sin horario definido');

    click('add-schedule-btn');
    fixture.componentInstance.patch(0, { from: '19:00', to: '20:00' });
    fixture.detectChanges();
    click('schedule-day-0-MON');
    click('save-schedules-btn');

    const request = http.expectOne('/api/v1/subscriptions/sub-1/schedules');
    expect(request.request.method).toBe('PUT');
    expect(request.request.body).toEqual([
      { disciplineId: 'cf', shiftTemplateId: null, from: '19:00', to: '20:00', daysOfWeek: ['MON'], spaceId: null },
    ]);
  });

  it('permite elegir el salón del horario entre los de la sucursal', () => {
    answer([{ disciplineId: 'cf', scheduleMode: 'REFERENTIAL', revenueWeightPct: 100 }]);

    click('add-schedule-btn');

    expect(el('schedule-space-0').textContent).toContain('Salón Principal');
  });

  it('avisa cuando el plan no tiene disciplinas y no ofrece agregar', () => {
    answer([]);

    expect(fixture.nativeElement.textContent).toContain('Este plan no tiene disciplinas configuradas');
    expect(el('add-schedule-btn')).toBeNull();
  });
});
