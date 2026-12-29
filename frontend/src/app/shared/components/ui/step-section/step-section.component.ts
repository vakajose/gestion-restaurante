import { Component, input, output } from '@angular/core';
import { IconComponent } from '../icon/icon.component';

/**
 * Paso colapsable reutilizable para drawers y flujos extensos.
 * Al contraerse muestra un resumen de texto plano en 1 línea y botón "Editar"
 * sin desmontar el contenido del DOM, evitando scrollbars innecesarios.
 */
@Component({
  selector: 'app-step-section',
  standalone: true,
  imports: [IconComponent],
  template: `
    <section
      [attr.data-testid]="testId() || null"
      class="rounded-xl border transition-colors duration-200 overflow-hidden"
      [class.border-primary/40]="expanded()"
      [class.bg-surface]="expanded()"
      [class.shadow-xs]="expanded()"
      [class.border-border]="!expanded()"
      [class.bg-surface-muted/40]="!expanded()"
    >
      <button
        type="button"
        [attr.aria-expanded]="expanded()"
        [attr.data-testid]="testId() ? testId() + '-header' : null"
        (click)="headerClick.emit()"
        class="w-full px-4 py-3 flex items-center justify-between gap-3 text-left cursor-pointer hover:bg-surface-muted/60 transition-colors"
      >
        <div class="flex items-center gap-3 min-w-0 flex-1">
          <span
            class="w-7 h-7 rounded-full text-xs font-bold flex items-center justify-center shrink-0 transition-colors"
            [class.bg-primary]="expanded()"
            [class.text-white]="expanded() || completed()"
            [class.bg-success]="!expanded() && completed()"
            [class.bg-surface-muted]="!expanded() && !completed()"
            [class.text-bodytext]="!expanded() && !completed()"
            [class.border]="!expanded() && !completed()"
            [class.border-border]="!expanded() && !completed()"
          >
            @if (!expanded() && completed()) {
              ✓
            } @else {
              {{ stepNumber() }}
            }
          </span>

          <div class="min-w-0 flex-1">
            <h4 class="text-xs font-bold uppercase tracking-wider text-link truncate">
              {{ title() }}
            </h4>
            @if (!expanded() && summary()) {
              <p
                [attr.data-testid]="testId() ? testId() + '-summary' : null"
                class="text-xs text-bodytext truncate mt-0.5"
              >
                {{ summary() }}
              </p>
            } @else if (expanded() && subtitle()) {
              <p class="text-[11px] text-bodytext truncate mt-0.5">
                {{ subtitle() }}
              </p>
            }
          </div>
        </div>

        <div class="flex items-center gap-1.5 shrink-0">
          @if (!expanded()) {
            <span class="text-[11px] font-semibold text-primary">{{ editLabel() }}</span>
          }
          <app-icon
            name="alt-arrow-down"
            size="xs"
            class="text-bodytext transition-transform duration-200"
            [class.rotate-180]="expanded()"
          ></app-icon>
        </div>
      </button>

      <div class="tecton-expandable" [class.is-open]="expanded()">
        <div class="tecton-expandable-inner">
          <div class="px-4 pb-4 pt-3 border-t border-border/70">
            <ng-content></ng-content>
          </div>
        </div>
      </div>
    </section>
  `,
})
export class StepSectionComponent {
  readonly stepNumber = input.required<number>();
  readonly title = input.required<string>();
  readonly subtitle = input<string>('');
  readonly summary = input<string>('');
  readonly expanded = input<boolean>(false);
  readonly completed = input<boolean>(false);
  readonly editLabel = input<string>('Editar');
  readonly testId = input<string>('');

  readonly headerClick = output<void>();
}
