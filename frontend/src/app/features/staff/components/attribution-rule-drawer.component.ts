import { Component, computed, effect, input, output, signal, untracked } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ATTRIBUTION_STEP_LABELS, AttributionRule, AttributionStep } from '../../../core/models/attribution.models';
import { DrawerComponent } from '../../../shared/components/ui';

export interface AttributionPreset {
  key: string;
  label: string;
  description: string;
  chain: AttributionStep[];
}

export const ATTRIBUTION_PRESETS: AttributionPreset[] = [
  {
    key: 'priority',
    label: 'Prioridad automática',
    description: 'Cada ingreso cuenta a la disciplina que corresponde por hora, prioridad y cupo del plan.',
    chain: ['PRIORITY_CASCADE'],
  },
  {
    key: 'schedule',
    label: 'Horario del contrato + respaldo automático',
    description: 'Recomendado. Primero el ajuste del operador, luego el horario habitual del socio y al final la prioridad.',
    chain: ['OPERATOR_OVERRIDE', 'PREFERRED_SCHEDULE_MATCH', 'PRIORITY_CASCADE'],
  },
  {
    key: 'manual',
    label: 'Solo asignación manual del operador',
    description: 'Los ingresos quedan pendientes de revisión hasta que alguien elija la disciplina.',
    chain: ['OPERATOR_OVERRIDE'],
  },
];

export function presetLabel(chain: AttributionStep[]): string {
  return ATTRIBUTION_PRESETS.find((preset) => preset.chain.join() === chain.join())?.label ?? 'Regla personalizada';
}

const DEFAULT_RULE: AttributionRule = {
  chain: ['OPERATOR_OVERRIDE', 'PREFERRED_SCHEDULE_MATCH', 'PRIORITY_CASCADE'],
  ordering: 'PLAN_PRIORITY_FIRST',
  preMinutes: 15,
  postMinutes: 15,
  allowCashier: false,
};

const STEPS = Object.keys(ATTRIBUTION_STEP_LABELS) as AttributionStep[];

/** Regla única de la sucursal para decidir a qué disciplina cuenta cada ingreso. */
@Component({
  selector: 'app-attribution-rule-drawer',
  standalone: true,
  imports: [FormsModule, DrawerComponent],
  host: { class: 'contents' },
  template: `
    <app-drawer
      [isOpen]="isOpen()"
      title="Cómo se cuentan los ingresos"
      subtitle="Regla única de esta sucursal"
      [isDirty]="dirty()"
      [hasFooter]="true"
      width="lg"
      (closed)="closed.emit()"
    >
      <div class="space-y-4" data-testid="attribution-rule-drawer">
        <fieldset class="space-y-2">
          <legend class="text-xs font-bold text-link">¿A qué disciplina cuenta cada ingreso?</legend>
          <p class="text-[11px] text-bodytext mb-2">Solo aplica a socios con planes de varias disciplinas</p>
          @for (preset of presets; track preset.key) {
            <button
              type="button"
              [attr.data-testid]="'rule-preset-' + preset.key"
              [attr.aria-pressed]="isPreset(preset)"
              [disabled]="!canWrite()"
              (click)="patch({ chain: preset.chain })"
              class="w-full text-left rounded-lg border p-3 cursor-pointer disabled:cursor-default"
              [class.border-primary]="isPreset(preset)"
              [class.bg-lightprimary]="isPreset(preset)"
              [class.border-border]="!isPreset(preset)"
            >
              <span class="block text-xs font-bold text-link">{{ preset.label }}</span>
              <span class="block text-[11px] text-bodytext">{{ preset.description }}</span>
            </button>
          }
        </fieldset>

        <div class="rounded-lg border border-border">
          <button
            type="button"
            data-testid="rule-advanced-toggle"
            [attr.aria-expanded]="advanced()"
            (click)="advanced.set(!advanced())"
            class="w-full flex justify-between items-center p-3 text-xs font-bold text-link cursor-pointer"
          >
            <span>Ajuste avanzado de reglas</span>
            <span aria-hidden="true">{{ advanced() ? '−' : '+' }}</span>
          </button>

          @if (advanced()) {
            <div class="space-y-3 p-3 pt-0" data-testid="rule-advanced">
              <ol class="space-y-1.5">
                @for (step of orderedSteps(); track step; let index = $index) {
                  <li class="flex items-center gap-2 rounded-md border border-border p-2 text-xs">
                    <input
                      type="checkbox"
                      role="switch"
                      [id]="'rule-step-' + step"
                      [attr.data-testid]="'rule-step-toggle-' + step"
                      [checked]="active(step)"
                      [disabled]="!canWrite()"
                      (change)="toggle(step)"
                    />
                    <label class="flex-1 text-link font-semibold" [for]="'rule-step-' + step">{{ labels[step] }}</label>
                    @if (active(step) && canWrite()) {
                      <button type="button" class="px-2 cursor-pointer disabled:opacity-30" [disabled]="index === 0"
                        [attr.data-testid]="'rule-step-up-' + step" [attr.aria-label]="'Subir ' + labels[step]"
                        (click)="move(index, -1)">↑</button>
                      <button type="button" class="px-2 cursor-pointer disabled:opacity-30"
                        [disabled]="index === draft().chain.length - 1"
                        [attr.data-testid]="'rule-step-down-' + step" [attr.aria-label]="'Bajar ' + labels[step]"
                        (click)="move(index, 1)">↓</button>
                    }
                  </li>
                }
              </ol>

              @if (active('OPERATOR_OVERRIDE')) {
                <label class="flex items-center gap-2 text-xs text-link">
                  <input type="checkbox" data-testid="rule-allow-cashier" [disabled]="!canWrite()"
                    [ngModel]="draft().allowCashier" (ngModelChange)="patch({ allowCashier: !!$event })" />
                  <span>Permitir ajustes a cajeros y recepcionistas que tengan el permiso</span>
                </label>
              }

              @if (active('PRIORITY_CASCADE')) {
                <label class="block text-xs font-semibold text-link">
                  Cómo desempatar entre disciplinas
                  <select data-testid="rule-ordering" [disabled]="!canWrite()" [class]="fieldClass"
                    [ngModel]="draft().ordering" (ngModelChange)="patch({ ordering: $event })">
                    <option value="PLAN_PRIORITY_FIRST">Según prioridad definida en el plan</option>
                    <option value="CHRONOLOGICAL_ORDER">Según orden de llegada en el día</option>
                  </select>
                </label>
              }

              @if (active('PRIORITY_CASCADE') || active('PREFERRED_SCHEDULE_MATCH')) {
                <div class="grid grid-cols-2 gap-2">
                  <label class="text-xs font-semibold text-link">
                    Minutos antes del inicio
                    <input type="number" min="0" max="60" data-testid="rule-pre-minutes" [disabled]="!canWrite()"
                      [class]="fieldClass" [ngModel]="draft().preMinutes"
                      (ngModelChange)="patch({ preMinutes: clamp($event, 60) })" />
                  </label>
                  <label class="text-xs font-semibold text-link">
                    Minutos después del inicio
                    <input type="number" min="0" max="120" data-testid="rule-post-minutes" [disabled]="!canWrite()"
                      placeholder="Toda la clase" [class]="fieldClass" [ngModel]="draft().postMinutes"
                      (ngModelChange)="patch({ postMinutes: $event === null || $event === '' ? null : clamp($event, 120) })" />
                  </label>
                </div>
                <p class="text-[11px] text-bodytext" data-testid="rule-window-example">{{ example() }}</p>
              }
            </div>
          }
        </div>
      </div>

      <div drawerFooter class="flex justify-end gap-2">
        <button type="button" (click)="closed.emit()" class="px-3 py-1.5 rounded-md border border-border text-xs font-semibold cursor-pointer">
          Cancelar
        </button>
        @if (canWrite()) {
          <button
            type="button"
            data-testid="save-attribution-rule-btn"
            [disabled]="draft().chain.length === 0 || saving()"
            (click)="saved.emit(draft())"
            class="px-3 py-1.5 rounded-md bg-primary text-white text-xs font-bold cursor-pointer disabled:opacity-50"
          >
            Guardar regla
          </button>
        }
      </div>
    </app-drawer>
  `,
})
export class AttributionRuleDrawerComponent {
  readonly isOpen = input(false);
  readonly rule = input<AttributionRule | null>(null);
  readonly canWrite = input(true);
  readonly saving = input(false);
  readonly saved = output<AttributionRule>();
  readonly closed = output<void>();

  readonly presets = ATTRIBUTION_PRESETS;
  readonly labels = ATTRIBUTION_STEP_LABELS;
  readonly fieldClass =
    'mt-1 w-full text-xs py-2 px-2 rounded-md bg-surface text-link border border-border focus:border-primary focus:outline-none';

  readonly draft = signal<AttributionRule>(DEFAULT_RULE);
  readonly dirty = signal(false);
  readonly advanced = signal(false);

  readonly orderedSteps = computed(() => {
    const chain = this.draft().chain;
    return [...chain, ...STEPS.filter((step) => !chain.includes(step))];
  });

  readonly example = computed(() => {
    const { preMinutes, postMinutes } = this.draft();
    const clock = (minutes: number) =>
      `${String(Math.floor(minutes / 60)).padStart(2, '0')}:${String(minutes % 60).padStart(2, '0')}`;
    const until = postMinutes === null ? 'el fin de la clase' : clock(7 * 60 + postMinutes);
    return `Clase 07:00 → acepta de ${clock(7 * 60 - preMinutes)} a ${until}`;
  });

  constructor() {
    effect(() => {
      if (!this.isOpen()) return;
      const rule = this.rule();
      untracked(() => {
        this.draft.set(rule ?? DEFAULT_RULE);
        this.dirty.set(false);
        this.advanced.set(false);
      });
    });
  }

  isPreset(preset: AttributionPreset): boolean {
    return preset.chain.join() === this.draft().chain.join();
  }

  active(step: AttributionStep): boolean {
    return this.draft().chain.includes(step);
  }

  patch(change: Partial<AttributionRule>): void {
    this.draft.update((rule) => ({ ...rule, ...change }));
    this.dirty.set(true);
  }

  toggle(step: AttributionStep): void {
    const chain = this.draft().chain;
    this.patch({ chain: chain.includes(step) ? chain.filter((s) => s !== step) : [...chain, step] });
  }

  move(index: number, delta: number): void {
    const chain = [...this.draft().chain];
    [chain[index], chain[index + delta]] = [chain[index + delta], chain[index]];
    this.patch({ chain });
  }

  clamp(value: unknown, max: number): number {
    return Math.min(max, Math.max(0, Math.round(Number(value) || 0)));
  }
}
