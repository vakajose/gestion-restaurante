import { CommonModule } from '@angular/common';
import { Component, computed, effect, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import {
  BatchLoadItemRequest,
  InventoryItemDto,
  InventoryItemPackagingDto,
} from '../../../core/models/inventory.models';
import { LocalInventoryDraftRepository } from '../../../core/repositories/local-inventory-draft.repository';
import { InventoryService } from '../../../core/services/inventory.service';
import { BadgeComponent } from '../../../shared/components/ui/badge/badge.component';
import { ButtonComponent } from '../../../shared/components/ui/button/button.component';
import { SearchableSelectComponent, SearchableSelectOption } from '../../../shared/components/ui/searchable-select/searchable-select.component';
import { TablePaginationComponent } from '../../../shared/components/ui/table-pagination/table-pagination.component';

export interface PurchaseGridLine {
  localKey: number;
  inventoryItemId: string;
  packagingId: string;
  quantity: number;
  enteredUnitCost: number;
  lotCode: string;
  expirationDate: string;
}

@Component({
  selector: 'app-inventory-purchases-tab',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    BadgeComponent,
    ButtonComponent,
    SearchableSelectComponent,
    TablePaginationComponent,
  ],
  template: `
    @if (showHistory()) {
      <!-- Drill-Down History View -->
      <section class="tecton-card overflow-hidden">
        <div class="p-4 border-b border-border flex flex-wrap items-center justify-between gap-2">
          <div>
            <h2 class="text-base font-bold text-link">Historial de Recepciones y Compras</h2>
            <p class="text-xs text-bodytext">Bitácora de ingresos registrados en esta sucursal.</p>
          </div>
          <app-button variant="neutral" size="sm" (btnClick)="loadHistory(0)">Actualizar</app-button>
        </div>

        <div class="overflow-x-auto">
          <table class="w-full text-left border-collapse text-xs" data-testid="batch-history-table">
            <thead>
              <tr class="bg-surface-muted border-b border-border text-[11px] uppercase text-bodytext">
                <th class="px-4 py-2.5">Fecha</th>
                <th class="px-3 py-2.5">Tipo</th>
                <th class="px-3 py-2.5">N.º Documento</th>
                <th class="px-3 py-2.5">Proveedor</th>
                <th class="px-3 py-2.5 text-right">Líneas</th>
                <th class="px-4 py-2.5 text-right">Total (Bs)</th>
              </tr>
            </thead>
            <tbody class="divide-y divide-border">
              @for (b of inventoryService.batchLoads(); track b.id) {
                <tr class="hover:bg-surface-muted/40">
                  <td class="px-4 py-2.5 whitespace-nowrap font-mono">{{ b.createdAt | date:'dd/MM/yyyy HH:mm' }}</td>
                  <td class="px-3 py-2.5">
                    <app-badge size="sm" [color]="b.documentType === 'INTERNAL' ? 'neutral' : 'primary'">
                      {{ b.documentType === 'INVOICE' ? 'Factura' : b.documentType === 'RECEIPT' ? 'Recibo' : 'Ingreso Rápido' }}
                    </app-badge>
                  </td>
                  <td class="px-3 py-2.5 font-mono font-semibold text-link">{{ b.documentNumber || '—' }}</td>
                  <td class="px-3 py-2.5 text-bodytext">{{ b.supplierName || '—' }}</td>
                  <td class="px-3 py-2.5 text-right tabular-nums">{{ b.itemCount }}</td>
                  <td class="px-4 py-2.5 text-right tabular-nums font-bold text-link">Bs {{ b.totalAmount | number:'1.2-2' }}</td>
                </tr>
              } @empty {
                <tr>
                  <td colspan="6" class="px-6 py-8 text-center text-bodytext">No hay recepciones registradas aún.</td>
                </tr>
              }
            </tbody>
          </table>
        </div>

        <div class="border-t border-border px-4 py-2.5">
          <app-table-pagination
            [totalItems]="inventoryService.batchLoadsTotal()"
            [page]="historyPage()"
            [pageSize]="historySize()"
            itemLabel="recepciones"
            (pageChange)="loadHistory($event)"
            (pageSizeChange)="historySize.set($event); loadHistory(0)"
          ></app-table-pagination>
        </div>
      </section>
    } @else {
      <div class="space-y-4">
        <!-- Document Header Card (single unified toggle) -->
        <section class="tecton-card p-4 space-y-3">
          <div class="flex flex-wrap items-center justify-between gap-3">
            <div class="flex items-center gap-3 flex-wrap">
              <label class="inline-flex items-center gap-2 cursor-pointer select-none">
                <input
                  type="checkbox"
                  data-testid="purchase-with-invoice-toggle"
                  [ngModel]="withInvoice()"
                  (ngModelChange)="withInvoice.set($event)"
                  class="w-4 h-4 rounded text-primary"
                />
                <span class="text-sm font-bold text-link">Con Comprobante / Factura</span>
              </label>
              <span class="text-[11px] text-bodytext">
                Desactívalo para ingreso rápido sin factura sobre esta misma grilla.
              </span>
            </div>

            @if (draftSavedAt()) {
              <span class="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full bg-lightsuccess border border-success/30 text-success text-[11px] font-semibold">
                <span class="w-1.5 h-1.5 rounded-full bg-emerald-500"></span>
                Borrador local guardado
              </span>
            }
          </div>

          @if (withInvoice()) {
            <div class="grid grid-cols-1 sm:grid-cols-4 gap-3 pt-2 border-t border-border">
              <div>
                <label for="purDocType" class="text-[10px] font-semibold uppercase text-bodytext block mb-1">Tipo Documento</label>
                <select id="purDocType" [(ngModel)]="docType" class="form-control text-xs">
                  <option value="INVOICE">Factura de Compra</option>
                  <option value="RECEIPT">Nota / Recibo</option>
                </select>
              </div>
              <div>
                <label for="purDocNum" class="text-[10px] font-semibold uppercase text-bodytext block mb-1">N.º Documento</label>
                <input id="purDocNum" type="text" [(ngModel)]="docNumber" placeholder="FAC-004821" class="form-control text-xs font-mono" />
              </div>
              <div>
                <label for="purSupplier" class="text-[10px] font-semibold uppercase text-bodytext block mb-1">Proveedor</label>
                <input id="purSupplier" type="text" [(ngModel)]="supplierName" placeholder="Ej. Distribuidora Central S.R.L." class="form-control text-xs" />
              </div>
              <div>
                <label for="purNotes" class="text-[10px] font-semibold uppercase text-bodytext block mb-1">Notas (Opc.)</label>
                <input id="purNotes" type="text" [(ngModel)]="notes" placeholder="Observación de entrega" class="form-control text-xs" />
              </div>
            </div>
          }
        </section>

        <!-- Scanner Capture Bar & Excel-like Reception Grid -->
        <section class="tecton-card overflow-hidden">
          <div class="p-3 bg-surface-muted border-b border-border flex flex-wrap items-center justify-between gap-3">
            <div class="flex flex-wrap items-center gap-2 flex-1 min-w-[260px]">
              <input
                type="text"
                data-testid="purchase-scan-input"
                [(ngModel)]="scanQuery"
                (keydown.enter)="onScanOrAdd($event)"
                placeholder="Escanea código de barras o escribe SKU y presiona Enter..."
                class="form-control text-xs font-mono flex-1 max-w-md"
              />
              <div class="w-64">
                <app-searchable-select
                  [options]="itemOptions()"
                  [value]="selectedQuickItemId"
                  (valueChange)="onSelectQuickItem($event)"
                  [compact]="true"
                  [allowClear]="true"
                  placeholder="+ Buscar artículo..."
                  searchPlaceholder="Buscar por SKU o nombre..."
                  testId="purchase-item-picker"
                ></app-searchable-select>
              </div>
              <label class="inline-flex items-center gap-1.5 text-[11px] font-medium text-bodytext cursor-pointer select-none">
                <input type="checkbox" [(ngModel)]="accumulateOnScan" class="w-3.5 h-3.5 rounded text-primary" />
                <span>Acumular repetidos</span>
              </label>
            </div>
            <button
              type="button"
              (click)="requestCreateItem.emit()"
              class="text-xs font-semibold text-primary hover:underline cursor-pointer whitespace-nowrap"
            >
              + Crear ficha rápida
            </button>
          </div>

          <div class="overflow-x-auto">
            <table class="w-full text-left border-collapse text-xs" data-testid="purchase-lines-grid">
              <thead>
                <tr class="bg-surface-muted border-b border-border text-[10px] uppercase tracking-wider text-bodytext">
                  <th class="px-3 py-2 border-r border-border min-w-[180px]">Artículo</th>
                  <th class="px-2 py-2 border-r border-border min-w-[140px]">Presentación / Empaque</th>
                  <th class="px-2 py-2 border-r border-border w-24 text-right">Cant.</th>
                  <th class="px-2 py-2 border-r border-border min-w-[200px]">Lote y Vencimiento</th>
                  <th class="px-2 py-2 border-r border-border w-28 text-right">Costo Pres. (Bs)</th>
                  <th class="px-2 py-2 border-r border-border min-w-[190px]">Conversión a Kardex</th>
                  <th class="px-3 py-2 border-r border-border w-28 text-right">Subtotal (Bs)</th>
                  <th class="px-2 py-2 w-8"></th>
                </tr>
              </thead>
              <tbody>
                @for (line of lines(); track line.localKey; let idx = $index) {
                  @let item = getItem(line.inventoryItemId);
                  @let factor = getFactor(line);
                  @let baseQty = line.quantity * factor;
                  @let baseCost = factor > 0 ? line.enteredUnitCost / factor : 0;
                  <tr class="border-b border-border h-12 hover:bg-surface-muted/30">
                    <td class="px-3 border-r border-border">
                      <div class="font-semibold text-link truncate">{{ item?.name || '—' }}</div>
                      <div class="text-[10px] font-mono text-bodytext">{{ item?.code || '' }}</div>
                    </td>
                    <td class="p-1.5 border-r border-border">
                      <select
                        [(ngModel)]="line.packagingId"
                        (ngModelChange)="scheduleSave()"
                        class="w-full px-1.5 py-1 rounded border border-border bg-surface text-xs"
                      >
                        <option value="">{{ item?.unit || 'UND' }} (Base × 1)</option>
                        @for (pkg of getPackagings(line.inventoryItemId); track pkg.id) {
                          <option [value]="pkg.id">{{ pkg.name }} × {{ pkg.factorToBase }} {{ item?.unit }}</option>
                        }
                      </select>
                    </td>
                    <td class="p-1.5 border-r border-border">
                      <input
                        type="number"
                        min="0.0001"
                        step="1"
                        [(ngModel)]="line.quantity"
                        (ngModelChange)="scheduleSave()"
                        class="w-full px-1.5 py-1 rounded border border-border bg-surface text-xs font-mono text-right"
                      />
                    </td>
                    <td class="p-1.5 border-r border-border">
                      @if (item?.trackLots || item?.trackExpiration) {
                        <div class="flex items-center gap-1">
                          <input
                            type="text"
                            [(ngModel)]="line.lotCode"
                            (ngModelChange)="scheduleSave()"
                            placeholder="Auto"
                            class="w-24 px-1.5 py-1 rounded border border-border bg-surface text-[11px] font-mono"
                          />
                          <input
                            type="date"
                            [(ngModel)]="line.expirationDate"
                            (ngModelChange)="scheduleSave()"
                            class="flex-1 px-1 py-1 rounded border border-border bg-surface text-[11px]"
                          />
                        </div>
                      } @else {
                        <span class="text-[11px] text-bodytext/70">No aplica</span>
                      }
                    </td>
                    <td class="p-1.5 border-r border-border">
                      <input
                        type="number"
                        min="0"
                        step="0.01"
                        [(ngModel)]="line.enteredUnitCost"
                        (ngModelChange)="scheduleSave()"
                        class="w-full px-1.5 py-1 rounded border border-border bg-surface text-xs font-mono text-right"
                      />
                    </td>
                    <td class="px-2 border-r border-border">
                      <span class="inline-flex items-center gap-1 px-2 py-0.5 rounded-full bg-lightprimary text-primary text-[11px] font-semibold font-mono">
                        +{{ baseQty | number:'1.0-2' }} {{ item?.unit || 'UND' }} · Bs {{ baseCost | number:'1.2-4' }}
                      </span>
                    </td>
                    <td class="px-3 border-r border-border text-right tabular-nums font-bold text-link">
                      Bs {{ (line.quantity * line.enteredUnitCost) | number:'1.2-2' }}
                    </td>
                    <td class="px-1 text-center">
                      <button type="button" (click)="removeLine(idx)" class="text-bodytext hover:text-error cursor-pointer" title="Quitar línea">✕</button>
                    </td>
                  </tr>
                } @empty {
                  <tr>
                    <td colspan="8" class="px-6 py-10 text-center text-bodytext">
                      Escanea un código de barras o selecciona un artículo arriba para comenzar el ingreso.
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        </section>

        <!-- Sticky Summary Footer -->
        <section class="tecton-card p-4 flex flex-wrap items-center justify-between gap-3">
          <div class="text-xs text-bodytext">
            <strong>{{ lines().length }} líneas</strong>
            · Impacto físico total: <strong class="text-primary font-mono">+{{ totalBaseUnits() | number:'1.0-2' }} unidades base</strong>
          </div>
          <div class="flex flex-wrap items-center gap-3">
            <div class="text-right">
              <span class="text-[10px] uppercase font-semibold text-bodytext block">Total Documento</span>
              <strong class="text-xl font-bold text-link tabular-nums">Bs {{ totalAmount() | number:'1.2-2' }}</strong>
            </div>
            <app-button variant="neutral" size="sm" (btnClick)="clearLines()">Limpiar</app-button>
            <app-button
              variant="primary"
              size="md"
              data-testid="submit-purchase-btn"
              [disabled]="lines().length === 0 || submitting()"
              (btnClick)="submit()"
            >
              {{ submitting() ? 'Registrando...' : 'Registrar Ingreso en Almacén' }}
            </app-button>
          </div>
        </section>
      </div>
    }
  `,
})
export class InventoryPurchasesTabComponent {
  readonly inventoryService = inject(InventoryService);
  private readonly draftRepo = inject(LocalInventoryDraftRepository);

  readonly tenantId = input.required<string>();
  readonly branchId = input.required<string>();
  readonly showHistory = input<boolean>(false);
  readonly completed = output<void>();
  readonly requestCreateItem = output<void>();

  readonly withInvoice = signal(true);
  docType = 'INVOICE';
  docNumber = '';
  supplierName = '';
  notes = '';
  scanQuery = '';
  selectedQuickItemId = '';
  accumulateOnScan = true;
  private nextKey = 1;

  readonly lines = signal<PurchaseGridLine[]>([]);
  readonly packagingsByItem = signal<Map<string, InventoryItemPackagingDto[]>>(new Map());
  readonly draftSavedAt = signal<string | null>(null);
  readonly submitting = signal(false);

  readonly historyPage = signal(0);
  readonly historySize = signal(10);

  readonly itemOptions = computed<SearchableSelectOption[]>(() =>
    this.inventoryService.inventoryItems()
      .filter((i) => i.isActive)
      .map((i) => ({
        value: i.id,
        label: `${i.name} (${i.code})`,
        hint: `${i.unit} · Stock: ${i.currentStock}`,
      }))
  );

  readonly totalBaseUnits = computed(() =>
    this.lines().reduce((acc, l) => acc + l.quantity * this.getFactor(l), 0)
  );

  readonly totalAmount = computed(() =>
    this.lines().reduce((acc, l) => acc + l.quantity * l.enteredUnitCost, 0)
  );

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
    const draft = await this.draftRepo.loadDraft<PurchaseGridLine[]>(tenantId, branchId, 'PURCHASE_RECEIPT');
    if (draft && draft.payload.length > 0) {
      this.nextKey = Math.max(...draft.payload.map((l) => l.localKey || 0), 0) + 1;
      this.lines.set(draft.payload);
      this.draftSavedAt.set(draft.updatedAt);
      for (const l of draft.payload) {
        this.ensurePackagingsLoaded(l.inventoryItemId);
      }
    }
  }

  scheduleSave(): void {
    const t = this.tenantId();
    const b = this.branchId();
    if (!t || !b) return;
    void this.draftRepo.saveDraft(t, b, 'PURCHASE_RECEIPT', this.lines(), this.lines().length).then((s) => {
      this.draftSavedAt.set(s.updatedAt);
    });
  }

  loadHistory(page: number): void {
    this.historyPage.set(page);
    this.inventoryService.loadBatchLoads({
      branchId: this.branchId(),
      page,
      size: this.historySize(),
    }).subscribe();
  }

  onScanOrAdd(event: Event): void {
    event.preventDefault();
    const q = this.scanQuery.trim().toLowerCase();
    if (!q) return;
    const match = this.inventoryService.inventoryItems().find(
      (i) => i.code.toLowerCase() === q || (i.barcode ?? '').toLowerCase() === q || i.name.toLowerCase().includes(q)
    );
    if (match) {
      this.addLineForItem(match);
      this.scanQuery = '';
    }
  }

  onSelectQuickItem(itemId: string): void {
    if (!itemId) return;
    const match = this.inventoryService.inventoryItems().find((i) => i.id === itemId);
    if (match) {
      this.addLineForItem(match);
    }
    this.selectedQuickItemId = '';
  }

  private addLineForItem(item: InventoryItemDto): void {
    this.ensurePackagingsLoaded(item.id);
    if (this.accumulateOnScan) {
      const idx = this.lines().findIndex((l) => l.inventoryItemId === item.id);
      if (idx >= 0) {
        this.lines.update((list) =>
          list.map((l, i) => (i === idx ? { ...l, quantity: l.quantity + 1 } : l))
        );
        this.scheduleSave();
        return;
      }
    }
    this.lines.update((list) => [
      ...list,
      {
        localKey: this.nextKey++,
        inventoryItemId: item.id,
        packagingId: '',
        quantity: 1,
        enteredUnitCost: item.baseUnitCost ?? 0,
        lotCode: '',
        expirationDate: '',
      },
    ]);
    this.scheduleSave();
  }

  removeLine(index: number): void {
    this.lines.update((list) => list.filter((_, i) => i !== index));
    this.scheduleSave();
  }

  async clearLines(): Promise<void> {
    this.lines.set([]);
    this.draftSavedAt.set(null);
    await this.draftRepo.clearDraft(this.tenantId(), this.branchId(), 'PURCHASE_RECEIPT');
  }

  getItem(id: string): InventoryItemDto | undefined {
    return this.inventoryService.inventoryItems().find((i) => i.id === id);
  }

  getPackagings(itemId: string): InventoryItemPackagingDto[] {
    return this.packagingsByItem().get(itemId) ?? [];
  }

  getFactor(line: PurchaseGridLine): number {
    if (!line.packagingId) return 1;
    const pkg = this.getPackagings(line.inventoryItemId).find((p) => p.id === line.packagingId);
    return pkg?.factorToBase ?? 1;
  }

  private ensurePackagingsLoaded(itemId: string): void {
    if (this.packagingsByItem().has(itemId)) return;
    this.inventoryService.getItemPackagings(itemId).subscribe({
      next: (pkgs) => {
        this.packagingsByItem.update((m) => {
          const next = new Map(m);
          next.set(itemId, pkgs ?? []);
          return next;
        });
      },
    });
  }

  submit(): void {
    if (this.lines().length === 0) return;
    this.submitting.set(true);
    const items: BatchLoadItemRequest[] = this.lines().map((l) => ({
      inventoryItemId: l.inventoryItemId,
      quantity: l.quantity,
      unitCost: l.enteredUnitCost,
      packagingId: l.packagingId || null,
      lotCode: l.lotCode.trim() || null,
      expirationDate: l.expirationDate || null,
    }));

    this.inventoryService
      .createBatchLoad(
        {
          branchId: this.branchId(),
          documentType: this.withInvoice() ? this.docType : 'INTERNAL',
          documentNumber: this.withInvoice() ? this.docNumber.trim() || null : null,
          supplierName: this.withInvoice() ? this.supplierName.trim() || null : null,
          notes: this.withInvoice() ? this.notes.trim() || null : 'Ingreso rápido sin comprobante',
          items,
        },
        this.branchId()
      )
      .subscribe({
        next: async () => {
          this.submitting.set(false);
          this.docNumber = '';
          this.supplierName = '';
          this.notes = '';
          await this.clearLines();
          this.completed.emit();
        },
        error: () => this.submitting.set(false),
      });
  }
}
