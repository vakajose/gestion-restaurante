import { ComponentFixture, TestBed } from '@angular/core/testing';
import { beforeEach, describe, expect, it } from 'vitest';

import { CancelSaleDrawerComponent, CancellationDraft } from './cancel-sale-drawer.component';
import { ShiftAuthorizationDto } from '../../../core/models/finance.models';
import { OrderDto } from '../../../core/models/pos.models';

describe('Anular venta (TASK-1128)', () => {
  let fixture: ComponentFixture<CancelSaleDrawerComponent>;
  let sent: CancellationDraft[];

  const sale: OrderDto = {
    id: 'ord-42',
    branchId: 'b-1',
    cashShiftId: 'shift-1',
    cashierId: 'c-1',
    ticketNumber: '0042',
    orderStatus: 'PAID',
    paymentMethod: 'QR',
    orderType: 'DINE_IN',
    totalAmount: 30,
    createdAt: '2026-12-31T15:48:00Z',
    items: [],
  };

  beforeEach(() => {
    fixture = TestBed.createComponent(CancelSaleDrawerComponent);
    sent = [];
    fixture.componentInstance.confirmed.subscribe((draft) => sent.push(draft));
    fixture.componentRef.setInput('policy', 'RESTOCK_OR_DAMAGE');
    fixture.componentRef.setInput('order', sale);
    fixture.detectChanges();
  });

  const el = (testId: string) => fixture.nativeElement.querySelector(`[data-testid="${testId}"]`) as HTMLElement;
  const click = (testId: string) => {
    el(testId).click();
    fixture.detectChanges();
  };
  const submit = () => el('btn-submit-cancellation') as HTMLButtonElement;

  it('pide la anulación con el medio con que se pagó y sin preguntar el origen del dinero', () => {
    expect(fixture.nativeElement.textContent).toContain('Anular venta #0042');
    expect(fixture.nativeElement.textContent).toContain('pagada en digital');
    expect(submit().textContent?.trim()).toBe('Solicitar anulación');
    expect(el('refund-source-choice')).toBeNull();

    click('btn-submit-cancellation');

    expect(sent).toEqual([
      { reason: 'CUSTOMER_RETRACTED', refundMethod: 'DIGITAL', wasPrepared: false, stockDisposition: 'RESTOCK' },
    ]);
  });

  it('envía el efectivo y la baja por daño elegidos', () => {
    click('refund-method-cash');
    click('products-damaged');
    click('btn-submit-cancellation');

    expect(sent[0]).toMatchObject({ refundMethod: 'CASH', stockDisposition: 'WASTE' });
  });

  it('quien se autoriza solo anula directo, pero en digital debe decir de dónde sale el dinero', () => {
    fixture.componentRef.setInput('selfAuthorizes', true);
    fixture.detectChanges();

    expect(submit().textContent?.trim()).toBe('Anular venta');
    expect(submit().disabled).toBe(true);

    click('refund-source-external');

    expect(submit().disabled).toBe(false);
    click('btn-submit-cancellation');
    expect(sent[0].refundSource).toBe('EXTERNAL');
  });

  it('una anulación ya autorizada conserva lo aprobado y solo falta ejecutarla', () => {
    const approved = {
      id: 'auth-1',
      requestType: 'ORDER_CANCELLATION',
      status: 'APPROVED',
      payload: { refundMethod: 'CASH', reason: 'DUPLICATE_ORDER', stockDisposition: 'WASTE' },
    } as unknown as ShiftAuthorizationDto;
    fixture.componentRef.setInput('approved', approved);
    fixture.detectChanges();

    expect(submit().textContent?.trim()).toBe('Anular venta');
    expect((el('refund-method-digital') as HTMLInputElement).disabled).toBe(true);
    click('btn-submit-cancellation');

    expect(sent[0]).toMatchObject({ reason: 'DUPLICATE_ORDER', refundMethod: 'CASH', stockDisposition: 'WASTE' });
  });

  it('una autorización anterior sin detalle deja elegir cómo se devuelve', () => {
    fixture.componentRef.setInput('approved', { id: 'auth-old', status: 'APPROVED' } as unknown as ShiftAuthorizationDto);
    fixture.detectChanges();

    expect((el('refund-method-cash') as HTMLInputElement).disabled).toBe(false);
  });

  it('sin turno abierto avisa que hay que abrir uno y no deja continuar', () => {
    fixture.componentRef.setInput('hasOpenShift', false);
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Abre un turno de caja para registrar la devolución');
    expect(submit().disabled).toBe(true);
  });
});
