import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { ReplenishmentLineDto, ReplenishmentPreviewDto } from '../../../../core/models/replenishment.models';
import { ReplenishmentPlanComponent } from './replenishment-plan.component';

const line = (name: string, changes: Partial<ReplenishmentLineDto> = {}): ReplenishmentLineDto => ({
  itemId: name,
  code: name,
  name,
  unit: 'UND',
  onCounter: 2,
  target: 5,
  available: 10,
  toMove: 3,
  insufficient: false,
  ...changes,
});

const preview = (lines: ReplenishmentLineDto[]): ReplenishmentPreviewDto => ({
  mode: 'REPLENISH',
  summaryThreshold: 2,
  counters: [{ counterId: 'c-1', name: 'Mostrador 1', lines }],
});

describe('ReplenishmentPlanComponent · Reposición al abrir la jornada (TASK-1128)', () => {
  let fixture: ComponentFixture<ReplenishmentPlanComponent>;

  function show(lines: ReplenishmentLineDto[]): HTMLElement {
    TestBed.configureTestingModule({ imports: [ReplenishmentPlanComponent], providers: [provideRouter([])] });
    fixture = TestBed.createComponent(ReplenishmentPlanComponent);
    fixture.componentRef.setInput('preview', preview(lines));
    fixture.detectChanges();
    return fixture.nativeElement;
  }

  const rows = (host: HTMLElement) =>
    Array.from(host.querySelectorAll('[data-testid="replenishment-row"]')).map((row) =>
      row.textContent!.replace(/\s+/g, ' ').trim()
    );

  it('con pocos productos muestra la tabla completa y avisa cuando el almacén no alcanza', () => {
    const host = show([line('Agua'), line('Té', { onCounter: 0, available: 2, toMove: 2, insufficient: true })]);

    expect(rows(host)).toHaveLength(2);
    expect(rows(host)[1]).toContain('Solo hay 2 en almacén');
    expect(host.querySelector('[data-testid="replenishment-totals"]')!.textContent).toContain('2 productos · 5 unidades');
    expect(host.querySelector('[data-testid="replenishment-summary"]')).toBeNull();
  });

  it('con más productos que el límite resume y lista solo los que requieren atención', () => {
    const host = show([
      line('Agua'),
      line('Jugo', { toMove: 0, onCounter: 5 }),
      line('Té', { onCounter: 0, available: 2, toMove: 2, insufficient: true }),
    ]);

    const summary = host.querySelector('[data-testid="replenishment-summary"]')!.textContent!.replace(/\s+/g, ' ');
    expect(summary).toMatch(/Productos\s*2\s*Unidades\s*5\s*Sin stock suficiente\s*1/);
    expect(rows(host)).toHaveLength(1);
    expect(rows(host)[0]).toContain('Té');
  });
});
