import { Component, model } from '@angular/core';

const MAX_PIN_LENGTH = 6;

/** Teclado de PIN de supervisor (4 a 6 dígitos), táctil y con teclado físico. */
@Component({
  selector: 'app-pin-keypad',
  standalone: true,
  template: `
    <div class="max-w-[240px] mx-auto space-y-2" data-testid="pin-keypad">
      <input
        #pinInput
        type="password"
        inputmode="numeric"
        autocomplete="off"
        maxlength="6"
        [value]="pin()"
        (input)="onTyped(pinInput)"
        placeholder="••••"
        aria-label="PIN de supervisor"
        class="w-full text-center text-xl font-mono tracking-widest py-2 rounded-md bg-surface border border-border font-bold text-link focus:border-primary focus:outline-none"
        data-testid="input-supervisor-pin"
      />
      <div class="grid grid-cols-3 gap-1.5">
        @for (num of digits; track num) {
          <button type="button" [attr.data-testid]="'pin-num-' + num" (click)="append(num)" [class]="keyClass">
            {{ num }}
          </button>
        }
        <button type="button" data-testid="pin-clear-btn" aria-label="Borrar PIN" (click)="pin.set('')" [class]="keyClass">C</button>
        <button type="button" data-testid="pin-num-0" (click)="append('0')" [class]="keyClass">0</button>
        <button
          type="button"
          data-testid="pin-backspace-btn"
          aria-label="Borrar último dígito"
          (click)="pin.set(pin().slice(0, -1))"
          [class]="keyClass"
        >⌫</button>
      </div>
    </div>
  `,
})
export class PinKeypadComponent {
  readonly pin = model<string>('');

  readonly digits = ['1', '2', '3', '4', '5', '6', '7', '8', '9'];
  readonly keyClass =
    'py-2.5 rounded-md bg-canvas hover:border-primary text-sm font-bold text-link border border-border transition-colors active:scale-95 cursor-pointer';

  append(digit: string): void {
    this.pin.update((p) => (p + digit).slice(0, MAX_PIN_LENGTH));
  }

  onTyped(input: HTMLInputElement): void {
    const clean = input.value.replace(/\D/g, '').slice(0, MAX_PIN_LENGTH);
    input.value = clean;
    this.pin.set(clean);
  }
}

/** Longitud mínima aceptada por el backend para un PIN de supervisor. */
export function isCompletePin(pin: string): boolean {
  return /^\d{4,6}$/.test(pin);
}
