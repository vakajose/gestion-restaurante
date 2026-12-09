import { ComponentFixture, TestBed } from '@angular/core/testing';
import { SearchableSelectComponent, SearchableSelectOption } from './searchable-select.component';

describe('SearchableSelectComponent (TASK-809)', () => {
  let component: SearchableSelectComponent;
  let fixture: ComponentFixture<SearchableSelectComponent>;

  const sampleOptions: SearchableSelectOption[] = [
    { value: 'item-1', code: 'INV-0001', label: 'Carne de Res molida', sublabel: 'KG · Stock: 100' },
    { value: 'item-2', code: 'INV-0002', label: 'Pan de Hamburguesa', sublabel: 'UNIT · Stock: 150' },
    { value: 'item-3', code: 'BEV-0010', label: 'Coca Cola 500ml', sublabel: 'UNIT · Stock: 24' },
  ];

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [SearchableSelectComponent],
    }).compileComponents();

    fixture = TestBed.createComponent(SearchableSelectComponent);
    component = fixture.componentInstance;
    fixture.componentRef.setInput('options', sampleOptions);
    fixture.componentRef.setInput('testId', 'test-sel');
    fixture.detectChanges();
  });

  it('debe filtrar opciones por código SKU o nombre y emitir el valor seleccionado', () => {
    const emitted: string[] = [];
    component.valueChange.subscribe((v) => emitted.push(v));

    const trigger = fixture.nativeElement.querySelector('[data-testid="test-sel-trigger"]') as HTMLButtonElement;
    trigger.click();
    fixture.detectChanges();

    const searchInput = fixture.nativeElement.querySelector('[data-testid="test-sel-search"]') as HTMLInputElement;
    expect(searchInput).toBeTruthy();

    searchInput.value = 'INV-0002';
    searchInput.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    expect(component.filteredOptions().length).toBe(1);
    expect(component.filteredOptions()[0].value).toBe('item-2');

    const optBtn = fixture.nativeElement.querySelector('[data-testid="test-sel-option-item-2"]') as HTMLButtonElement;
    optBtn.click();
    fixture.detectChanges();

    expect(emitted).toEqual(['item-2']);
    expect(component.isOpen()).toBe(false);
  });

  it('debe soportar navegación con teclado (ArrowDown + Enter)', () => {
    const emitted: string[] = [];
    component.valueChange.subscribe((v) => emitted.push(v));

    component.toggleOpen();
    fixture.detectChanges();

    component.onSearchKeydown(new KeyboardEvent('keydown', { key: 'ArrowDown' }));
    component.onSearchKeydown(new KeyboardEvent('keydown', { key: 'Enter' }));

    expect(emitted).toEqual(['item-2']);
  });

  it('debe posicionar el desplegable con position fixed y voltear hacia arriba si no hay espacio abajo', () => {
    const trigger = fixture.nativeElement.querySelector('[data-testid="test-sel-trigger"]') as HTMLButtonElement;
    vi.spyOn(trigger, 'getBoundingClientRect').mockReturnValue({
      top: 680,
      bottom: 720,
      left: 120,
      right: 420,
      width: 300,
      height: 40,
      x: 120,
      y: 680,
      toJSON: () => ({}),
    } as DOMRect);

    const innerHeightSpy = vi.spyOn(window, 'innerHeight', 'get').mockReturnValue(750);
    try {
      trigger.click();
      fixture.detectChanges();

      const panel = fixture.nativeElement.querySelector('[data-testid="test-sel-panel"]') as HTMLElement;
      expect(panel).toBeTruthy();
      expect(panel.style.position).toBe('fixed');
      expect(panel.style.left).toBe('120px');
      expect(panel.style.width).toBe('300px');
      expect(panel.style.bottom).toBe('74px');
    } finally {
      innerHeightSpy.mockRestore();
    }
  });
});
