import { DatePipe } from '@angular/common';
import { Component, effect, inject, input, output, signal, untracked } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ATTRIBUTION_SOURCE_DETAIL, VisitReview } from '../../../../core/models/attribution.models';
import { AttributionService } from '../../../../core/services/attribution.service';
import { NotificationService } from '../../../../core/services/notification.service';
import { DrawerComponent } from '../../../../shared/components/ui';

/** Corrige a qué disciplinas cuenta un ingreso. */
@Component({
  selector: 'app-adjust-visit-drawer',
  standalone: true,
  imports: [DatePipe, FormsModule, DrawerComponent],
  host: { class: 'contents' },
  template: `
    <app-drawer
      [isOpen]="visit() !== null"
      title="Ajustar disciplinas"
      [subtitle]="memberName() + ' · ' + (visit()?.checkedInAt | date: 'dd/MM/yyyy HH:mm' : timezone())"
      [hasFooter]="true"
      width="md"
      (closed)="closed.emit()"
    >
      @if (visit(); as current) {
        <div class="space-y-4" data-testid="adjust-visit-drawer">
          <p class="rounded-md bg-surface-muted border border-border p-3 text-xs text-link">
            {{ current.source ? sourceDetail[current.source] : 'Pendiente de revisión' }}
          </p>

          @if (current.paid) {
            <p role="alert" data-testid="visit-paid-notice" class="rounded-md bg-lightwarning p-3 text-xs font-semibold text-warning">
              Este ingreso está en un período ya pagado: no se puede cambiar.
            </p>
          }

          <fieldset class="space-y-2" [disabled]="current.paid">
            <legend class="text-xs font-bold text-link mb-2">¿A qué disciplina vino?</legend>
            @for (option of current.options; track option.disciplineId) {
              <label class="flex items-center gap-2 rounded-md border border-border p-2.5 text-xs text-link cursor-pointer">
                <input
                  type="checkbox"
                  [attr.data-testid]="'visit-discipline-' + option.disciplineId"
                  [checked]="selected().includes(option.disciplineId)"
                  [disabled]="current.paid"
                  (change)="toggle(option.disciplineId)"
                />
                <span>{{ option.name }}</span>
              </label>
            }
          </fieldset>

          <label class="block text-xs font-semibold text-link">
            Nota (opcional)
            <textarea
              rows="2"
              maxlength="255"
              [disabled]="current.paid"
              [ngModel]="notes()"
              (ngModelChange)="notes.set($event)"
              class="mt-1 w-full rounded-md border border-border bg-surface px-3 py-2 text-xs text-link focus:border-primary focus:outline-none"
            ></textarea>
          </label>
        </div>
      }

      <div drawerFooter class="flex flex-wrap justify-end gap-2">
        @if (visit()?.source === 'OPERATOR_OVERRIDE' && !visit()?.paid) {
          <button type="button" data-testid="revert-visit-adjustment-btn" [disabled]="saving()" (click)="save([])"
            class="px-3 py-1.5 rounded-md border border-border text-xs font-semibold cursor-pointer disabled:opacity-50">
            Volver a cálculo automático
          </button>
        }
        <button type="button" data-testid="save-visit-adjustment-btn" [disabled]="saving() || selected().length === 0 || visit()?.paid"
          (click)="save(selected())"
          class="px-3 py-1.5 rounded-md bg-primary text-white text-xs font-bold cursor-pointer disabled:opacity-50">
          Guardar ajuste
        </button>
      </div>
    </app-drawer>
  `,
})
export class AdjustVisitDrawerComponent {
  private readonly attribution = inject(AttributionService);
  private readonly notifications = inject(NotificationService, { optional: true });

  readonly visit = input<VisitReview | null>(null);
  readonly memberName = input('');
  readonly timezone = input('America/La_Paz');
  readonly saved = output<void>();
  readonly closed = output<void>();

  readonly sourceDetail = ATTRIBUTION_SOURCE_DETAIL;
  readonly selected = signal<string[]>([]);
  readonly notes = signal('');
  readonly saving = signal(false);

  constructor() {
    effect(() => {
      const visit = this.visit();
      untracked(() => {
        this.selected.set(visit?.disciplineIds ?? []);
        this.notes.set(visit?.notes ?? '');
        this.saving.set(false);
      });
    });
  }

  toggle(disciplineId: string): void {
    this.selected.update((list) =>
      list.includes(disciplineId) ? list.filter((id) => id !== disciplineId) : [...list, disciplineId]
    );
  }

  save(disciplineIds: string[]): void {
    const visit = this.visit();
    if (!visit) return;
    this.saving.set(true);
    this.attribution.adjustVisit(visit.attendanceId, disciplineIds, this.notes().trim() || null).subscribe({
      next: () => {
        this.saving.set(false);
        this.notifications?.success('Ingreso ajustado.');
        this.saved.emit();
      },
      error: () => this.saving.set(false),
    });
  }
}
