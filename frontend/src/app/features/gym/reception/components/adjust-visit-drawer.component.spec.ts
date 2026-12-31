import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { beforeEach, describe, expect, it } from 'vitest';

import { AdjustVisitDrawerComponent } from './adjust-visit-drawer.component';
import { VisitReview } from '../../../../core/models/attribution.models';

describe('Ajustar disciplinas de un ingreso (TASK-1125)', () => {
  let fixture: ComponentFixture<AdjustVisitDrawerComponent>;
  let http: HttpTestingController;
  let done: number;

  const visit: VisitReview = {
    attendanceId: 'att-1',
    checkedInAt: '2026-12-31T11:00:00Z',
    source: 'PREFERRED_SCHEDULE',
    disciplineIds: ['cf'],
    options: [
      { disciplineId: 'cf', name: 'CrossFit' },
      { disciplineId: 'gym', name: 'Musculación' },
    ],
    adjustable: true,
    paid: false,
  };

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(AdjustVisitDrawerComponent);
    done = 0;
    fixture.componentInstance.saved.subscribe(() => done++);
    fixture.componentRef.setInput('visit', visit);
    fixture.componentRef.setInput('memberName', 'Ana Soto');
    fixture.detectChanges();
  });

  const el = (testId: string) => fixture.nativeElement.querySelector(`[data-testid="${testId}"]`) as HTMLElement;
  const click = (testId: string) => {
    el(testId).click();
    fixture.detectChanges();
  };

  it('dice por qué se asignó y guarda las disciplinas marcadas', () => {
    expect(fixture.nativeElement.textContent).toContain('coincide con su horario habitual');

    click('visit-discipline-gym');
    click('save-visit-adjustment-btn');
    const request = http.expectOne('/api/v1/compensation/attributions/att-1');
    request.flush(null);

    expect(request.request.body).toEqual({ disciplineIds: ['cf', 'gym'], notes: null });
    expect(done).toBe(1);
  });

  it('vuelve al cálculo automático quitando el ajuste', () => {
    fixture.componentRef.setInput('visit', { ...visit, source: 'OPERATOR_OVERRIDE' });
    fixture.detectChanges();

    click('revert-visit-adjustment-btn');

    expect(http.expectOne('/api/v1/compensation/attributions/att-1').request.body.disciplineIds).toEqual([]);
  });

  it('avisa que un ingreso de un período pagado no se puede cambiar', () => {
    fixture.componentRef.setInput('visit', { ...visit, source: 'OPERATOR_OVERRIDE', paid: true });
    fixture.detectChanges();

    expect(el('visit-paid-notice').textContent).toContain('período ya pagado');
    expect((el('visit-discipline-gym') as HTMLInputElement).disabled).toBe(true);
    expect((el('save-visit-adjustment-btn') as HTMLButtonElement).disabled).toBe(true);
    expect(el('revert-visit-adjustment-btn')).toBeNull();
  });

  it('pide al menos una disciplina para guardar', () => {
    click('visit-discipline-cf');

    expect((el('save-visit-adjustment-btn') as HTMLButtonElement).disabled).toBe(true);
  });
});
