import { TestBed } from '@angular/core/testing';
import { afterEach, describe, expect, it, vi } from 'vitest';

import { PinKeypadComponent } from './pin-keypad.component';

describe('Teclado de PIN (ADR-0045 §5)', () => {
  afterEach(() => vi.restoreAllMocks());

  const open = (random: number) => {
    vi.spyOn(Math, 'random').mockReturnValue(random);
    const fixture = TestBed.createComponent(PinKeypadComponent);
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;
    const keys = () => Array.from(element.querySelectorAll<HTMLButtonElement>('button[data-testid^="pin-num-"]'));
    return { fixture, keys, order: keys().map((key) => key.textContent!.trim()).join('') };
  };

  it('cambia el orden de los diez números en cada apertura', () => {
    const first = open(0).order;
    const second = open(0.5).order;

    for (const order of [first, second]) {
      expect([...order].sort().join('')).toBe('0123456789');
    }
    expect(first).not.toBe('1234567890');
    expect(second).not.toBe(first);
  });

  it('cada tecla escribe el número que muestra', () => {
    const { fixture, keys } = open(0);

    const pressed = keys().slice(0, 4).map((key) => {
      key.click();
      return key.textContent!.trim();
    });

    expect(fixture.componentInstance.pin()).toBe(pressed.join(''));
  });
});
