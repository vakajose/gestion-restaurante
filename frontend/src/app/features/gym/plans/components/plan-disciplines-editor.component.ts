import { Component, computed, effect, inject, input, output, signal, untracked } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { Observable, Subject, catchError, of, switchMap, tap } from 'rxjs';
import { PlanDiscipline } from '../../../../core/models/attribution.models';
import { DisciplineDto, ScheduleSpaceDto } from '../../../../core/models/scheduling.models';
import { AttributionService } from '../../../../core/services/attribution.service';
import { SchedulingService } from '../../../../core/services/scheduling.service';

/** Disciplinas que habilita un plan y cuánto de lo pagado toca a cada una. El orden es la prioridad. */
@Component({
  selector: 'app-plan-disciplines-editor',
  standalone: true,
  imports: [FormsModule],
  template: `
    <div class="space-y-3" data-testid="plan-disciplines-editor">
      @for (item of items(); track item.disciplineId; let i = $index) {
        <div class="rounded-lg border border-border p-3 space-y-2">
          <div class="flex items-center gap-2">
            <span class="text-xs font-bold text-bodytext">{{ i + 1 }}.</span>
            <select aria-label="Disciplina" [class]="fieldClass + ' flex-1'" [ngModel]="item.disciplineId"
              (ngModelChange)="patch(i, { disciplineId: $event })">
              @for (option of optionsFor(item.disciplineId); track option.id) {
                <option [value]="option.id">{{ option.name }}</option>
              }
            </select>
            <button type="button" [attr.data-testid]="'discipline-up-' + i" aria-label="Subir prioridad"
              [disabled]="i === 0" (click)="moveUp(i)" class="px-2 cursor-pointer disabled:opacity-30">↑</button>
            <button type="button" aria-label="Bajar prioridad" [disabled]="i === items().length - 1"
              (click)="moveUp(i + 1)" class="px-2 cursor-pointer disabled:opacity-30">↓</button>
            <button type="button" (click)="remove(i)" class="text-xs font-semibold text-error cursor-pointer">Quitar</button>
          </div>
          <div class="grid grid-cols-2 gap-2">
            <label class="text-xs font-semibold text-link">
              Salón
              <select [class]="fieldClass + ' w-full'" [ngModel]="item.spaceId ?? ''"
                (ngModelChange)="patch(i, { spaceId: $event || null })">
                <option value="">Cualquiera</option>
                @for (space of spaces(); track space.id) {
                  <option [value]="space.id">{{ space.name }}</option>
                }
              </select>
            </label>
            <label class="text-xs font-semibold text-link">
              Cupo diario
              <input type="number" min="1" placeholder="Sin límite" [class]="fieldClass + ' w-full'"
                [ngModel]="item.dailyLimit" (ngModelChange)="patch(i, { dailyLimit: $event ? +$event : null })" />
            </label>
            <label class="text-xs font-semibold text-link">
              Horario
              <select [class]="fieldClass + ' w-full'" [ngModel]="item.scheduleMode"
                (ngModelChange)="patch(i, { scheduleMode: $event })">
                <option value="OPEN">Libre</option>
                <option value="REFERENTIAL">De referencia</option>
              </select>
            </label>
            <label class="text-xs font-semibold text-link">
              Reparto %
              <input type="number" min="0" max="100" step="0.01" [class]="fieldClass + ' w-full'"
                [ngModel]="item.revenueWeightPct" (ngModelChange)="patch(i, { revenueWeightPct: +$event || 0 })" />
            </label>
          </div>
        </div>
      } @empty {
        <p class="text-xs text-bodytext">
          Sin disciplinas: los ingresos se cuentan por horario, sin repartir el plan.
        </p>
      }

      <button type="button" data-testid="add-discipline-btn" [disabled]="!loaded() || unused().length === 0" (click)="add()"
        class="w-full rounded-lg border border-dashed border-primary/50 py-2 text-xs font-semibold text-primary cursor-pointer disabled:opacity-40">
        Agregar disciplina
      </button>

      @if (items().length > 0) {
        <p class="text-xs font-bold text-link" data-testid="weights-total">Total del reparto: {{ total() }} %</p>
      }
      @if (error()) {
        <p role="alert" class="text-xs font-semibold text-error">{{ error() }}</p>
      }
      @if (warnings().length > 0) {
        <ul role="status" data-testid="discipline-warnings"
          class="space-y-1 rounded-md border border-warning/40 bg-lightwarning p-3 text-xs text-link">
          @for (warning of warnings(); track warning) {
            <li>{{ warning }}</li>
          }
        </ul>
      }
    </div>
  `,
})
export class PlanDisciplinesEditorComponent {
  private readonly attribution = inject(AttributionService);
  private readonly scheduling = inject(SchedulingService);

  readonly planId = input<string | null>(null);
  /** Sucursal única del plan; vacía si se usa en varias. */
  readonly planBranchId = input<string | null>(null);
  readonly branchId = input<string | null>(null);
  readonly changed = output<void>();

  readonly fieldClass =
    'mt-1 text-xs py-2 px-2 rounded-md bg-surface text-link border border-border focus:border-primary focus:outline-none';

  readonly items = signal<PlanDiscipline[]>([]);
  readonly catalog = signal<DisciplineDto[]>([]);
  readonly spaces = signal<ScheduleSpaceDto[]>([]);
  readonly warnings = signal<string[]>([]);
  /** Mientras no se sabe qué tenía el plan no se puede editar ni sobrescribir. */
  readonly loaded = signal(false);
  private readonly dirty = signal(false);
  /** Hay cambios sin guardar respecto a lo que tenía el plan. */
  readonly hasChanges = computed(() => this.loaded() && this.dirty());
  private readonly check = new Subject<void>();

  private readonly available = computed(() =>
    this.catalog().filter((d) => !d.branchId || d.branchId === this.planBranchId())
  );
  readonly unused = computed(() =>
    this.available().filter((d) => !this.items().some((item) => item.disciplineId === d.id))
  );
  readonly total = computed(
    () => Math.round(this.items().reduce((sum, item) => sum + (item.revenueWeightPct || 0), 0) * 100) / 100
  );
  readonly error = computed(() => {
    if (this.items().length === 0) return null;
    if (this.loaded() && this.items().some((item) => !this.available().some((d) => d.id === item.disciplineId))) {
      return 'Hay disciplinas que no están disponibles para el alcance de sucursales de este plan.';
    }
    return this.total() === 100 ? null : 'El reparto entre disciplinas debe sumar 100 %.';
  });

  constructor() {
    this.check
      .pipe(
        switchMap(() => {
          const branchId = this.branchId();
          return branchId && this.items().length > 0
            ? this.attribution.disciplineWarnings(branchId, this.items()).pipe(catchError(() => of([])))
            : of([]);
        }),
        takeUntilDestroyed()
      )
      .subscribe((warnings) => this.warnings.set(warnings));

    effect(() => {
      const planId = this.planId();
      untracked(() => this.load(planId));
    });
  }

  optionsFor(selected: string): DisciplineDto[] {
    return this.catalog().filter((d) => d.id === selected || this.unused().some((u) => u.id === d.id));
  }

  add(): void {
    const next = this.unused()[0];
    this.change((items) => this.evenly([...items, { disciplineId: next.id, scheduleMode: 'OPEN', revenueWeightPct: 0 }]));
  }

  remove(index: number): void {
    this.change((items) => this.evenly(items.filter((_, i) => i !== index)));
  }

  moveUp(index: number): void {
    this.change((items) => {
      const next = [...items];
      [next[index - 1], next[index]] = [next[index], next[index - 1]];
      return next;
    });
  }

  patch(index: number, change: Partial<PlanDiscipline>): void {
    this.change((items) => items.map((item, i) => (i === index ? { ...item, ...change } : item)));
  }

  /** Guarda solo si hubo cambios, para no sobrescribir el plan con una lista que aún no cargó. */
  save(planId: string): Observable<unknown> {
    if (!this.loaded() || !this.dirty()) return of(null);
    const payload = this.items().map((item) => ({
      disciplineId: item.disciplineId,
      spaceId: item.spaceId ?? null,
      scheduleMode: item.scheduleMode,
      dailyLimit: item.dailyLimit ?? null,
      revenueWeightPct: item.revenueWeightPct,
    }));
    return this.attribution.savePlanDisciplines(planId, payload).pipe(tap(() => this.dirty.set(false)));
  }

  private change(update: (items: PlanDiscipline[]) => PlanDiscipline[]): void {
    this.items.update(update);
    this.dirty.set(true);
    this.changed.emit();
    this.check.next();
  }

  /** Reparto por igual; los céntimos sobrantes van a la primera. */
  private evenly(items: PlanDiscipline[]): PlanDiscipline[] {
    if (items.length === 0) return items;
    const share = Math.floor(10000 / items.length);
    const rest = 10000 - share * items.length;
    return items.map((item, i) => ({ ...item, revenueWeightPct: (share + (i === 0 ? rest : 0)) / 100 }));
  }

  private load(planId: string | null): void {
    this.loaded.set(false);
    this.dirty.set(false);
    this.items.set([]);
    this.warnings.set([]);
    this.scheduling.listSpaces(this.branchId(), 'ACTIVE').subscribe({ next: (rows) => this.spaces.set(rows) });
    this.scheduling.listDisciplines(null, 'ACTIVE').subscribe({
      next: (catalog) => {
        this.catalog.set(catalog);
        if (!planId) {
          this.loaded.set(true);
          return;
        }
        this.attribution.getPlanDisciplines(planId).subscribe({
          next: (items) => {
            this.items.set(items);
            this.loaded.set(true);
            this.check.next();
          },
        });
      },
    });
  }
}
