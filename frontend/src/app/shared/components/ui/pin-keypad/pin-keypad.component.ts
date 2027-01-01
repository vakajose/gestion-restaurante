import { Component, model } from '@angular/core';

const MAX_PIN_LENGTH = 6;

/** Los diez números en un orden nuevo, para que el PIN no se adivine mirando dónde se toca. */
function shuffledDigits(): string[] {
  const digits = [...'1234567890'];
  for (let i = digits.length - 1; i > 0; i--) {
    const j = Math.floor(Math.random() * (i + 1));
    [digits[i], digits[j]] = [digits[j], digits[i]];
  }
  return digits;
}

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
        @for (num of digits.slice(0, 9); track num) {
          <button type="button" [attr.data-testid]="'pin-num-' + num" (click)="append(num)" [class]="keyClass">
            {{ num }}
          </button>
        }
        <button type="button" data-testid="pin-clear-btn" aria-label="Borrar PIN" (click)="pin.set('')" [class]="keyClass">C</button>
        <button type="button" [attr.data-testid]="'pin-num-' + digits[9]" (click)="append(digits[9])" [class]="keyClass">
          {{ digits[9] }}
        </button>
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

  /** Fijado al crear el teclado: cada apertura lo crea de nuevo. */
  readonly digits = shuffledDigits();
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
