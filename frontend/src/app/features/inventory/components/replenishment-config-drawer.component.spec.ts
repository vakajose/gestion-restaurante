import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { ReplenishmentConfigDto } from '../../../core/models/replenishment.models';
import { ReplenishmentService } from '../../../core/services/replenishment.service';
import { ReplenishmentConfigDrawerComponent } from './replenishment-config-drawer.component';

const proposal: ReplenishmentConfigDto = {
  saved: false,
  lines: [
    { itemId: 'i-1', code: 'AG', name: 'Agua', unit: 'UND', target: null, onCounter: 2, inStorage: 0 },
    { itemId: 'i-2', code: 'TE', name: 'Té', unit: 'UND', target: 5, onCounter: 0, inStorage: 8 },
  ],
};

describe('ReplenishmentConfigDrawerComponent · Configuración diaria (TASK-1128)', () => {
  let fixture: ComponentFixture<ReplenishmentConfigDrawerComponent>;
  const saveConfig = vi.fn().mockReturnValue(of(proposal));

  beforeEach(() => {
    saveConfig.mockClear();
    TestBed.configureTestingModule({
      imports: [ReplenishmentConfigDrawerComponent],
      providers: [{ provide: ReplenishmentService, useValue: { config: () => of(proposal), saveConfig } }],
    });
    fixture = TestBed.createComponent(ReplenishmentConfigDrawerComponent);
    fixture.componentRef.setInput('counter', { id: 'c-1', name: 'Mostrador 1' });
    fixture.detectChanges();
  });

  const query = <T extends HTMLElement>(testId: string) =>
    fixture.nativeElement.querySelector(`[data-testid="${testId}"]`) as T | null;

  function type(testId: string, value: string): void {
    const input = query<HTMLInputElement>(testId)!;
    input.value = value;
    input.dispatchEvent(new Event('input'));
    fixture.detectChanges();
  }

  const save = () => {
    const host = query('replenishment-save')!;
    (host.querySelector('button') ?? host).click();
  };

  it('avisa que es una propuesta, pone primero lo configurado y guarda solo lo que tiene cantidad', () => {
    expect(query('replenishment-proposal-notice')).toBeTruthy();
    const names = Array.from<HTMLElement>(fixture.nativeElement.querySelectorAll('[data-testid="replenishment-config-name"]'))
      .map((name) => name.textContent!.trim());
    expect(names).toEqual(['Té', 'Agua']);

    type('replenishment-target-AG', '10');
    type('replenishment-target-TE', '');
    save();

    expect(saveConfig).toHaveBeenCalledWith('c-1', [{ itemId: 'i-1', target: 10 }]);
  });
});
