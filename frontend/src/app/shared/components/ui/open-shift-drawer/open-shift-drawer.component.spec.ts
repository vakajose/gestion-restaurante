import { TestBed } from '@angular/core/testing';
import { OpenShiftDrawerComponent } from './open-shift-drawer.component';

describe('OpenShiftDrawerComponent (BUG-1107)', () => {
  function setup(inputs: Record<string, unknown> = {}) {
    const fixture = TestBed.createComponent(OpenShiftDrawerComponent);
    fixture.componentRef.setInput('isOpen', true);
    Object.entries(inputs).forEach(([k, v]) => fixture.componentRef.setInput(k, v));
    fixture.detectChanges();
    const el = fixture.nativeElement as HTMLElement;
    const confirmed: number[] = [];
    fixture.componentInstance.confirmed.subscribe((v) => confirmed.push(v));
    const input = () => el.querySelector('[data-testid="initial-cash-input"]') as HTMLInputElement;
    const type = (value: string) => {
      input().value = value;
      input().dispatchEvent(new Event('input'));
      fixture.detectChanges();
    };
    const submitBtn = () => el.querySelector('[data-testid="confirm-open-shift-btn"]') as HTMLButtonElement;
    const submit = () => {
      submitBtn().click();
      fixture.detectChanges();
    };
    return { fixture, el, confirmed, input, type, submit, submitBtn };
  }

  it('emite el fondo inicial y no pide ningún menú', () => {
    const { el, confirmed, type, submit } = setup();
    expect(el.querySelector('select')).toBeNull();
    type('350.5');
    submit();
    expect(confirmed).toEqual([350.5]);
  });

  it('no permite abrir con fondo vacío o negativo', () => {
    const { confirmed, type, submit, submitBtn } = setup();
    type('-1');
    expect(submitBtn().disabled).toBe(true);
    submit();
    type('');
    expect(submitBtn().disabled).toBe(true);
    submit();
    expect(confirmed).toEqual([]);
  });

  it('los importes rápidos rellenan el fondo inicial', () => {
    const { fixture, el, confirmed, submit } = setup();
    (el.querySelector('[data-testid="quick-cash-500"]') as HTMLButtonElement).click();
    fixture.detectChanges();
    submit();
    expect(confirmed).toEqual([500]);
  });

  it('informa la jornada definida por administración', () => {
    const { el } = setup({ sessionLabel: 'Lista: Menú Ejecutivo' });
    expect(el.querySelector('[data-testid="preconfigured-session-info"]')?.textContent).toContain('Lista: Menú Ejecutivo');
  });

  it('pide una segunda confirmación si el catálogo está vacío (TASK-627)', () => {
    const { el, confirmed, submit } = setup({ emptyCatalog: true });
    expect(el.querySelector('[data-testid="empty-catalog-warning"]')?.textContent).toContain('sin ningún ítem registrado');
    submit();
    expect(confirmed).toEqual([]);
    submit();
    expect(confirmed).toEqual([200]);
  });

  it('al reabrirse empieza de nuevo con el fondo por defecto', () => {
    const { fixture, input, type } = setup();
    type('999');
    fixture.componentRef.setInput('isOpen', false);
    fixture.detectChanges();
    fixture.componentRef.setInput('isOpen', true);
    fixture.detectChanges();
    expect(fixture.componentInstance.initialCash()).toBe(200);
    expect(input()).toBeTruthy();
  });
});
