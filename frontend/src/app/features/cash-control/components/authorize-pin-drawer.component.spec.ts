import { ComponentFixture, TestBed } from '@angular/core/testing';
import { beforeEach, describe, expect, it } from 'vitest';

import { AuthorizePinDrawerComponent } from './authorize-pin-drawer.component';
import { ShiftAuthorizationDto } from '../../../core/models/finance.models';

describe('Autorizar con PIN una devolución digital (TASK-1128)', () => {
  let fixture: ComponentFixture<AuthorizePinDrawerComponent>;
  let sent: unknown[];

  const cancellation = (refundMethod: 'CASH' | 'DIGITAL') =>
    ({
      id: 'auth-1',
      requestType: 'ORDER_CANCELLATION',
      status: 'PENDING',
      createdAt: '2026-12-31T15:48:00Z',
      payload: { refundMethod, ticketNumber: '0042' },
    }) as unknown as ShiftAuthorizationDto;

  beforeEach(() => {
    fixture = TestBed.createComponent(AuthorizePinDrawerComponent);
    sent = [];
    fixture.componentInstance.confirmed.subscribe((decision) => sent.push(decision));
  });

  const open = (authorization: ShiftAuthorizationDto) => {
    fixture.componentRef.setInput('authorization', authorization);
    fixture.detectChanges();
    fixture.componentInstance.pin.set('4321');
    fixture.detectChanges();
  };
  const el = (testId: string) => fixture.nativeElement.querySelector(`[data-testid="${testId}"]`) as HTMLElement;
  const confirm = () => el('btn-confirm-authorize-pin') as HTMLButtonElement;

  it('no autoriza hasta saber de dónde sale el dinero y lo envía con el PIN', () => {
    open(cancellation('DIGITAL'));

    expect(fixture.nativeElement.textContent).toContain('Devolución digital de la venta #0042');
    expect(confirm().disabled).toBe(true);

    el('refund-source-account').click();
    fixture.detectChanges();
    confirm().click();

    expect(sent).toEqual([{ pin: '4321', notes: undefined, refundSource: 'BUSINESS_ACCOUNT' }]);
  });

  it('en efectivo no pregunta nada más', () => {
    open(cancellation('CASH'));

    expect(el('refund-source-choice')).toBeNull();
    confirm().click();
    expect(sent).toEqual([{ pin: '4321', notes: undefined }]);
  });
});
