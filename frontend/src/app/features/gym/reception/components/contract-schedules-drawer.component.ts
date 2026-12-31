import { Component, effect, inject, input, output, signal, untracked } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { forkJoin } from 'rxjs';
import { ContractSchedule } from '../../../../core/models/attribution.models';
import { ShiftTemplateDto } from '../../../../core/models/scheduling.models';
import { AttributionService } from '../../../../core/services/attribution.service';
import { NotificationService } from '../../../../core/services/notification.service';
import { SchedulingService } from '../../../../core/services/scheduling.service';
import { DrawerComponent } from '../../../../shared/components/ui';

export interface ScheduledContract {
  id: string;
  planId: string;
  customerName?: string | null;
  planName?: string | null;
}

const DAYS = [
  { code: 'MON', label: 'Lu' },
  { code: 'TUE', label: 'Ma' },
  { code: 'WED', label: 'Mi' },
  { code: 'THU', label: 'Ju' },
  { code: 'FRI', label: 'Vi' },
  { code: 'SAT', label: 'Sá' },
  { code: 'SUN', label: 'Do' },
];

/** Horario habitual del socio en este contrato; ayuda a saber a qué clase viene. */
@Component({
  selector: 'app-contract-schedules-drawer',
  standalone: true,
  imports: [FormsModule, DrawerComponent],
  host: { class: 'contents' },
  template: `
    <app-drawer
      [isOpen]="contract() !== null"
      [title]="'Suscripción de ' + (contract()?.customerName ?? '')"
      [subtitle]="contract()?.planName ?? ''"
      [isDirty]="dirty()"
      [hasFooter]="true"
      width="md"
      (closed)="closed.emit()"
    >
      <div class="space-y-3" data-testid="contract-schedules-drawer">
        <div>
          <h4 class="text-xs font-bold text-link">Horarios del contrato</h4>
          <p class="text-[11px] text-bodytext">Opcional. Ayuda a saber a qué clase viene el socio</p>
        </div>

        @if (loading()) {
          <p class="text-xs text-bodytext">Cargando horarios...</p>
        } @else if (disciplines().length === 0) {
          <p class="rounded-md border border-border bg-surface-muted p-3 text-xs text-bodytext">
            Este plan no tiene disciplinas configuradas.
          </p>
        } @else {
          @for (row of rows(); track $index; let i = $index) {
            <div class="rounded-lg border border-border p-3 space-y-2">
              <div class="flex items-end gap-2">
                <label class="flex-1 text-xs font-semibold text-link">
                  Disciplina
                  <select [class]="fieldClass" [disabled]="!canManage()" [ngModel]="row.disciplineId"
                    (ngModelChange)="patch(i, { disciplineId: $event, shiftTemplateId: null })">
                    @for (discipline of disciplines(); track discipline.id) {
                      <option [value]="discipline.id">{{ discipline.name }}</option>
                    }
                  </select>
                </label>
                @if (canManage()) {
                  <button type="button" (click)="remove(i)" class="px-2 py-2 text-xs font-semibold text-error cursor-pointer">
                    Quitar
                  </button>
                }
              </div>

              <div class="flex flex-wrap gap-1" role="group" aria-label="Días">
                @for (day of days; track day.code) {
                  <button type="button" [attr.data-testid]="'schedule-day-' + i + '-' + day.code"
                    [attr.aria-pressed]="row.daysOfWeek.includes(day.code)" [disabled]="!canManage()"
                    (click)="toggleDay(i, day.code)"
                    class="px-2.5 py-1 rounded-full border text-[11px] font-semibold cursor-pointer"
                    [class.bg-primary]="row.daysOfWeek.includes(day.code)"
                    [class.text-white]="row.daysOfWeek.includes(day.code)"
                    [class.border-border]="!row.daysOfWeek.includes(day.code)">
                    {{ day.label }}
                  </button>
                }
                <span class="self-center text-[11px] text-bodytext">Sin marcar: todos los días</span>
              </div>

              <label class="block text-xs font-semibold text-link">
                Turno
                <select [class]="fieldClass" [disabled]="!canManage()" [ngModel]="row.shiftTemplateId ?? ''"
                  (ngModelChange)="pickTemplate(i, $event)">
                  <option value="">Horario personalizado</option>
                  @for (template of templatesOf(row.disciplineId); track template.id) {
                    <option [value]="template.id">{{ templateLabel(template) }}</option>
                  }
                </select>
              </label>

              @if (!row.shiftTemplateId) {
                <div class="grid grid-cols-2 gap-2">
                  <label class="text-xs font-semibold text-link">
                    Desde
                    <input type="time" [class]="fieldClass" [disabled]="!canManage()" [ngModel]="row.from"
                      (ngModelChange)="patch(i, { from: $event })" />
                  </label>
                  <label class="text-xs font-semibold text-link">
                    Hasta
                    <input type="time" [class]="fieldClass" [disabled]="!canManage()" [ngModel]="row.to"
                      (ngModelChange)="patch(i, { to: $event })" />
                  </label>
                </div>
              }

              @if (spaces().length > 0) {
                <label class="block text-xs font-semibold text-link">
                  Salón
                  <select [class]="fieldClass" [attr.data-testid]="'schedule-space-' + i" [disabled]="!canManage()" [ngModel]="row.spaceId ?? ''"
                    (ngModelChange)="patch(i, { spaceId: $event || null })">
                    <option value="">Cualquiera</option>
                    @for (space of spaces(); track space.id) {
                      <option [value]="space.id">{{ space.name }}</option>
                    }
                  </select>
                </label>
              }
            </div>
          } @empty {
            <p class="text-xs text-bodytext">Sin horario definido</p>
          }

          @if (canManage()) {
            <button type="button" data-testid="add-schedule-btn" (click)="add()"
              class="w-full rounded-lg border border-dashed border-primary/50 py-2 text-xs font-semibold text-primary cursor-pointer">
              Agregar horario
            </button>
          }
        }
      </div>

      <div drawerFooter class="flex justify-end gap-2">
        <button type="button" (click)="closed.emit()" class="px-3 py-1.5 rounded-md border border-border text-xs font-semibold cursor-pointer">
          Cancelar
        </button>
        @if (canManage() && disciplines().length > 0) {
          <button type="button" data-testid="save-schedules-btn" [disabled]="saving() || incomplete()" (click)="save()"
            class="px-3 py-1.5 rounded-md bg-primary text-white text-xs font-bold cursor-pointer disabled:opacity-50">
            Guardar horarios
          </button>
        }
      </div>
    </app-drawer>
  `,
})
export class ContractSchedulesDrawerComponent {
  private readonly attribution = inject(AttributionService);
  private readonly scheduling = inject(SchedulingService);
  private readonly notifications = inject(NotificationService, { optional: true });

  readonly contract = input<ScheduledContract | null>(null);
  readonly branchId = input<string | null>(null);
  readonly canManage = input(true);
  readonly closed = output<void>();

  readonly days = DAYS;
  readonly fieldClass =
    'mt-1 w-full text-xs py-2 px-2 rounded-md bg-surface text-link border border-border focus:border-primary focus:outline-none';

  readonly rows = signal<ContractSchedule[]>([]);
  readonly disciplines = signal<{ id: string; name: string }[]>([]);
  readonly templates = signal<ShiftTemplateDto[]>([]);
  readonly spaces = signal<{ id: string; name: string }[]>([]);
  readonly loading = signal(false);
  readonly saving = signal(false);
  readonly dirty = signal(false);

  constructor() {
    effect(() => {
      const contract = this.contract();
      untracked(() => this.load(contract));
    });
  }

  incomplete(): boolean {
    return this.rows().some((row) => !row.shiftTemplateId && (!row.from || !row.to || row.from >= row.to));
  }

  templatesOf(disciplineId: string): ShiftTemplateDto[] {
    return this.templates().filter((template) => template.disciplineId === disciplineId);
  }

  templateLabel(template: ShiftTemplateDto): string {
    const range = `${template.startTime.slice(0, 5)} - ${template.endTime.slice(0, 5)}`;
    return template.title ? `${template.title} (${range})` : range;
  }

  add(): void {
    const discipline = this.disciplines()[0];
    this.rows.update((rows) => [
      ...rows,
      { disciplineId: discipline.id, shiftTemplateId: null, from: null, to: null, daysOfWeek: [], spaceId: null },
    ]);
    this.dirty.set(true);
  }

  remove(index: number): void {
    this.rows.update((rows) => rows.filter((_, i) => i !== index));
    this.dirty.set(true);
  }

  patch(index: number, change: Partial<ContractSchedule>): void {
    this.rows.update((rows) => rows.map((row, i) => (i === index ? { ...row, ...change } : row)));
    this.dirty.set(true);
  }

  pickTemplate(index: number, templateId: string): void {
    this.patch(index, templateId ? { shiftTemplateId: templateId, from: null, to: null } : { shiftTemplateId: null });
  }

  toggleDay(index: number, code: string): void {
    const current = this.rows()[index].daysOfWeek;
    const next = current.includes(code) ? current.filter((d) => d !== code) : [...current, code];
    this.patch(index, { daysOfWeek: DAYS.map((d) => d.code).filter((d) => next.includes(d)) });
  }

  save(): void {
    const contract = this.contract();
    if (!contract) return;
    this.saving.set(true);
    this.attribution.saveSchedules(contract.id, this.rows()).subscribe({
      next: () => {
        this.saving.set(false);
        this.dirty.set(false);
        this.notifications?.success('Horarios guardados.');
        this.closed.emit();
      },
      error: () => this.saving.set(false),
    });
  }

  private load(contract: ScheduledContract | null): void {
    this.rows.set([]);
    this.disciplines.set([]);
    this.dirty.set(false);
    this.saving.set(false);
    if (!contract) return;
    this.loading.set(true);
    forkJoin({
      plan: this.attribution.getPlanDisciplines(contract.planId),
      schedules: this.attribution.getSchedules(contract.id),
      catalog: this.scheduling.listDisciplines(),
      templates: this.scheduling.listTemplates(this.branchId(), true),
      spaces: this.scheduling.listSpaces(this.branchId(), 'ACTIVE'),
    }).subscribe({
      next: ({ plan, schedules, catalog, templates, spaces }) => {
        if (this.contract()?.id !== contract.id) return;
        this.disciplines.set(
          plan.map((entry) => ({
            id: entry.disciplineId,
            name: catalog.find((d) => d.id === entry.disciplineId)?.name ?? 'Disciplina',
          }))
        );
        this.templates.set(templates);
        this.spaces.set(spaces);
        this.rows.set(
          schedules.map((row) => ({ ...row, from: row.from?.slice(0, 5) ?? null, to: row.to?.slice(0, 5) ?? null }))
        );
        this.loading.set(false);
      },
      error: () => this.loading.set(false),
    });
  }
}
