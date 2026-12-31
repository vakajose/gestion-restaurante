import { Component, computed, effect, input, output, signal, untracked } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ButtonComponent, ModalComponent } from '../../../../shared/components/ui';

export interface PlanCloneRequest {
  name: string;
  deactivateOriginal: boolean;
}

/** Aviso antes de cambiar las disciplinas de un plan que puede estar en uso. */
@Component({
  selector: 'app-plan-change-modal',
  standalone: true,
  imports: [FormsModule, ModalComponent, ButtonComponent],
  template: `
    <app-modal
      [isOpen]="isOpen()"
      title="Este plan puede tener socios"
      [hasCustomFooter]="true"
      [closeOnBackdrop]="false"
      (closeModal)="closed.emit()"
    >
      <p class="text-xs text-bodytext">
        Si cambias sus disciplinas o porcentajes, los períodos que aún no liquidaste se calcularán con los valores nuevos.
        Para no afectarlos, crea un plan nuevo con estos cambios y úsalo desde ahora.
      </p>

      <label class="block text-xs font-semibold text-link">
        Nombre del plan nuevo
        <input
          type="text"
          data-testid="clone-plan-name"
          maxlength="120"
          [ngModel]="name()"
          (ngModelChange)="name.set($event)"
          class="mt-1 w-full rounded-md border border-border bg-surface px-3 py-2 text-xs text-link focus:border-primary focus:outline-none"
        />
      </label>
      @if (sameName()) {
        <p role="alert" class="text-xs text-error">Usa un nombre distinto al del plan original.</p>
      }

      <label class="flex items-start gap-2 text-xs text-link cursor-pointer">
        <input
          type="checkbox"
          data-testid="clone-plan-deactivate"
          [checked]="deactivate()"
          (change)="deactivate.set(!deactivate())"
        />
        <span>Desactivar «{{ originalName() }}» para que ya no se asigne. No se archiva y quienes ya lo tienen no cambian.</span>
      </label>
      @if (!deactivate()) {
        <p class="text-[11px] text-bodytext">
          Las reglas de venta y de alta se quedan en el plan original; el nuevo se asigna a mano.
        </p>
      }

      <div modalFooter class="flex flex-wrap justify-end gap-2">
        <app-button variant="neutral" [disabled]="saving()" (btnClick)="closed.emit()">Cancelar</app-button>
        <app-button variant="neutral" data-testid="change-same-plan-btn" [disabled]="saving()" (btnClick)="changeSame.emit()">
          Cambiar este plan
        </app-button>
        <app-button
          variant="primary"
          data-testid="clone-plan-btn"
          [disabled]="saving() || !name().trim() || sameName()"
          (btnClick)="clone.emit({ name: name().trim(), deactivateOriginal: deactivate() })"
        >
          Crear plan nuevo
        </app-button>
      </div>
    </app-modal>
  `,
})
export class PlanChangeModalComponent {
  readonly isOpen = input(false);
  readonly originalName = input('');
  readonly suggestedName = input('');
  readonly saving = input(false);
  readonly clone = output<PlanCloneRequest>();
  readonly changeSame = output<void>();
  readonly closed = output<void>();

  readonly name = signal('');
  readonly deactivate = signal(true);
  readonly sameName = computed(() => this.name().trim().toLowerCase() === this.originalName().trim().toLowerCase());

  constructor() {
    effect(() => {
      if (!this.isOpen()) return;
      untracked(() => {
        const suggested = this.suggestedName().trim();
        const original = this.originalName().trim();
        this.name.set(suggested && suggested !== original ? suggested : `${original} (nuevo)`);
        this.deactivate.set(true);
      });
    });
  }
}
