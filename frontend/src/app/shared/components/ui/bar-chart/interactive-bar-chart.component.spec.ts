import { TestBed } from '@angular/core/testing';
import {
  InteractiveBarChartComponent,
  BarChartPoint,
  BarChartSeries,
} from './interactive-bar-chart.component';

describe('InteractiveBarChartComponent (TASK-1009)', () => {
  const sampleData: BarChartPoint[] = [
    { label: 'Lun', values: { ok: 12, denied: 2 } },
    { label: 'Mar', values: { ok: 18, denied: 1 } },
  ];
  const sampleSeries: BarChartSeries[] = [
    { key: 'ok', label: 'Permitidos', colorClass: 'fill-emerald-500', dotClass: 'bg-emerald-500' },
    { key: 'denied', label: 'Denegados', colorClass: 'fill-rose-500', dotClass: 'bg-rose-500' },
  ];

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [InteractiveBarChartComponent],
    }).compileComponents();
  });

  it('renderiza estado vacío cuando no hay puntos de datos', () => {
    const fixture = TestBed.createComponent(InteractiveBarChartComponent);
    fixture.componentRef.setInput('data', []);
    fixture.componentRef.setInput('series', sampleSeries);
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('[data-testid="interactive-chart-empty"]')).toBeTruthy();
    expect(fixture.nativeElement.querySelector('svg')).toBeNull();
  });

  it('renderiza barras por serie y muestra tooltip interactivo al pasar/seleccionar un punto', () => {
    const fixture = TestBed.createComponent(InteractiveBarChartComponent);
    fixture.componentRef.setInput('title', 'Afluencia Semanal');
    fixture.componentRef.setInput('data', sampleData);
    fixture.componentRef.setInput('series', sampleSeries);
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Afluencia Semanal');
    expect(fixture.nativeElement.textContent).toContain('Permitidos');
    expect(fixture.nativeElement.textContent).toContain('Denegados');

    const groupBtn = fixture.nativeElement.querySelector('[data-testid="chart-group-0"]') as SVGGElement;
    expect(groupBtn).toBeTruthy();
    groupBtn.dispatchEvent(new Event('mouseenter'));
    fixture.detectChanges();

    const tooltip = fixture.nativeElement.querySelector('[data-testid="chart-active-tooltip"]') as HTMLElement;
    expect(tooltip).toBeTruthy();
    expect(tooltip.textContent).toContain('Lun');
    expect(tooltip.textContent).toContain('12');
    expect(tooltip.textContent).toContain('2');
  });
});
