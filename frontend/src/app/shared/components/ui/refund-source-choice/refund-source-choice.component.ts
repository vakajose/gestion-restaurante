import { Component, input, model } from '@angular/core';
import { DigitalRefundSource } from '../../../../core/models/pos.models';

/** Quien autoriza una devolución digital dice de dónde sale el dinero; no hay valor por defecto. */
@Component({
  selector: 'app-refund-source-choice',
  standalone: true,
  template: `
    <fieldset class="p-3 rounded-md bg-canvas border border-border space-y-2" data-testid="refund-source-choice">
      <legend class="sr-only">Origen del dinero de la devolución</legend>
      @if (ticketNumber()) {
        <p class="text-xs font-bold text-link">Devolución digital de la venta #{{ ticketNumber() }}</p>
      }
      <p class="text-xs text-bodytext">¿De dónde sale el dinero?</p>
      @for (option of options; track option.value) {
        <label class="flex items-center gap-2 min-h-9 text-xs text-link cursor-pointer">
          <input
            type="radio"
            [name]="name()"
            [attr.data-testid]="option.testId"
            [checked]="source() === option.value"
            (change)="source.set(option.value)"
          />
          <span>{{ option.label }}</span>
        </label>
      }
      <p class="text-[11px] text-bodytext">Ambas opciones quedan registradas</p>
    </fieldset>
  `,
})
export class RefundSourceChoiceComponent {
  private static sequence = 0;

  readonly source = model<DigitalRefundSource | null>(null);
  readonly ticketNumber = input<string>('');
  /** Distinto en cada instancia para que dos preguntas en pantalla no compartan selección. */
  readonly name = input<string>(`refund-source-${RefundSourceChoiceComponent.sequence++}`);

  readonly options = [
    { value: 'BUSINESS_ACCOUNT', testId: 'refund-source-account', label: 'De la caja digital de este turno' },
    { value: 'EXTERNAL', testId: 'refund-source-external', label: 'La asume el administrador, fuera del sistema' },
  ] as const;
}
