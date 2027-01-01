import { DecimalPipe } from '@angular/common';
import { Component, computed, effect, inject, input, linkedSignal, output, signal, untracked } from '@angular/core';
import { CounterCountDto, CounterEntry, toCounterEntries, toCounterRequest } from '../../../core/models/counter.models';
import { CashShiftDto } from '../../../core/models/finance.models';
import { CounterService } from '../../../core/services/counter.service';
import { NotificationService } from '../../../core/services/notification.service';
import {
  BadgeComponent,
  ButtonComponent,
  ExtractionListComponent,
  StackedCellDirective,
  StackedRowsDirective,
  TablePaginationComponent,
} from '../../../shared/components/ui';
import { CounterCountFormComponent } from './counter-count-form.component';

/** El mostrador del turno: verificarlo al abrir y consultar lo anotado (especificación §4.4). */
@Component({
  selector: 'app-counter-tab',
  standalone: true,
  imports: [
    DecimalPipe,
    BadgeComponent,
    ButtonComponent,
    ExtractionListComponent,
    StackedCellDirective,
    StackedRowsDirective,
    TablePaginationComponent,
    CounterCountFormComponent,
  ],
  host: { class: 'block', 'data-testid': 'counter-tab' },
  template: `
    @if (loadFailed()) {
      <p role="alert" data-testid="counter-error" class="py-12 text-center text-sm text-bodytext">
        No se pudo cargar el mostrador.
      </p>
    } @else if (count(); as current) {
      <div class="flex flex-col gap-4">
        @if (needsVerification()) {
          <div>
            <h2 class="text-lg font-bold text-link">Verifica {{ current.counterName }}</h2>
            <p class="text-sm text-bodytext mt-1">
              Confirma lo que hay antes de vender y corrige lo que no coincida. Las diferencias quedan anotadas y no se
              cargan a tu turno. Solo se verifica una vez.
            </p>
          </div>
          <app-counter-count-form [(entries)]="entries" [requireZeroReason]="false"></app-counter-count-form>
          <div class="flex justify-end">
            <app-button
              data-testid="btn-verify-counter"
              variant="primary"
              [loading]="saving()"
              [disabled]="!complete()"
              (btnClick)="verify()"
            >
              Confirmar mostrador
            </app-button>
          </div>
        } @else {
          <div class="flex flex-wrap items-center gap-2">
            <h2 class="text-lg font-bold text-link">{{ current.counterName }}</h2>
            @if (current.verifiedAt) {
              <app-badge data-testid="counter-verified" color="success" size="sm">Verificado al abrir</app-badge>
            } @else {
              <app-badge color="warning" size="sm">Sin verificar</app-badge>
            }
          </div>
          <div class="rounded-md border border-border bg-surface">
            <table appStackedRows class="w-full text-left text-sm border-collapse">
              <thead class="bg-canvas border-b border-border text-[11px] font-semibold text-bodytext">
                <tr>
                  <th class="py-2.5 px-3">Producto</th>
                  <th class="py-2.5 px-3 text-right">Al abrir</th>
                  <th class="py-2.5 px-3 text-right">Diferencia al abrir</th>
                </tr>
              </thead>
              <tbody class="divide-y divide-border">
                @for (line of visible(); track line.itemId) {
                  <tr role="row" [attr.data-testid]="'counter-line-' + line.code">
                    <td appStackedCell="title" class="py-2.5 px-3">
                      <span class="block font-semibold text-link">{{ line.name }}</span>
                      <span class="text-xs text-bodytext">{{ line.code }} · {{ line.unit }}</span>
                    </td>
                    <td appStackedCell="value" stackedLabel="Al abrir" class="py-2.5 px-3 text-right font-mono">
                      {{ line.openingQuantity === null ? '—' : (line.openingQuantity | number: '1.0-2') }}
                    </td>
                    <td appStackedCell="value" stackedLabel="Diferencia al abrir" class="py-2.5 px-3 text-right font-mono">
                      {{ line.openingDifference === null ? '—' : (line.openingDifference | number: '1.0-2') }}
                    </td>
                  </tr>
                }
              </tbody>
            </table>
            <app-table-pagination
              [page]="page()"
              [pageSize]="pageSize()"
              [totalItems]="current.lines.length"
              itemLabel="productos"
              (pageChange)="page.set($event)"
              (pageSizeChange)="pageSize.set($event)"
            ></app-table-pagination>
          </div>
        }
        <app-extraction-list [extractions]="current.extractions ?? []"></app-extraction-list>
      </div>
    } @else {
      <p class="py-12 text-center text-sm text-bodytext">Cargando mostrador...</p>
    }
  `,
})
export class CounterTabComponent {
  private readonly counterService = inject(CounterService);
  private readonly notifService = inject(NotificationService);

  readonly shift = input.required<CashShiftDto>();
  readonly verified = output<void>();

  readonly count = signal<CounterCountDto | null>(null);
  readonly entries = signal<CounterEntry[]>([]);
  readonly loadFailed = signal(false);
  readonly saving = signal(false);

  readonly pageSize = signal(10);
  readonly page = linkedSignal({ source: () => [this.shift().id, this.pageSize()], computation: () => 0 });
  readonly visible = computed(() => {
    const start = this.page() * this.pageSize();
    return (this.count()?.lines ?? []).slice(start, start + this.pageSize());
  });

  readonly needsVerification = computed(() => this.shift().status === 'OPEN' && !!this.count() && !this.count()!.verifiedAt);
  readonly complete = computed(() => this.entries().every((entry) => typeof entry.quantity === 'number' && entry.quantity >= 0));

  constructor() {
    const shiftId = computed(() => this.shift().id);
    effect(() => {
      const id = shiftId();
      untracked(() => this.load(id));
    });
  }

  verify(): void {
    this.saving.set(true);
    this.counterService.verify(this.shift().id, toCounterRequest(this.entries())).subscribe({
      next: (count) => {
        this.saving.set(false);
        this.count.set(count);
        this.notifService.success('Mostrador verificado.');
        this.verified.emit();
      },
      error: (err) => {
        this.saving.set(false);
        this.notifService.error(err.error?.detail || 'No se pudo verificar el mostrador.');
      },
    });
  }

  private load(shiftId: string): void {
    this.count.set(null);
    this.loadFailed.set(false);
    this.counterService.get(shiftId).subscribe({
      next: (count) => {
        this.count.set(count);
        this.entries.set(toCounterEntries(count, (line) => line.openingQuantity));
      },
      error: () => this.loadFailed.set(true),
    });
  }
}
