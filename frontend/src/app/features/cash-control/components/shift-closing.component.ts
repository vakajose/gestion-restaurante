import { DecimalPipe } from '@angular/common';
import { Component, computed, input, model, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { CashShiftDto, ShiftCountDraft } from '../../../core/models/finance.models';
import { ButtonComponent, CardComponent, FormFieldComponent, IconComponent } from '../../../shared/components/ui';
import { ShiftDifferenceBadgeComponent } from './shift-difference-badge.component';

export type ShiftClosingStep = 1 | 2;

/**
 * Cierre de turno a ciegas: contar la caja, confirmar y recién entonces ver la diferencia (TASK-1137).
 * También corrige el conteo de un turno devuelto.
 */
@Component({
  selector: 'app-shift-closing',
  standalone: true,
  imports: [
    DecimalPipe,
    FormsModule,
    ButtonComponent,
    CardComponent,
    FormFieldComponent,
    IconComponent,
    ShiftDifferenceBadgeComponent,
  ],
  host: { class: 'block', 'data-testid': 'shift-closing' },
  template: `
    <div class="max-w-3xl mx-auto flex flex-col gap-5">
      @if (shift().status === 'IN_REVIEW') {
        <app-card>
          <div class="space-y-5" data-testid="closing-result">
            <div>
              <h2 class="text-lg font-bold text-link">Turno cerrado</h2>
              <p class="text-sm text-bodytext mt-1">Quedó en revisión. Un supervisor lo consolidará.</p>
            </div>
            <dl class="space-y-3 text-sm text-link">
              <div class="flex justify-between gap-3">
                <dt class="text-bodytext">Efectivo esperado</dt>
                <dd class="font-semibold">Bs. {{ shift().expectedCash | number: '1.2-2' }}</dd>
              </div>
              <div class="flex justify-between gap-3">
                <dt class="text-bodytext">Efectivo contado</dt>
                <dd class="font-semibold">Bs. {{ shift().actualCash | number: '1.2-2' }}</dd>
              </div>
              <div class="flex justify-between items-center gap-3 pt-3 border-t border-border">
                <dt class="font-semibold">Diferencia</dt>
                <dd><app-shift-difference-badge [difference]="shift().difference"></app-shift-difference-badge></dd>
              </div>
            </dl>
            <div class="flex justify-end pt-4 border-t border-border">
              <app-button data-testid="btn-closing-finish" variant="primary" (btnClick)="finished.emit()">Terminar</app-button>
            </div>
          </div>
        </app-card>
      } @else {
        @if (isCorrection()) {
          <div role="alert" class="p-3 rounded-md bg-lighterror border border-error/40 text-sm text-link flex items-start gap-2">
            <app-icon name="danger-triangle" size="sm" class="text-error shrink-0"></app-icon>
            <span><strong>Devuelto para corregir:</strong> {{ shift().returnReason }}</span>
          </div>
        } @else {
          <div class="flex flex-wrap items-center justify-between gap-3">
            <p class="text-sm text-bodytext">Iniciado por {{ shift().closedByName || 'Cajero' }}</p>
            @if (cancelMode() !== 'none' && !askingReason()) {
              <app-button data-testid="btn-cancel-closing" variant="neutral" size="sm" [disabled]="isSubmitting()" (btnClick)="requestCancel()">
                Cancelar cierre
              </app-button>
            }
          </div>
          @if (askingReason()) {
            <app-card>
              <div class="flex flex-col gap-3">
                <app-form-field label="Motivo para cancelar el cierre de otra persona" fieldId="cancel-reason" [required]="true">
                  <input
                    id="cancel-reason"
                    data-testid="input-cancel-reason"
                    type="text"
                    maxlength="1000"
                    [(ngModel)]="cancelReason"
                    class="w-full text-sm py-2 px-3 rounded-md bg-canvas text-link border border-border focus:outline-none focus:ring-2 focus:ring-primary"
                  />
                </app-form-field>
                <div class="flex flex-wrap justify-end gap-2">
                  <app-button variant="neutral" size="sm" (btnClick)="askingReason.set(false)">Seguir con el cierre</app-button>
                  <app-button
                    data-testid="btn-confirm-cancel-closing"
                    variant="danger"
                    size="sm"
                    [disabled]="!cancelReason().trim() || isSubmitting()"
                    (btnClick)="cancelled.emit(cancelReason().trim())"
                  >
                    Cancelar cierre
                  </app-button>
                </div>
              </div>
            </app-card>
          }
          <div role="status" class="p-3 rounded-md bg-lightwarning border border-warning/40 text-sm text-link flex items-center gap-2">
            <app-icon name="info-circle" size="sm" class="text-warning shrink-0"></app-icon>
            <span>Las ventas y los movimientos están pausados hasta terminar el cierre.</span>
          </div>
        }

        <ol class="flex items-center gap-3 text-sm" aria-label="Pasos del cierre">
          @for (label of steps; track label; let i = $index; let last = $last) {
            <li class="flex items-center gap-2 shrink-0" [attr.aria-current]="step() === i + 1 ? 'step' : null">
              <span
                class="w-7 h-7 rounded-full flex items-center justify-center text-xs font-bold border"
                [class]="
                  step() === i + 1
                    ? 'bg-primary text-white border-primary'
                    : step() > i + 1
                      ? 'bg-lightsuccess text-success border-success/30'
                      : 'bg-surface text-bodytext border-border'
                "
              >
                {{ step() > i + 1 ? '✓' : i + 1 }}
              </span>
              <span [class]="step() === i + 1 ? 'font-semibold text-primary' : 'text-bodytext'">{{ label }}</span>
            </li>
            @if (!last) {
              <li aria-hidden="true" class="h-px flex-1 bg-border"></li>
            }
          }
        </ol>

        <app-card>
          @if (step() === 1) {
            <div class="flex flex-col gap-5">
              <div>
                <h2 class="text-lg font-bold text-link">Contar caja</h2>
                <p class="text-sm text-bodytext mt-1">
                  Cuenta todo el efectivo de la gaveta, incluido el fondo inicial. La diferencia se mostrará después de confirmar.
                </p>
              </div>
              <app-form-field label="Efectivo contado (Bs.)" fieldId="actual-cash" [required]="true">
                <input
                  id="actual-cash"
                  data-testid="input-actual-cash"
                  type="number"
                  inputmode="decimal"
                  step="0.10"
                  min="0"
                  placeholder="0.00"
                  [ngModel]="draft().actualCash"
                  (ngModelChange)="patch({ actualCash: $event })"
                  class="w-full text-2xl font-bold py-3 px-3 rounded-md bg-canvas text-link border border-border focus:outline-none focus:ring-2 focus:ring-primary"
                />
              </app-form-field>
              <app-form-field label="Nota (opcional)" fieldId="closing-notes">
                <textarea
                  id="closing-notes"
                  data-testid="input-closing-notes"
                  rows="3"
                  maxlength="1000"
                  [ngModel]="draft().notes"
                  (ngModelChange)="patch({ notes: $event })"
                  class="w-full text-sm p-3 rounded-md bg-canvas text-link border border-border focus:outline-none focus:ring-2 focus:ring-primary"
                ></textarea>
              </app-form-field>
            </div>
          } @else {
            <div class="flex flex-col gap-5">
              <div>
                <h2 class="text-lg font-bold text-link">Confirmar conteo</h2>
                <p class="text-sm text-bodytext mt-1">Después de confirmar no podrás cambiarlo, salvo que un supervisor te lo devuelva.</p>
              </div>
              <dl class="space-y-3 text-sm text-link">
                <div class="flex justify-between gap-3">
                  <dt class="text-bodytext">Efectivo contado</dt>
                  <dd class="text-xl font-bold">Bs. {{ draft().actualCash | number: '1.2-2' }}</dd>
                </div>
                @if (draft().notes.trim()) {
                  <div class="flex justify-between gap-3">
                    <dt class="text-bodytext shrink-0">Nota</dt>
                    <dd class="text-right break-words min-w-0">{{ draft().notes }}</dd>
                  </div>
                }
              </dl>
            </div>
          }
          <div class="flex flex-wrap items-center justify-between gap-3 mt-6 pt-4 border-t border-border">
            @if (step() === 2) {
              <app-button variant="neutral" [disabled]="isSubmitting()" (btnClick)="step.set(1)">Volver a contar</app-button>
              <app-button data-testid="btn-closing-confirm" variant="primary" [loading]="isSubmitting()" (btnClick)="confirmed.emit()">
                Confirmar cierre
              </app-button>
            } @else {
              @if (isCorrection()) {
                <span></span>
              } @else {
                <app-button data-testid="btn-closing-save" variant="neutral" [disabled]="isSubmitting()" (btnClick)="savedForLater.emit()">
                  Guardar y seguir después
                </app-button>
              }
              <app-button data-testid="btn-closing-continue" variant="primary" [disabled]="!hasValidCount()" (btnClick)="step.set(2)">
                Continuar
              </app-button>
            }
          </div>
        </app-card>
      }
    </div>
  `,
})
export class ShiftClosingComponent {
  readonly shift = input.required<CashShiftDto>();
  readonly isSubmitting = input<boolean>(false);
  /** Quien inició el cierre lo cancela directamente; un supervisor, con motivo; los demás no pueden. */
  readonly cancelMode = input<'none' | 'direct' | 'with-reason'>('none');
  readonly draft = model.required<ShiftCountDraft>();
  readonly step = model.required<ShiftClosingStep>();

  readonly savedForLater = output<void>();
  readonly confirmed = output<void>();
  readonly cancelled = output<string | undefined>();
  readonly finished = output<void>();

  readonly steps = ['Contar caja', 'Confirmar'];
  readonly askingReason = signal<boolean>(false);
  readonly cancelReason = signal<string>('');

  readonly isCorrection = computed(() => this.shift().status === 'RETURNED');
  readonly hasValidCount = computed(() => {
    const counted = this.draft().actualCash;
    return typeof counted === 'number' && counted >= 0;
  });

  patch(change: Partial<ShiftCountDraft>): void {
    this.draft.update((draft) => ({ ...draft, ...change }));
  }

  requestCancel(): void {
    if (this.cancelMode() === 'with-reason') {
      this.askingReason.set(true);
    } else {
      this.cancelled.emit(undefined);
    }
  }
}
