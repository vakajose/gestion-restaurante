import { ComponentFixture, TestBed } from '@angular/core/testing';
import { vi } from 'vitest';
import { MultiSelectChipsComponent, MultiSelectChipOption } from './multi-select-chips.component';

describe('MultiSelectChipsComponent', () => {
  let fixture: ComponentFixture<MultiSelectChipsComponent>;
  let component: MultiSelectChipsComponent;

  const paymentOptions: MultiSelectChipOption[] = [
    { value: 'CASH', label: 'Efectivo', description: 'Cobro en efectivo' },
    { value: 'QR', label: 'QR', description: 'Pago con código QR' },
    { value: 'CARD', label: 'Tarjeta', description: 'Datáfono / POS' },
    { value: 'TRANSFER', label: 'Transferencia', description: 'Transferencia bancaria' },
  ];

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [MultiSelectChipsComponent],
    }).compileComponents();

    fixture = TestBed.createComponent(MultiSelectChipsComponent);
    component = fixture.componentInstance;
    fixture.componentRef.setInput('options', paymentOptions);
    fixture.componentRef.setInput('selectedValues', ['CASH', 'QR']);
    fixture.componentRef.setInput('minSelections', 1);
    fixture.componentRef.setInput('testIdPrefix', 'payment-chips');
    fixture.detectChanges();
  });

  it('renderiza chips con etiquetas legibles en español para los valores seleccionados', () => {
    const cashChip = fixture.nativeElement.querySelector('[data-testid="payment-chips-chip-CASH"]');
    const qrChip = fixture.nativeElement.querySelector('[data-testid="payment-chips-chip-QR"]');
    const cardChip = fixture.nativeElement.querySelector('[data-testid="payment-chips-chip-CARD"]');

    expect(cashChip).toBeTruthy();
    expect(cashChip.textContent).toContain('Efectivo');
    expect(qrChip).toBeTruthy();
    expect(qrChip.textContent).toContain('QR');
    expect(cardChip).toBeNull();
  });

  it('al abrir el selector y elegir una opción disponible emite el nuevo arreglo con esa opción añadida', () => {
    const emitSpy = vi.spyOn(component.selectionChange, 'emit');

    const addBtn = fixture.nativeElement.querySelector('[data-testid="payment-chips-add-btn"]') as HTMLButtonElement;
    expect(addBtn).toBeTruthy();
    addBtn.click();
    fixture.detectChanges();

    const cardOption = fixture.nativeElement.querySelector('[data-testid="payment-chips-option-CARD"]') as HTMLButtonElement;
    expect(cardOption).toBeTruthy();
    expect(cardOption.textContent).toContain('Tarjeta');
    cardOption.click();
    fixture.detectChanges();

    expect(emitSpy).toHaveBeenCalledWith(['CASH', 'QR', 'CARD']);
  });

  it('al pulsar × en un chip cuando hay más de minSelections emite el arreglo sin esa opción', () => {
    const emitSpy = vi.spyOn(component.selectionChange, 'emit');

    const removeQrBtn = fixture.nativeElement.querySelector('[data-testid="payment-chips-remove-QR"]') as HTMLButtonElement;
    expect(removeQrBtn).toBeTruthy();
    expect(removeQrBtn.disabled).toBe(false);
    removeQrBtn.click();
    fixture.detectChanges();

    expect(emitSpy).toHaveBeenCalledWith(['CASH']);
  });

  it('bloquea quitar el último chip cuando selectedValues.length <= minSelections y no emite arreglo vacío', () => {
    const emitSpy = vi.spyOn(component.selectionChange, 'emit');
    fixture.componentRef.setInput('selectedValues', ['CASH']);
    fixture.detectChanges();

    const removeCashBtn = fixture.nativeElement.querySelector('[data-testid="payment-chips-remove-CASH"]') as HTMLButtonElement;
    expect(removeCashBtn).toBeTruthy();
    expect(removeCashBtn.disabled).toBe(true);
    removeCashBtn.click();
    fixture.detectChanges();

    expect(emitSpy).not.toHaveBeenCalled();
  });
});
