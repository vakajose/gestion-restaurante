import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { vi } from 'vitest';
import { CounterService } from '../../../core/services/counter.service';
import { NewRequestDrawerComponent } from './new-request-drawer.component';

describe('NewRequestDrawerComponent', () => {
  let fixture: ComponentFixture<NewRequestDrawerComponent>;
  const options = [
    {
      warehouseId: 'store-1',
      name: 'Almacén',
      products: [{ itemId: 'item-1', code: 'SODA', name: 'Soda', unit: 'UND', available: 6 }],
    },
  ];
  const service = { extractionOptions: vi.fn().mockReturnValue(of(options)) };
  const el = (testId: string) => fixture.nativeElement.querySelector(`[data-testid="${testId}"]`) as HTMLElement | null;
  const click = async (testId: string) => {
    const host = el(testId)!;
    ((host.matches('button') ? host : host.querySelector('button')) as HTMLButtonElement).click();
    await fixture.whenStable();
  };
  const type = async (testId: string, value: string) => {
    const input = el(testId) as HTMLInputElement;
    input.value = value;
    input.dispatchEvent(new Event('input'));
    await fixture.whenStable();
  };

  const open = async (hasCounter = true) => {
    TestBed.configureTestingModule({ providers: [{ provide: CounterService, useValue: service }] });
    fixture = TestBed.createComponent(NewRequestDrawerComponent);
    fixture.componentRef.setInput('isOpen', true);
    fixture.componentRef.setInput('branchId', 'branch-1');
    fixture.componentRef.setInput('hasCounter', hasCounter);
    await fixture.whenStable();
  };

  it('pide el tipo y solo ofrece extraer cuando el turno tiene mostrador', async () => {
    await open(false);

    expect(el('request-expense')).not.toBeNull();
    expect(el('request-cancellation')).not.toBeNull();
    expect(el('request-extraction')).toBeNull();
  });

  it('no deja pedir más de lo que hay y envía los productos anotados', async () => {
    await open();
    const sent = vi.fn();
    fixture.componentInstance.extraction.subscribe(sent);
    await click('request-extraction');
    expect(service.extractionOptions).toHaveBeenCalledWith('branch-1');
    const send = () => el('btn-send-extraction')!.querySelector('button') as HTMLButtonElement;

    await type('extraction-qty-SODA', '7');
    expect(send().disabled).toBe(true);

    await type('extraction-qty-SODA', '5');
    await click('btn-send-extraction');

    expect(sent).toHaveBeenCalledWith({
      payload: { sourceWarehouseId: 'store-1', lines: [{ itemId: 'item-1', quantity: 5 }] },
      justification: '',
    });
  });
});
