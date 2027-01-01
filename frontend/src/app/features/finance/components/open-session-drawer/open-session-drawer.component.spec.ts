import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { ReplenishmentPreviewDto } from '../../../../core/models/replenishment.models';
import { CatalogService } from '../../../../core/services/catalog.service';
import { ReplenishmentService } from '../../../../core/services/replenishment.service';
import { OpenSessionDrawerComponent, SessionSelection } from './open-session-drawer.component';

const toReplenish: ReplenishmentPreviewDto = {
  mode: 'REPLENISH',
  summaryThreshold: 20,
  counters: [
    {
      counterId: 'c-1',
      name: 'Mostrador 1',
      lines: [
        {
          itemId: 'i-1', code: 'AG', name: 'Agua', unit: 'UND',
          onCounter: 2, target: 5, available: 10, toMove: 3, insufficient: false,
        },
      ],
    },
  ],
};

describe('OpenSessionDrawerComponent · Paso de reposición (TASK-1128)', () => {
  let fixture: ComponentFixture<OpenSessionDrawerComponent>;
  let confirmed: SessionSelection[];

  function open(preview: ReplenishmentPreviewDto): void {
    TestBed.configureTestingModule({
      imports: [OpenSessionDrawerComponent],
      providers: [
        provideRouter([]),
        {
          provide: CatalogService,
          useValue: {
            getDailyMenus: () => of([]),
            getSuggestedMenu: () => of(null),
            getCombos: () => of([]),
          },
        },
        { provide: ReplenishmentService, useValue: { preview: () => of(preview) } },
      ],
    });
    fixture = TestBed.createComponent(OpenSessionDrawerComponent);
    confirmed = [];
    fixture.componentInstance.confirmed.subscribe((selection) => confirmed.push(selection));
    fixture.componentRef.setInput('branchId', 'branch-1');
    fixture.componentRef.setInput('isOpen', true);
    fixture.detectChanges();
  }

  const query = (testId: string) => fixture.nativeElement.querySelector(`[data-testid="${testId}"]`) as HTMLElement | null;
  const click = (testId: string) => {
    const host = query(testId)!;
    (host.querySelector('button') ?? host).click();
    fixture.detectChanges();
  };

  it('muestra la reposición después de la lista de ventas y la confirma al abrir', () => {
    open(toReplenish);

    expect(query('replenishment-plan')).toBeNull();
    click('session-continue-btn');
    expect(query('replenishment-plan')).toBeTruthy();
    click('confirm-open-service-session-btn');

    expect(confirmed).toEqual([expect.objectContaining({ menuMode: 'FULL_CATALOG', replenishment: 'CONFIRM' })]);
  });

  it('permite continuar sin reponer', () => {
    open(toReplenish);

    click('session-continue-btn');
    click('session-skip-replenishment-btn');

    expect(confirmed).toEqual([expect.objectContaining({ replenishment: 'SKIP' })]);
  });

  it('sin nada que reponer abre la jornada en un solo paso', () => {
    open({ mode: 'LAST_CLOSE', summaryThreshold: 20, counters: [] });

    expect(query('session-continue-btn')).toBeNull();
    click('confirm-open-service-session-btn');

    expect(confirmed).toHaveLength(1);
    expect(confirmed[0].replenishment).toBeUndefined();
  });
});
