import { CommonModule } from '@angular/common';
import { Component, computed, effect, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import {
  CountPreviewLineRequest,
  InventoryCountSessionDto,
} from '../../../core/models/inventory.models';
import { LocalInventoryDraftRepository } from '../../../core/repositories/local-inventory-draft.repository';
import { InventoryService } from '../../../core/services/inventory.service';
import { BadgeComponent } from '../../../shared/components/ui/badge/badge.component';
import { ButtonComponent } from '../../../shared/components/ui/button/button.component';
import { TablePaginationComponent } from '../../../shared/components/ui/table-pagination/table-pagination.component';

export interface CountGridEntry {
  key: string;
  inventoryItemId: string;
  itemCode: string;
  barcode: string;
  itemName: string;
  unit: string;
  categoryId: string | null;
  lotId: string | null;
  lotCode: string | null;
  systemQuantity: number;
  unitCost: number;
  countedQuantity: number | null;
  notes: string;
}

@Component({
  selector: 'app-inventory-counts-tab',
  standalone: true,
  imports: [CommonModule, FormsModule, BadgeComponent, ButtonComponent, TablePaginationComponent],
  template: `
    @if (showHistory()) {
      <section class="tecton-card overflow-hidden">
        <div class="p-4 border-b border-border flex items-center justify-between gap-2">
          <div>
            <h2 class="text-base font-bold text-link">Historial de Conteos Físicos</h2>
            <p class="text-xs text-bodytext">Sesiones auditadas y aplicadas al Kardex.</p>
          </div>
          <app-button variant="neutral" size="sm" (btnClick)="loadHistory(0)">Actualizar</app-button>
        </div>

        <div class="overflow-x-auto">
          <table class="w-full text-left border-collapse text-xs">
            <thead>
              <tr class="bg-surface-muted border-b border-border text-[11px] uppercase text-bodytext">
                <th class="px-4 py-2.5">Sesión</th>
                <th class="px-3 py-2.5">Fecha</th>
                <th class="px-3 py-2.5">Alcance</th>
                <th class="px-3 py-2.5">Estado</th>
                <th class="px-3 py-2.5 text-right">Ítems</th>
                <th class="px-4 py-2.5 text-right">Variación Neta (Bs)</th>
              </tr>
            </thead>
            <tbody class="divide-y divide-border">
              @for (s of inventoryService.countSessions(); track s.id) {
                <tr class="hover:bg-surface-muted/40">
                  <td class="px-4 py-2.5 font-mono font-bold text-link">{{ s.sessionCode }}</td>
                  <td class="px-3 py-2.5 font-mono">{{ s.createdAt | date:'dd/MM/yyyy HH:mm' }}</td>
                  <td class="px-3 py-2.5">{{ s.categoryName || 'Todo el almacén' }}</td>
                  <td class="px-3 py-2.5">
                    <app-badge size="sm" [color]="s.status === 'APPLIED' ? 'success' : s.status === 'DRAFT' ? 'warning' : 'neutral'">
                      {{ s.status === 'APPLIED' ? 'Aplicado' : s.status === 'DRAFT' ? 'Borrador' : 'Cancelado' }}
                    </app-badge>
                  </td>
                  <td class="px-3 py-2.5 text-right tabular-nums">{{ s.totalItemsCounted }}</td>
                  <td class="px-4 py-2.5 text-right tabular-nums font-bold" [ngClass]="s.totalVarianceValue < 0 ? 'text-error' : s.totalVarianceValue > 0 ? 'text-primary' : 'text-success'">
                    Bs {{ s.totalVarianceValue | number:'1.2-2' }}
                  </td>
                </tr>
              } @empty {
                <tr>
                  <td colspan="6" class="px-6 py-8 text-center text-bodytext">Sin sesiones de conteo registradas.</td>
                </tr>
              }
            </tbody>
          </table>
        </div>

        <div class="border-t border-border px-4 py-2.5">
          <app-table-pagination
            [totalItems]="inventoryService.countSessionsTotal()"
            [page]="historyPage()"
            [pageSize]="historySize()"
            itemLabel="sesiones"
            (pageChange)="loadHistory($event)"
            (pageSizeChange)="historySize.set($event); loadHistory(0)"
          ></app-table-pagination>
        </div>
      </section>
    } @else {
      <div class="space-y-4">
        <!-- Session Progress Header -->
        <section class="tecton-card p-4 flex flex-wrap items-center justify-between gap-3">
          <div>
            <h2 class="text-base font-bold text-link">Sesión de Conteo Físico</h2>
            <p class="text-xs text-bodytext">
              Escanea productos en estantería o digita el conteo directo en la cuadrícula para cuadrar diferencias.
            </p>
          </div>
          @if (draftSavedAt()) {
            <span class="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-lightsuccess border border-success/30 text-success text-[11px] font-semibold">
              <span class="w-1.5 h-1.5 rounded-full bg-emerald-500"></span>
              Sesión guardada en esta PC · {{ countedCount() }} de {{ scopedEntries().length }} contados
            </span>
          }
        </section>

        <!-- Scope, Scanner & Variance Filter Toolbar -->
        <section class="tecton-card overflow-hidden">
          <div class="p-3 bg-surface-muted border-b border-border flex flex-wrap items-center justify-between gap-3">
            <div class="flex flex-wrap items-center gap-2">
              <select
                data-testid="count-scope-category"
                [ngModel]="selectedCategoryId()"
                (ngModelChange)="selectedCategoryId.set($event)"
                class="form-control text-xs w-56"
              >
                <option value="">Alcance: Todo el almacén</option>
                @for (cat of inventoryService.categories(); track cat.id) {
                  <option [value]="cat.id">{{ cat.code }} · {{ cat.name }}</option>
                }
              </select>

              <label class="inline-flex items-center gap-1.5 px-2.5 py-1.5 rounded-lg border border-border bg-surface text-xs font-medium text-link cursor-pointer select-none">
                <input type="checkbox" data-testid="blind-count-toggle" [(ngModel)]="blindMode" class="w-3.5 h-3.5 rounded text-primary" />
                <span>Conteo Ciego</span>
              </label>

              <input
                type="text"
                data-testid="count-scanner-input"
                [(ngModel)]="scanInput"
                (keydown.enter)="handleScan($event)"
                placeholder="Pistolear código para sumar +1..."
                class="form-control text-xs font-mono w-60"
              />
            </div>

            <div class="flex flex-wrap gap-1.5 text-[11px]">
              @for (f of filterOptions; track f.key) {
                <button
                  type="button"
                  (click)="varianceFilter.set(f.key)"
                  class="px-2.5 py-1 rounded-full font-semibold border cursor-pointer"
                  [ngClass]="
                    varianceFilter() === f.key
                      ? 'bg-lightprimary border-primary/40 text-primary'
                      : 'bg-surface border-border text-bodytext'
                  "
                >
                  {{ f.label }}
                </button>
              }
            </div>
          </div>

          <!-- Excel-like Count Grid -->
          <div class="overflow-x-auto">
            <table class="w-full text-left border-collapse text-xs" data-testid="physical-count-grid">
              <thead>
                <tr class="bg-surface-muted border-b border-border text-[10px] uppercase tracking-wider text-bodytext">
                  <th class="px-2 py-2 border-r border-border text-center w-9">#</th>
                  <th class="px-3 py-2 border-r border-border">Código / EAN</th>
                  <th class="px-3 py-2 border-r border-border min-w-[200px]">Artículo</th>
                  <th class="px-2 py-2 border-r border-border">Lote</th>
                  @if (!blindMode) {
                    <th class="px-3 py-2 border-r border-border text-right">Stock Sistema</th>
                  }
                  <th class="px-2 py-2 border-r border-border w-32 text-right">Cant. Contada</th>
                  @if (!blindMode) {
                    <th class="px-3 py-2 border-r border-border text-right">Diferencia</th>
                    <th class="px-3 py-2 border-r border-border text-right">Costo WAC</th>
                    <th class="px-3 py-2 border-r border-border text-right">Impacto (Bs)</th>
                  }
                  <th class="px-2 py-2 min-w-[160px]">Observación</th>
                </tr>
              </thead>
              <tbody>
                @for (entry of visibleEntries(); track entry.key; let idx = $index) {
                  @let diff = entry.countedQuantity !== null ? entry.countedQuantity - entry.systemQuantity : null;
                  @let impact = diff !== null ? diff * entry.unitCost : null;
                  <tr class="border-b border-border h-11 hover:bg-surface-muted/30">
                    <td class="px-2 border-r border-border text-center font-mono text-bodytext">{{ idx + 1 }}</td>
                    <td class="px-3 border-r border-border font-mono text-[11px] text-bodytext">
                      {{ entry.itemCode }}
                      @if (entry.barcode) { · {{ entry.barcode }} }
                    </td>
                    <td class="px-3 border-r border-border font-semibold text-link">{{ entry.itemName }}</td>
                    <td class="px-2 border-r border-border font-mono text-[11px] text-bodytext">{{ entry.lotCode || 'Sin lote' }}</td>
                    @if (!blindMode) {
                      <td class="px-3 border-r border-border text-right tabular-nums text-bodytext">
                        {{ entry.systemQuantity | number:'1.0-4' }} {{ entry.unit }}
                      </td>
                    }
                    <td class="p-1.5 border-r border-border">
                      <input
                        type="number"
                        min="0"
                        step="1"
                        [ngModel]="entry.countedQuantity"
                        (ngModelChange)="setCounted(entry.key, $event)"
                        placeholder="—"
                        class="w-full px-2 py-1 rounded border border-border bg-surface text-xs font-mono text-right focus:ring-1 focus:ring-primary outline-none"
                      />
                    </td>
                    @if (!blindMode) {
                      <td class="px-3 border-r border-border text-right whitespace-nowrap">
                        @if (diff === null) {
                          <app-badge color="neutral" size="sm">Pendiente</app-badge>
                        } @else if (diff === 0) {
                          <app-badge color="success" size="sm">0 (Cuadrado)</app-badge>
                        } @else if (diff < 0) {
                          <app-badge color="error" size="sm">{{ diff | number:'1.0-4' }} {{ entry.unit }}</app-badge>
                        } @else {
                          <app-badge color="primary" size="sm">+{{ diff | number:'1.0-4' }} {{ entry.unit }}</app-badge>
                        }
                      </td>
                      <td class="px-3 border-r border-border text-right tabular-nums text-bodytext">
                        Bs {{ entry.unitCost | number:'1.2-2' }}
                      </td>
                      <td
                        class="px-3 border-r border-border text-right tabular-nums font-bold"
                        [ngClass]="impact === null ? 'text-bodytext' : impact < 0 ? 'text-error' : impact > 0 ? 'text-primary' : 'text-success'"
                      >
                        {{ impact === null ? '—' : ('Bs ' + (impact | number:'1.2-2')) }}
                      </td>
                    }
                    <td class="p-1.5">
                      <input
                        type="text"
                        [ngModel]="entry.notes"
                        (ngModelChange)="setNote(entry.key, $event)"
                        placeholder="Nota..."
                        class="w-full px-1.5 py-1 rounded text-xs bg-transparent focus:bg-surface focus:ring-1 focus:ring-primary outline-none"
                      />
                    </td>
                  </tr>
                } @empty {
                  <tr>
                    <td [attr.colspan]="blindMode ? 6 : 10" class="px-6 py-10 text-center text-bodytext">
                      No hay artículos para el alcance y filtro seleccionados.
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        </section>

        <!-- Sticky Reconciliation Footer -->
        <section class="tecton-card p-4 flex flex-wrap items-center justify-between gap-3">
          <div class="text-xs text-bodytext space-x-3 tabular-nums">
            <span>Contados: <strong>{{ countedCount() }}/{{ scopedEntries().length }}</strong></span>
            @if (!blindMode) {
              <span>Variación Neta: <strong [ngClass]="netVarianceValue() < 0 ? 'text-error' : 'text-primary'">Bs {{ netVarianceValue() | number:'1.2-2' }}</strong></span>
            }
          </div>

          <div class="flex flex-wrap items-center gap-2">
            <app-button variant="neutral" size="sm" (btnClick)="resetSession()">Cancelar sesión</app-button>
            <app-button
              variant="neutral"
              size="sm"
              data-testid="count-preview-btn"
              [disabled]="countedCount() === 0 || working()"
              (btnClick)="preview()"
            >
              Previsualizar Ajustes ({{ diffCount() }})
            </app-button>
            <app-button
              variant="primary"
              size="md"
              data-testid="count-apply-btn"
              [disabled]="countedCount() === 0 || working()"
              (btnClick)="apply()"
            >
              {{ working() ? 'Aplicando...' : 'Aplicar Conciliación al Kardex' }}
            </app-button>
          </div>
        </section>
      </div>
    }
  `,
})
export class InventoryCountsTabComponent {
  readonly inventoryService = inject(InventoryService);
  private readonly draftRepo = inject(LocalInventoryDraftRepository);

  readonly tenantId = input.required<string>();
  readonly branchId = input.required<string>();
  readonly showHistory = input<boolean>(false);
  readonly completed = output<void>();

  readonly selectedCategoryId = signal('');
  readonly varianceFilter = signal<'ALL' | 'DIFF' | 'PENDING' | 'MATCH'>('ALL');
  blindMode = false;
  scanInput = '';
  readonly draftSavedAt = signal<string | null>(null);
  readonly working = signal(false);
  readonly sessionId = signal<string | null>(null);

  readonly historyPage = signal(0);
  readonly historySize = signal(10);

  readonly filterOptions: { key: 'ALL' | 'DIFF' | 'PENDING' | 'MATCH'; label: string }[] = [
    { key: 'ALL', label: 'Todos' },
    { key: 'DIFF', label: 'Con Diferencia' },
    { key: 'PENDING', label: 'Pendientes' },
    { key: 'MATCH', label: 'Cuadrados' },
  ];

  // User-entered counts map persisted in Dexie
  readonly countsMap = signal<Record<string, { counted: number | null; notes: string }>>({});

  constructor() {
    effect(() => {
      const t = this.tenantId();
      const b = this.branchId();
      if (t && b) {
        void this.restoreDraft(t, b);
      }
    });
    effect(() => {
      if (this.showHistory() && this.branchId()) {
        this.loadHistory(0);
      }
    });
  }

  private async restoreDraft(tenantId: string, branchId: string): Promise<void> {
    const draft = await this.draftRepo.loadDraft<Record<string, { counted: number | null; notes: string }>>(
      tenantId,
      branchId,
      'PHYSICAL_COUNT'
    );
    if (draft?.payload) {
      this.countsMap.set(draft.payload);
      this.draftSavedAt.set(draft.updatedAt);
    }
  }

  readonly allEntries = computed<CountGridEntry[]>(() => {
    const saved = this.countsMap();
    const stockByItem = new Map(this.inventoryService.stockList().map((s) => [s.inventoryItemId, s]));
    const rows: CountGridEntry[] = [];
    for (const item of this.inventoryService.inventoryItems()) {
      if (!item.isActive) continue;
      const st = stockByItem.get(item.id);
      const itemLots = this.inventoryService.lots().filter((l) => l.inventoryItemId === item.id && l.currentQuantity > 0);
      if (itemLots.length > 0) {
        for (const lot of itemLots) {
          const key = `${item.id}:${lot.id}`;
          rows.push({
            key,
            inventoryItemId: item.id,
            itemCode: item.code,
            barcode: item.barcode ?? '',
            itemName: item.name,
            unit: item.unit,
            categoryId: item.categoryId ?? null,
            lotId: lot.id,
            lotCode: lot.lotCode,
            systemQuantity: lot.currentQuantity,
            unitCost: st?.averageUnitCost ?? item.baseUnitCost ?? 0,
            countedQuantity: saved[key]?.counted ?? null,
            notes: saved[key]?.notes ?? '',
          });
        }
      } else {
        const key = `${item.id}:BASE`;
        rows.push({
          key,
          inventoryItemId: item.id,
          itemCode: item.code,
          barcode: item.barcode ?? '',
          itemName: item.name,
          unit: item.unit,
          categoryId: item.categoryId ?? null,
          lotId: null,
          lotCode: null,
          systemQuantity: st?.currentQuantity ?? item.currentStock ?? 0,
          unitCost: st?.averageUnitCost ?? item.baseUnitCost ?? 0,
          countedQuantity: saved[key]?.counted ?? null,
          notes: saved[key]?.notes ?? '',
        });
      }
    }
    return rows;
  });

  readonly scopedEntries = computed(() => {
    const catId = this.selectedCategoryId();
    if (!catId) return this.allEntries();
    const root = this.inventoryService.categories().find((c) => c.id === catId);
    const ids = root
      ? new Set(this.inventoryService.categories().filter((c) => c.materializedPath?.startsWith(root.materializedPath)).map((c) => c.id))
      : new Set([catId]);
    return this.allEntries().filter((e) => e.categoryId && ids.has(e.categoryId));
  });

  readonly visibleEntries = computed(() => {
    const f = this.varianceFilter();
    return this.scopedEntries().filter((e) => {
      if (f === 'PENDING') return e.countedQuantity === null;
      if (f === 'MATCH') return e.countedQuantity !== null && e.countedQuantity === e.systemQuantity;
      if (f === 'DIFF') return e.countedQuantity !== null && e.countedQuantity !== e.systemQuantity;
      return true;
    });
  });

  readonly countedCount = computed(() => this.scopedEntries().filter((e) => e.countedQuantity !== null).length);
  readonly diffCount = computed(() =>
    this.scopedEntries().filter((e) => e.countedQuantity !== null && e.countedQuantity !== e.systemQuantity).length
  );
  readonly netVarianceValue = computed(() =>
    this.scopedEntries().reduce(
      (acc, e) => (e.countedQuantity !== null ? acc + (e.countedQuantity - e.systemQuantity) * e.unitCost : acc),
      0
    )
  );

  setCounted(key: string, raw: number | string | null): void {
    const parsed = raw === null || raw === '' ? null : Number(raw);
    this.countsMap.update((m) => ({
      ...m,
      [key]: { counted: parsed !== null && !Number.isNaN(parsed) ? parsed : null, notes: m[key]?.notes ?? '' },
    }));
    this.persistDraft();
  }

  setNote(key: string, notes: string): void {
    this.countsMap.update((m) => ({
      ...m,
      [key]: { counted: m[key]?.counted ?? null, notes },
    }));
    this.persistDraft();
  }

  handleScan(event: Event): void {
    event.preventDefault();
    const code = this.scanInput.trim().toLowerCase();
    if (!code) return;
    const match = this.scopedEntries().find(
      (e) => e.barcode.toLowerCase() === code || e.itemCode.toLowerCase() === code
    );
    if (match) {
      this.setCounted(match.key, (match.countedQuantity ?? 0) + 1);
    }
    this.scanInput = '';
  }

  private persistDraft(): void {
    const count = Object.values(this.countsMap()).filter((v) => v.counted !== null).length;
    void this.draftRepo
      .saveDraft(this.tenantId(), this.branchId(), 'PHYSICAL_COUNT', this.countsMap(), count)
      .then((s) => this.draftSavedAt.set(s.updatedAt));
  }

  private toCountLines(): CountPreviewLineRequest[] {
    return this.scopedEntries()
      .filter((e) => e.countedQuantity !== null)
      .map((e) => ({
        inventoryItemId: e.inventoryItemId,
        lotId: e.lotId,
        countedQuantity: e.countedQuantity!,
        notes: e.notes.trim() || null,
      }));
  }

  preview(): void {
    const lines = this.toCountLines();
    if (lines.length === 0) return;
    this.working.set(true);
    this.inventoryService
      .previewCount(
        {
          branchId: this.branchId(),
          categoryId: this.selectedCategoryId() || null,
          notes: 'Previsualización de conteo físico',
          lines,
        },
        this.branchId()
      )
      .subscribe({
        next: (session: InventoryCountSessionDto) => {
          this.working.set(false);
          this.sessionId.set(session.id);
          this.inventoryService.successMessage.set(
            `Previsualización ${session.sessionCode}: ${session.totalItemsCounted} líneas · Variación Bs ${session.totalVarianceValue.toFixed(2)}`
          );
        },
        error: () => this.working.set(false),
      });
  }

  apply(): void {
    const lines = this.toCountLines();
    if (lines.length === 0) return;
    this.working.set(true);
    this.inventoryService
      .applyCount(
        {
          sessionId: this.sessionId(),
          branchId: this.branchId(),
          categoryId: this.selectedCategoryId() || null,
          notes: 'Conciliación aplicada desde grilla ágil',
          lines,
        },
        this.branchId()
      )
      .subscribe({
        next: async () => {
          this.working.set(false);
          await this.resetSession();
          this.completed.emit();
        },
        error: () => this.working.set(false),
      });
  }

  async resetSession(): Promise<void> {
    this.countsMap.set({});
    this.sessionId.set(null);
    this.draftSavedAt.set(null);
    await this.draftRepo.clearDraft(this.tenantId(), this.branchId(), 'PHYSICAL_COUNT');
  }

  loadHistory(page: number): void {
    this.historyPage.set(page);
    this.inventoryService.loadCountSessions(this.branchId(), page, this.historySize()).subscribe();
  }
}
