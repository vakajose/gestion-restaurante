import { TestBed } from '@angular/core/testing';
import { describe, expect, it } from 'vitest';

import { ShiftRefundsTableComponent } from './shift-refunds-table.component';
import { ShiftRefundDto } from '../../../../core/models/finance.models';

describe('Devoluciones del turno (TASK-1128)', () => {
  const refund = (changes: Partial<ShiftRefundDto>): ShiftRefundDto => ({
    id: 'r-1',
    orderId: 'o-1',
    ticketNumber: '0042',
    amount: 30,
    method: 'CASH',
    source: 'DRAWER',
    reason: 'DUPLICATE_ORDER',
    fromEarlierShift: false,
    requestedByName: 'Ana Rojas',
    authorizedByName: 'Luis Vargas',
    createdAt: '2026-12-31T15:52:00Z',
    ...changes,
  });

  function render(refunds: ShiftRefundDto[]): HTMLElement {
    const fixture = TestBed.createComponent(ShiftRefundsTableComponent);
    fixture.componentRef.setInput('refunds', refunds);
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  const total = (root: HTMLElement, testId: string) => root.querySelector(`[data-testid="${testId}"]`)?.textContent ?? '';

  it('muestra en español el motivo, el origen del dinero y la venta de otro turno', () => {
    const root = render([
      refund({ id: 'r-2', ticketNumber: '0017', method: 'DIGITAL', source: 'EXTERNAL', fromEarlierShift: true }),
    ]);

    expect(root.textContent).toContain('Venta duplicada');
    expect(root.textContent).toContain('La asume el administrador');
    expect(root.textContent).toContain('Venta de un turno anterior');
    expect(root.textContent).toContain('Ana Rojas');
    expect(root.textContent).toContain('Luis Vargas');
    expect(root.textContent).not.toMatch(/DUPLICATE_ORDER|EXTERNAL|DIGITAL/);
  });

  it('separa lo devuelto en efectivo, lo digital del turno y lo asumido fuera', () => {
    const root = render([
      refund({ id: 'a', amount: 30 }),
      refund({ id: 'b', amount: 45, method: 'DIGITAL', source: 'BUSINESS_ACCOUNT' }),
      refund({ id: 'c', amount: 180, method: 'DIGITAL', source: 'EXTERNAL' }),
    ]);

    expect(total(root, 'refunded-cash')).toContain('30.00');
    expect(total(root, 'refunded-digital')).toContain('45.00');
    expect(total(root, 'refunded-external')).toContain('180.00');
  });

  it('pagina cuando hay más de diez', () => {
    const root = render(Array.from({ length: 12 }, (_, i) => refund({ id: `r-${i}`, ticketNumber: `${i}` })));

    expect(root.querySelectorAll('tbody tr')).toHaveLength(10);
  });

  it('dice cuando el turno no tiene devoluciones', () => {
    expect(render([]).textContent).toContain('No hay devoluciones en este turno');
  });
});
