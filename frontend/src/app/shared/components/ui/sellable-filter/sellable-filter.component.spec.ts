import { ComponentFixture, TestBed } from '@angular/core/testing';
import { SellableFilterComponent } from './sellable-filter.component';

describe('SellableFilterComponent', () => {
  let component: SellableFilterComponent;
  let fixture: ComponentFixture<SellableFilterComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [SellableFilterComponent],
    }).compileComponents();

    fixture = TestBed.createComponent(SellableFilterComponent);
    component = fixture.componentInstance;
    fixture.componentRef.setInput('categories', [
      { id: 'cat-1', name: 'Suplementos', sortOrder: 1 },
      { id: 'cat-2', name: 'Planes', sortOrder: 2 },
    ]);
    fixture.componentRef.setInput('selectable', true);
    fixture.componentRef.setInput('visibleCount', 5);
    fixture.componentRef.setInput('selectedCount', 2);
    fixture.detectChanges();
  });

  it('debe emitir acciones de selección masiva y ocultar opción Elaborado cuando showPreparedOption es false', () => {
    let allClicked = false;
    let clearClicked = false;
    component.selectAllVisible.subscribe(() => (allClicked = true));
    component.clearSelection.subscribe(() => (clearClicked = true));

    const badge = fixture.nativeElement.querySelector('[data-testid="sellable-selected-badge"]') as HTMLElement;
    expect(badge.textContent).toContain('2 seleccionado(s)');

    fixture.nativeElement.querySelector('[data-testid="sellable-select-all-btn"]').click();
    fixture.nativeElement.querySelector('[data-testid="sellable-clear-selection-btn"]').click();
    expect(allClicked).toBe(true);
    expect(clearClicked).toBe(true);

    fixture.componentRef.setInput('showPreparedOption', false);
    fixture.detectChanges();
    const select = fixture.nativeElement.querySelector('[data-testid="sellable-archetype-filter"]') as HTMLSelectElement;
    const options = Array.from(select.options).map((o) => o.value);
    expect(options).toEqual(['ALL', 'PHYSICAL_DIRECT', 'SERVICE']);
  });
});
