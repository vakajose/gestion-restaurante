import { ComponentFixture, TestBed } from '@angular/core/testing';
import { CounterEntry } from '../../../core/models/counter.models';
import { CounterCountFormComponent } from './counter-count-form.component';

describe('CounterCountFormComponent', () => {
  let fixture: ComponentFixture<CounterCountFormComponent>;

  const entry = (code: string, quantity: number | null = null): CounterEntry => ({
    itemId: `id-${code}`,
    code,
    name: `Producto ${code}`,
    unit: 'UND',
    quantity,
    zeroReason: '',
  });
  const el = (testId: string) => fixture.nativeElement.querySelector(`[data-testid="${testId}"]`) as HTMLElement | null;
  const type = async (testId: string, value: string) => {
    const input = el(testId) as HTMLInputElement;
    input.value = value;
    input.dispatchEvent(new Event('input'));
    await fixture.whenStable();
  };

  const render = async (entries: CounterEntry[], requireZeroReason = true) => {
    fixture = TestBed.createComponent(CounterCountFormComponent);
    fixture.componentRef.setInput('entries', entries);
    fixture.componentRef.setInput('requireZeroReason', requireZeroReason);
    await fixture.whenStable();
  };

  it('cuenta cuántos productos faltan anotar', async () => {
    await render([entry('A'), entry('B')]);
    expect(el('counter-progress')?.textContent).toContain('0 de 2');

    await type('counter-qty-A', '5');

    expect(el('counter-progress')?.textContent).toContain('1 de 2');
    expect(fixture.componentInstance.entries()[0].quantity).toBe(5);
  });

  it('pide el motivo solo cuando se anota cero, y sin él el producto no cuenta', async () => {
    await render([entry('A')]);
    expect(el('counter-reason-A')).toBeNull();

    await type('counter-qty-A', '0');
    expect(el('counter-progress')?.textContent).toContain('0 de 1');

    await type('counter-reason-A', 'Se rompieron');
    expect(el('counter-progress')?.textContent).toContain('1 de 1');
    expect(fixture.componentInstance.entries()[0].zeroReason).toBe('Se rompieron');
  });

  it('al verificar no pide motivo por un cero', async () => {
    await render([entry('A', 0)], false);

    expect(el('counter-reason-A')).toBeNull();
    expect(el('counter-progress')?.textContent).toContain('1 de 1');
  });

  it('pagina los mostradores grandes y permite buscar', async () => {
    await render(Array.from({ length: 12 }, (_, i) => entry(`P${i + 1}`)));
    expect(el('counter-qty-P1')).not.toBeNull();
    expect(el('counter-qty-P12')).toBeNull();

    await type('counter-search', 'P12');

    expect(el('counter-qty-P12')).not.toBeNull();
    expect(el('counter-qty-P1')).toBeNull();
  });
});
