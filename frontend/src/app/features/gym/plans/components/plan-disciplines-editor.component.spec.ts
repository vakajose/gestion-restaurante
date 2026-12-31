import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { beforeEach, describe, expect, it } from 'vitest';

import { PlanDisciplinesEditorComponent } from './plan-disciplines-editor.component';

describe('Disciplinas y reparto del plan (TASK-1125)', () => {
  let fixture: ComponentFixture<PlanDisciplinesEditorComponent>;
  let editor: PlanDisciplinesEditorComponent;
  let http: HttpTestingController;

  const catalog = [
    { id: 'cf', name: 'CrossFit', branchId: 'b-1' },
    { id: 'gym', name: 'Musculación', branchId: 'b-1' },
    { id: 'yoga', name: 'Yoga', branchId: null },
  ];

  function open(planId: string | null, planBranchId: string | null, saved: unknown[] = []) {
    fixture = TestBed.createComponent(PlanDisciplinesEditorComponent);
    editor = fixture.componentInstance;
    fixture.componentRef.setInput('planId', planId);
    fixture.componentRef.setInput('planBranchId', planBranchId);
    fixture.componentRef.setInput('branchId', 'b-1');
    fixture.detectChanges();
    http.expectOne((r) => r.url === '/api/v1/scheduling/disciplines').flush(catalog);
    http.expectOne((r) => r.url === '/api/v1/scheduling/spaces').flush([]);
    if (planId) {
      http.expectOne(`/api/v1/subscription-plans/${planId}/disciplines`).flush(saved);
    }
    fixture.detectChanges();
  }

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
  });

  const el = (testId: string) => fixture.nativeElement.querySelector(`[data-testid="${testId}"]`) as HTMLElement;
  const click = (testId: string) => {
    el(testId).click();
    fixture.detectChanges();
  };
  const warnings = () =>
    http
      .match('/api/v1/compensation/discipline-warnings')
      .filter((r) => !r.cancelled)
      .forEach((r) => r.flush([]));

  it('reparte por igual al agregar disciplinas y muestra el total', () => {
    open(null, 'b-1');

    click('add-discipline-btn');
    click('add-discipline-btn');
    click('add-discipline-btn');
    warnings();

    expect(editor.items().map((d) => d.revenueWeightPct)).toEqual([33.34, 33.33, 33.33]);
    expect(el('weights-total').textContent).toContain('100 %');
    expect(editor.error()).toBeNull();
  });

  it('no deja guardar un reparto que no suma 100 %', () => {
    open(null, 'b-1');
    click('add-discipline-btn');

    editor.patch(0, { revenueWeightPct: 90 });
    warnings();

    expect(editor.error()).toBe('El reparto entre disciplinas debe sumar 100 %.');
  });

  it('en planes de varias sucursales solo ofrece las disciplinas comunes', () => {
    open(null, null);

    click('add-discipline-btn');
    warnings();

    expect(editor.items().map((d) => d.disciplineId)).toEqual(['yoga']);
  });

  it('guarda el orden como prioridad y no toca el plan si nada cambió', () => {
    open('plan-1', 'b-1', [
      { disciplineId: 'cf', scheduleMode: 'OPEN', dailyLimit: 1, revenueWeightPct: 70 },
      { disciplineId: 'gym', scheduleMode: 'OPEN', revenueWeightPct: 30 },
    ]);
    warnings();
    editor.save('plan-1').subscribe();
    http.expectNone('/api/v1/subscription-plans/plan-1/disciplines');

    click('discipline-up-1');
    warnings();
    editor.save('plan-1').subscribe();

    const request = http.expectOne('/api/v1/subscription-plans/plan-1/disciplines');
    expect(request.request.body.map((d: { disciplineId: string }) => d.disciplineId)).toEqual(['gym', 'cf']);
  });

  it('muestra los avisos del reparto', () => {
    open(null, 'b-1');
    click('add-discipline-btn');

    http.expectOne('/api/v1/compensation/discipline-warnings').flush(['CrossFit tiene parte del reparto y ningún colaborador.']);
    fixture.detectChanges();

    expect(el('discipline-warnings').textContent).toContain('ningún colaborador');
  });
});
