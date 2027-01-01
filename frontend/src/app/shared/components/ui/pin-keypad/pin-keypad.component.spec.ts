import { TestBed } from '@angular/core/testing';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { PinKeypadComponent } from './pin-keypad.component';

describe('PinKeypadComponent (BUG-1104)', () => {
  function setup() {
    const fixture = TestBed.createComponent(PinKeypadComponent);
    fixture.detectChanges();
    const el = fixture.nativeElement as HTMLElement;
    const press = (testId: string) => {
      (el.querySelector(`[data-testid="${testId}"]`) as HTMLButtonElement).click();
      fixture.detectChanges();
    };
    return { fixture, el, press };
  }

  it('compone el PIN con el teclado táctil, permite borrar y no pasa de 6 dígitos', () => {
    const { fixture, press } = setup();
    ['1', '2', '3', '4', '5', '6', '7'].forEach((n) => press(`pin-num-${n}`));
    expect(fixture.componentInstance.pin()).toBe('123456');
    press('pin-backspace-btn');
    expect(fixture.componentInstance.pin()).toBe('12345');
    press('pin-clear-btn');
    expect(fixture.componentInstance.pin()).toBe('');
  });

  it('acepta el teclado físico descartando lo que no sea dígito', () => {
    const { fixture, el } = setup();
    const input = el.querySelector('[data-testid="input-supervisor-pin"]') as HTMLInputElement;
    input.value = '9a8-7';
    input.dispatchEvent(new Event('input'));
    fixture.detectChanges();
    expect(fixture.componentInstance.pin()).toBe('987');
    expect(input.value).toBe('987');
    expect(input.type).toBe('password');
  });

  describe('orden de las teclas (ADR-0045 §5)', () => {
    afterEach(() => vi.restoreAllMocks());

    const open = (random: number) => {
      vi.spyOn(Math, 'random').mockReturnValue(random);
      const { fixture, el } = setup();
      const keys = () => Array.from(el.querySelectorAll<HTMLButtonElement>('button[data-testid^="pin-num-"]'));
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
});
