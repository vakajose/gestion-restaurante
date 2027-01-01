import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { CounterCountDto, CounterCountLineDto } from '../../../core/models/counter.models';
import { CashShiftDto } from '../../../core/models/finance.models';
import { CounterService } from '../../../core/services/counter.service';
import { CounterTabComponent } from './counter-tab.component';

describe('CounterTabComponent', () => {
  let fixture: ComponentFixture<CounterTabComponent>;
  let service: Record<string, ReturnType<typeof vi.fn>>;

  const line = (extra: Partial<CounterCountLineDto> = {}): CounterCountLineDto => ({
    itemId: 'item-1',
    code: 'SODA',
    name: 'Soda',
    unit: 'UND',
    openingQuantity: 10,
    openingDifference: null,
    countedQuantity: null,
    zeroReason: null,
    expectedQuantity: null,
    difference: null,
    ...extra,
  });
  const count = (verifiedAt: string | null, lines = [line()]): CounterCountDto => ({
    shiftId: 'shift-1',
    counterName: 'Mostrador',
    shiftStatus: 'OPEN',
    verifiedAt,
    lines,
  });
  const el = (testId: string) => fixture.nativeElement.querySelector(`[data-testid="${testId}"]`) as HTMLElement | null;
  const click = async (testId: string) => {
    (el(testId)!.querySelector('button') as HTMLButtonElement).click();
    await fixture.whenStable();
  };

  const render = async (loaded: CounterCountDto) => {
    service = { get: vi.fn().mockReturnValue(of(loaded)), verify: vi.fn(), saveCount: vi.fn() };
    TestBed.configureTestingModule({ providers: [{ provide: CounterService, useValue: service }] });
    fixture = TestBed.createComponent(CounterTabComponent);
    fixture.componentRef.setInput('shift', { id: 'shift-1', status: 'OPEN' } as CashShiftDto);
    await fixture.whenStable();
  };

  it('pide verificar el mostrador y envía lo corregido', async () => {
    await render(count(null));
    const verified = count('2026-12-31T12:00:00Z', [line({ openingQuantity: 9, openingDifference: -1 })]);
    service['verify'].mockReturnValue(of(verified));
    const emitted = vi.fn();
    fixture.componentInstance.verified.subscribe(emitted);

    const input = el('counter-qty-SODA') as HTMLInputElement;
    expect(input.value).toBe('10');
    input.value = '9';
    input.dispatchEvent(new Event('input'));
    await fixture.whenStable();
    await click('btn-verify-counter');

    expect(service['verify']).toHaveBeenCalledWith('shift-1', [{ itemId: 'item-1', quantity: 9, zeroReason: undefined }]);
    expect(emitted).toHaveBeenCalled();
    expect(el('counter-verified')).not.toBeNull();
    expect(el('counter-line-SODA')?.textContent).toContain('-1');
  });

  it('una vez verificado solo muestra lo anotado', async () => {
    await render(count('2026-12-31T12:00:00Z'));

    expect(el('btn-verify-counter')).toBeNull();
    expect(el('counter-qty-SODA')).toBeNull();
    expect(el('counter-line-SODA')?.textContent).toContain('10');
  });

  it('avisa cuando no se puede cargar el mostrador', async () => {
    await render(count(null));
    service['get'].mockReturnValue(throwError(() => new Error('sin conexión')));

    fixture.componentRef.setInput('shift', { id: 'shift-2', status: 'OPEN' } as CashShiftDto);
    await fixture.whenStable();

    expect(el('counter-error')).not.toBeNull();
  });
});
