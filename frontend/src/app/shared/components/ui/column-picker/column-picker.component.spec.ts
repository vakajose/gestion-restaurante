import { ComponentFixture, TestBed } from '@angular/core/testing';
import { describe, expect, it, vi } from 'vitest';
import {
  ColumnPickerComponent,
  TableColumnDef,
  loadPersistedColumns,
  savePersistedColumns,
} from './column-picker.component';

const MOCK_COLS: TableColumnDef[] = [
  { key: 'time', label: 'Hora', defaultVisible: true },
  { key: 'ticket', label: 'Ticket #', locked: true },
  { key: 'modality', label: 'Modalidad', defaultVisible: false },
  { key: 'customer', label: 'Cliente', defaultVisible: true },
];

describe('ColumnPickerComponent', () => {
  it('abre el popover, alterna columnas opcionales, respeta fijas y restaura defaults', async () => {
    await TestBed.configureTestingModule({
      imports: [ColumnPickerComponent],
    }).compileComponents();

    const fixture: ComponentFixture<ColumnPickerComponent> = TestBed.createComponent(ColumnPickerComponent);
    fixture.componentRef.setInput('columns', MOCK_COLS);
    fixture.componentRef.setInput('visibleKeys', new Set(['time', 'ticket', 'customer']));
    const spy = vi.fn();
    fixture.componentInstance.visibleKeysChange.subscribe(spy);
    fixture.detectChanges();

    const btn = fixture.nativeElement.querySelector('[data-testid="column-picker-btn"]') as HTMLButtonElement;
    expect(btn.textContent).toContain('3/4');

    btn.click();
    fixture.detectChanges();

    const modCheckbox = fixture.nativeElement.querySelector('[data-testid="col-toggle-modality"]') as HTMLInputElement;
    const ticketCheckbox = fixture.nativeElement.querySelector('[data-testid="col-toggle-ticket"]') as HTMLInputElement;
    expect(ticketCheckbox.disabled).toBe(true);

    modCheckbox.click();
    expect(spy).toHaveBeenCalledTimes(1);
    const emitted = spy.mock.calls[0][0] as Set<string>;
    expect(emitted.has('modality')).toBe(true);

    const resetBtn = fixture.nativeElement.querySelector('[data-testid="column-picker-reset-btn"]') as HTMLButtonElement;
    resetBtn.click();
    const resetSet = spy.mock.calls[1][0] as Set<string>;
    expect(resetSet.has('modality')).toBe(false);
    expect(resetSet.has('ticket')).toBe(true);
    expect(resetSet.has('customer')).toBe(true);
  });

  it('persiste y restaura columnas en localStorage asegurando las columnas fijas', () => {
    const key = 'test_col_picker_unit';
    localStorage.removeItem(key);

    const defaults = loadPersistedColumns(key, MOCK_COLS);
    expect(defaults.has('modality')).toBe(false);
    expect(defaults.has('ticket')).toBe(true);

    savePersistedColumns(key, new Set(['modality']));
    const restored = loadPersistedColumns(key, MOCK_COLS);
    expect(restored.has('modality')).toBe(true);
    expect(restored.has('ticket')).toBe(true);
    localStorage.removeItem(key);
  });

  it('renderiza el popover con posicionamiento fixed sobre contenedores overflow-hidden y cierra con Escape (BUG-1103)', async () => {
    await TestBed.configureTestingModule({
      imports: [ColumnPickerComponent],
    }).compileComponents();

    const fixture: ComponentFixture<ColumnPickerComponent> = TestBed.createComponent(ColumnPickerComponent);
    fixture.componentRef.setInput('columns', MOCK_COLS);
    fixture.componentRef.setInput('visibleKeys', new Set(['time', 'ticket', 'customer']));
    fixture.detectChanges();

    const btn = fixture.nativeElement.querySelector('[data-testid="column-picker-btn"]') as HTMLButtonElement;
    btn.click();
    fixture.detectChanges();

    const popover = fixture.nativeElement.querySelector('[data-testid="column-picker-popover"]') as HTMLElement;
    expect(popover).toBeTruthy();
    expect(popover.className).toContain('fixed');
    expect(popover.className).toContain('z-[9999]');
    expect(popover.className).not.toContain('absolute');

    window.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }));
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('[data-testid="column-picker-popover"]')).toBeNull();
  });
});
