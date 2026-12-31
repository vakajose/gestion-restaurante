import { ComponentFixture, TestBed } from '@angular/core/testing';
import { beforeEach, describe, expect, it } from 'vitest';

import { AttributionRuleDrawerComponent } from './attribution-rule-drawer.component';
import { AttributionRule } from '../../../core/models/attribution.models';

describe('Cómo se cuentan los ingresos (TASK-1125)', () => {
  let fixture: ComponentFixture<AttributionRuleDrawerComponent>;
  let saved: AttributionRule[];

  const current: AttributionRule = {
    chain: ['PRIORITY_CASCADE'],
    ordering: 'PLAN_PRIORITY_FIRST',
    preMinutes: 15,
    postMinutes: 15,
    allowCashier: false,
  };

  beforeEach(() => {
    fixture = TestBed.createComponent(AttributionRuleDrawerComponent);
    saved = [];
    fixture.componentInstance.saved.subscribe((rule) => saved.push(rule));
    fixture.componentRef.setInput('rule', current);
    fixture.componentRef.setInput('isOpen', true);
    fixture.detectChanges();
  });

  const el = (testId: string) => fixture.nativeElement.querySelector(`[data-testid="${testId}"]`) as HTMLElement;
  const click = (testId: string) => {
    el(testId).click();
    fixture.detectChanges();
  };

  it('guarda la opción elegida con las tarjetas, sin mostrar códigos', () => {
    click('rule-preset-schedule');
    click('save-attribution-rule-btn');

    expect(saved[0].chain).toEqual(['OPERATOR_OVERRIDE', 'PREFERRED_SCHEDULE_MATCH', 'PRIORITY_CASCADE']);
    expect(fixture.nativeElement.textContent).not.toContain('PRIORITY_CASCADE');
  });

  it('deja el ajuste avanzado cerrado hasta que se pide, y allí se reordenan los pasos', () => {
    expect(el('rule-advanced')).toBeNull();

    click('rule-preset-schedule');
    click('rule-advanced-toggle');
    click('rule-step-up-PRIORITY_CASCADE');
    click('save-attribution-rule-btn');

    expect(saved[0].chain).toEqual(['OPERATOR_OVERRIDE', 'PRIORITY_CASCADE', 'PREFERRED_SCHEDULE_MATCH']);
  });

  it('explica la tolerancia con un ejemplo', () => {
    click('rule-advanced-toggle');

    expect(el('rule-window-example').textContent).toContain('Clase 07:00 → acepta de 06:45 a 07:15');
  });

  it('no deja guardar sin ningún paso', () => {
    click('rule-advanced-toggle');
    click('rule-step-toggle-PRIORITY_CASCADE');

    expect((el('save-attribution-rule-btn') as HTMLButtonElement).disabled).toBe(true);
  });
});
