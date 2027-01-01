import { CommonModule } from '@angular/common';
import { Component, computed, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import {
  InventoryItemDto,
  InventoryLotDto,
  KardexMovementDto,
  MOVEMENT_REASON_OPTIONS,
  MovementReason,
} from '../../../core/models/inventory.models';
import { InventoryService } from '../../../core/services/inventory.service';
import { BadgeComponent } from '../../../shared/components/ui/badge/badge.component';
import { ButtonComponent } from '../../../shared/components/ui/button/button.component';
import { DrawerComponent } from '../../../shared/components/ui/drawer/drawer.component';
import { SearchableSelectComponent, SearchableSelectOption } from '../../../shared/components/ui/searchable-select/searchable-select.component';
import { TablePaginationComponent } from '../../../shared/components/ui/table-pagination/table-pagination.component';

@Component({
  selector: 'app-inventory-kardex-tab',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    BadgeComponent,
    ButtonComponent,
    DrawerComponent,
    SearchableSelectComponent,
    TablePaginationComponent,
  ],
  template: `
    <div class="flex flex-col lg:flex-row gap-4 items-start">
      <!-- Kardex Ledger Table -->
      <section class="flex-1 min-w-0 w-full tecton-card overflow-hidden">
        <div class="p-4 border-b border-border bg-surface-muted/40 space-y-3">
          <div class="flex flex-wrap items-center justify-between gap-2">
            <div>
              <h2 class="text-base font-bold text-link">Kardex Auditado y Bajas Operativas</h2>
              <p class="text-xs text-bodytext">Libro mayor de movimientos, consumos internos y mermas.</p>
            </div>
          </div>

          <div class="flex flex-wrap items-center gap-2">
            <input
              type="text"
              data-testid="kardex-search-input"
              [ngModel]="searchTerm()"
              (ngModelChange)="searchTerm.set($event); pageIndex.set(0)"
              placeholder="Buscar artículo, lote o nota..."
              class="form-control text-xs flex-1 min-w-[200px]"
            />
            <div class="flex flex-wrap gap-1.5">
              @for (pill of typePills; track pill.key) {
                <button
                  type="button"
                  (click)="typeFilter.set(pill.key); pageIndex.set(0)"
                  class="px-2.5 py-1 rounded-full text-[11px] font-semibold border cursor-pointer"
                  [ngClass]="
                    typeFilter() === pill.key
                      ? 'bg-lightprimary border-primary/40 text-primary'
                      : 'bg-surface border-border text-bodytext hover:text-link'
                  "
                >
                  {{ pill.label }}
                </button>
              }
            </div>
          </div>
        </div>

        <div class="overflow-x-auto">
          <table class="w-full text-left border-collapse text-xs" data-testid="kardex-table">
            <thead>
              <tr class="bg-surface-muted border-b border-border text-[11px] uppercase text-bodytext">
                <th class="px-4 py-2.5">Fecha / Hora</th>
                <th class="px-3 py-2.5">Artículo</th>
                <th class="px-3 py-2.5">Tipo / Motivo</th>
                <th class="px-3 py-2.5">Almacén</th>
                <th class="px-3 py-2.5">Lote</th>
                <th class="px-3 py-2.5 text-right">Movimiento</th>
                <th class="px-3 py-2.5 text-right">Saldo</th>
                <th class="px-3 py-2.5 text-right">Valorizado (Bs)</th>
                <th class="px-3 py-2.5">Nota</th>
              </tr>
            </thead>
            <tbody class="divide-y divide-border">
              @for (m of paginatedMovements(); track m.id) {
                <tr class="hover:bg-surface-muted/40">
                  <td class="px-4 py-2.5 whitespace-nowrap font-mono text-[11px]">{{ m.movementDate | date:'dd/MM/yyyy HH:mm' }}</td>
                  <td class="px-3 py-2.5">
                    <div class="font-semibold text-link">{{ m.itemName }}</div>
                    <div class="text-[10px] font-mono text-bodytext">{{ m.itemCode }}</div>
                  </td>
                  <td class="px-3 py-2.5 whitespace-nowrap">
                    <app-badge size="sm" [color]="getMovementColor(m.movementType)">
                      {{ getMovementLabel(m.movementType) }}
                    </app-badge>
                  </td>
                  <td class="px-3 py-2.5 whitespace-nowrap">{{ m.warehouseName || '—' }}</td>
                  <td class="px-3 py-2.5 font-mono text-[11px] text-bodytext">{{ m.lotCode || '—' }}</td>
                  <td
                    class="px-3 py-2.5 text-right tabular-nums font-bold"
                    [ngClass]="getMovementQuantityClass(m)"
                  >
                    {{ getMovementSignPrefix(m) }}{{ getMovementDisplayQuantity(m) | number:'1.0-4' }} {{ m.unit }}
                  </td>
                  <td class="px-3 py-2.5 text-right tabular-nums">{{ m.balanceQuantity | number:'1.0-4' }}</td>
                  <td class="px-3 py-2.5 text-right tabular-nums font-semibold">Bs {{ m.totalCost | number:'1.2-2' }}</td>
                  <td class="px-3 py-2.5 text-bodytext max-w-[180px] truncate">{{ m.notes || '—' }}</td>
                </tr>
              } @empty {
                <tr>
                  <td colspan="9" class="px-6 py-10 text-center text-bodytext">No hay movimientos registrados para este filtro.</td>
                </tr>
              }
            </tbody>
          </table>
        </div>

        <div class="border-t border-border px-4 py-2.5">
          <app-table-pagination
            [totalItems]="filteredMovements().length"
            [page]="pageIndex()"
            [pageSize]="pageSize()"
            itemLabel="movimientos"
            (pageChange)="pageIndex.set($event)"
            (pageSizeChange)="pageSize.set($event); pageIndex.set(0)"
          ></app-table-pagination>
        </div>
      </section>

      <!-- Flat Relative Push-Container Drawer (NO Accordion needed) -->
      <app-drawer
        pageDrawer
        data-testid="writeoff-drawer"
        [isOpen]="drawerOpen()"
        title="Registrar Baja o Ajuste Operativo"
        subtitle="Salidas no comerciales o altas excepcionales sin factura de compra."
        width="md"
        [hasFooter]="true"
        (closed)="drawerOpen.set(false)"
      >
        <div class="space-y-4 text-xs">
          <!-- Direction Switch -->
          <div class="grid grid-cols-2 p-1 rounded-lg bg-surface-muted border border-border gap-1">
            <button
              type="button"
              data-testid="adj-dir-out"
              (click)="setDirection('OUT')"
              class="py-2 rounded-md font-bold text-xs cursor-pointer transition-colors"
              [ngClass]="direction() === 'OUT' ? 'bg-surface text-primary shadow-xs border border-primary/30' : 'text-bodytext'"
            >
              Salida / Baja (-)
            </button>
            <button
              type="button"
              data-testid="adj-dir-in"
              (click)="setDirection('IN')"
              class="py-2 rounded-md font-bold text-xs cursor-pointer transition-colors"
              [ngClass]="direction() === 'IN' ? 'bg-surface text-primary shadow-xs border border-primary/30' : 'text-bodytext'"
            >
              Entrada Excepcional (+)
            </button>
          </div>

          <!-- Reason Cards -->
          <div class="space-y-1.5">
            <span class="text-[11px] font-bold uppercase tracking-wider text-bodytext block">Motivo Contable</span>
            <div class="grid grid-cols-1 sm:grid-cols-2 gap-2">
              @for (opt of visibleReasons(); track opt.value) {
                <button
                  type="button"
                  [attr.data-testid]="'adj-reason-' + opt.value"
                  (click)="selectedReason.set(opt.value)"
                  class="text-left p-2.5 rounded-lg border transition-all cursor-pointer"
                  [ngClass]="
                    selectedReason() === opt.value
                      ? 'bg-lightprimary/60 border-primary text-primary'
                      : 'bg-surface-muted border-border text-link hover:border-primary/50'
                  "
                >
                  <div class="font-bold text-xs">{{ opt.label }}</div>
                  <div class="text-[10px] text-bodytext mt-0.5 leading-snug">{{ opt.description }}</div>
                </button>
              }
            </div>
          </div>

          <!-- Item, Lot & Quantity -->
          <div class="p-3 rounded-lg bg-surface-muted border border-border space-y-3">
            <div>
              <span class="text-[11px] font-semibold uppercase text-bodytext block mb-1">Artículo *</span>
              <app-searchable-select
                [options]="itemOptions()"
                [value]="selectedItemId()"
                (valueChange)="onSelectItem($event)"
                [allowClear]="true"
                placeholder="Buscar artículo..."
                searchPlaceholder="Buscar por SKU o nombre..."
                testId="adj-item-select"
              ></app-searchable-select>
            </div>

            @if (selectedItem(); as item) {
              @if (direction() === 'OUT' && itemLots().length > 0) {
                <div>
                  <label for="adjLotSel" class="text-[11px] font-semibold uppercase text-bodytext block mb-1">
                    Lote a descargar {{ selectedReason() === 'EXPIRED_WRITE_OFF' ? '(Vencidos)' : '(FEFO automático)' }}
                  </label>
                  <select id="adjLotSel" [(ngModel)]="selectedLotId" class="form-control text-xs">
                    <option value="">Automático según política</option>
                    @for (lot of itemLots(); track lot.id) {
                      <option [value]="lot.id">
                        {{ lot.lotCode }} · Disp: {{ lot.currentQuantity }} {{ item.unit }}
                        @if (lot.expirationDate) { · Vence: {{ lot.expirationDate }} }
                      </option>
                    }
                  </select>
                </div>
              }

              <div class="grid grid-cols-2 gap-2.5">
                <div>
                  <label for="adjQty" class="text-[11px] font-semibold uppercase text-bodytext block mb-1">Cantidad ({{ item.unit }}) *</label>
                  <input
                    id="adjQty"
                    type="number"
                    min="0.0001"
                    step="0.5"
                    data-testid="adj-qty-input"
                    [(ngModel)]="quantity"
                    class="form-control text-xs font-mono"
                  />
                </div>
                @if (direction() === 'IN' && selectedReason() === 'FOUND_SURPLUS') {
                  <div>
                    <label for="adjCost" class="text-[11px] font-semibold uppercase text-bodytext block mb-1">Costo Unit. (Bs)</label>
                    <input id="adjCost" type="number" min="0" step="0.01" [(ngModel)]="unitCost" class="form-control text-xs font-mono" />
                  </div>
                }
              </div>

              <div class="p-2.5 rounded-lg bg-lightprimary border border-primary/20 text-[11px] text-primary font-semibold tabular-nums">
                Impacto estimado: {{ direction() === 'OUT' ? '-' : '+' }}{{ quantity || 0 }} {{ item.unit }} × Bs {{ estimatedUnitCost() | number:'1.2-2' }}
                = Bs {{ ((quantity || 0) * estimatedUnitCost()) | number:'1.2-2' }}
              </div>
            }
          </div>

          <!-- Auditable Notes -->
          <div>
            <label for="adjNotes" class="text-[11px] font-semibold uppercase text-bodytext block mb-1">Observación Auditable</label>
            <textarea
              id="adjNotes"
              rows="2"
              data-testid="adj-notes-input"
              [(ngModel)]="notes"
              placeholder="Ej. Consumo interno operativo o reposición de área"
              class="form-control text-xs"
            ></textarea>
          </div>
        </div>

        <div drawerFooter class="flex items-center justify-end gap-2">
          <app-button variant="neutral" size="sm" (btnClick)="drawerOpen.set(false)">Cancelar</app-button>
          <app-button
            variant="primary"
            size="sm"
            data-testid="confirm-writeoff-btn"
            [disabled]="!selectedItemId() || quantity <= 0 || saving()"
            (btnClick)="submit()"
          >
            {{ saving() ? 'Procesando...' : 'Confirmar Movimiento en Kardex' }}
          </app-button>
        </div>
      </app-drawer>
    </div>
  `,
})
export class InventoryKardexTabComponent {
  readonly inventoryService = inject(InventoryService);

  readonly branchId = input.required<string>();
  readonly completed = output<void>();

  readonly searchTerm = signal('');
  readonly typeFilter = signal<string>('ALL');
  readonly pageIndex = signal(0);
  readonly pageSize = signal(15);

  readonly typePills = [
    { key: 'ALL', label: 'Todos' },
    { key: 'PURCHASE', label: 'Compras (+)' },
    { key: 'SALE', label: 'Ventas POS (-)' },
    { key: 'OPERATIONAL', label: 'Consumos Op. (-)' },
    { key: 'WASTE', label: 'Vencidos y Mermas' },
    { key: 'COUNT', label: 'Conteo Físico' },
  ];

  // Flat Drawer State
  readonly drawerOpen = signal(false);
  readonly direction = signal<'OUT' | 'IN'>('OUT');
  readonly selectedReason = signal<MovementReason>('OPERATIONAL_CONSUMPTION');
  readonly selectedItemId = signal('');
  readonly itemLots = signal<InventoryLotDto[]>([]);
  readonly saving = signal(false);
  selectedLotId = '';
  quantity = 1;
  unitCost: number | null = null;
  notes = '';

  readonly visibleReasons = computed(() =>
    MOVEMENT_REASON_OPTIONS.filter((o) => o.direction === this.direction())
  );

  readonly itemOptions = computed<SearchableSelectOption[]>(() =>
    this.inventoryService.inventoryItems()
      .filter((i) => i.isActive)
      .map((i) => ({
        value: i.id,
        label: `${i.name} (${i.code})`,
        hint: `Stock: ${i.currentStock} ${i.unit}`,
      }))
  );

  readonly selectedItem = computed<InventoryItemDto | null>(
    () => this.inventoryService.inventoryItems().find((i) => i.id === this.selectedItemId()) ?? null
  );

  readonly estimatedUnitCost = computed(() => {
    if (this.selectedReason() === 'SUPPLIER_BONUS') return 0;
    if (this.unitCost !== null && this.direction() === 'IN') return this.unitCost;
    const item = this.selectedItem();
    if (!item) return 0;
    const stock = this.inventoryService.stockList().find((s) => s.inventoryItemId === item.id);
    return stock?.averageUnitCost ?? item.baseUnitCost ?? 0;
  });

  readonly filteredMovements = computed(() => {
    const q = this.searchTerm().trim().toLowerCase();
    const t = this.typeFilter();
    return this.inventoryService.kardexMovements().filter((m) => {
      if (t === 'PURCHASE' && !['PURCHASE_IN', 'INITIAL_STOCK', 'INITIAL_INVENTORY'].includes(m.movementType)) return false;
      if (t === 'SALE' && !['SALE_OUT', 'SALE_CONSUMPTION'].includes(m.movementType)) return false;
      if (t === 'OPERATIONAL' && m.movementType !== 'OPERATIONAL_CONSUMPTION') return false;
      if (t === 'WASTE' && !['EXPIRED_WRITE_OFF', 'WASTE_DAMAGE', 'WASTE_ADJUSTMENT', 'WASTE_OUT'].includes(m.movementType)) return false;
      if (t === 'COUNT' && m.movementType !== 'PHYSICAL_COUNT_ADJUSTMENT') return false;
      if (q) {
        return (
          (m.itemName ?? '').toLowerCase().includes(q) ||
          (m.itemCode ?? '').toLowerCase().includes(q) ||
          (m.lotCode ?? '').toLowerCase().includes(q) ||
          (m.warehouseName ?? '').toLowerCase().includes(q) ||
          (m.notes ?? '').toLowerCase().includes(q)
        );
      }
      return true;
    });
  });

  readonly paginatedMovements = computed(() => {
    const start = this.pageIndex() * this.pageSize();
    return this.filteredMovements().slice(start, start + this.pageSize());
  });

  openDrawer(preselectItem?: InventoryItemDto): void {
    this.direction.set('OUT');
    this.selectedReason.set('OPERATIONAL_CONSUMPTION');
    this.quantity = 1;
    this.selectedLotId = '';
    this.notes = '';
    this.unitCost = null;
    if (preselectItem) {
      this.onSelectItem(preselectItem.id);
    } else {
      this.selectedItemId.set('');
      this.itemLots.set([]);
    }
    this.drawerOpen.set(true);
  }

  setDirection(dir: 'OUT' | 'IN'): void {
    this.direction.set(dir);
    this.selectedReason.set(dir === 'OUT' ? 'OPERATIONAL_CONSUMPTION' : 'FOUND_SURPLUS');
  }

  onSelectItem(itemId: string): void {
    this.selectedItemId.set(itemId);
    this.selectedLotId = '';
    if (!itemId) {
      this.itemLots.set([]);
      return;
    }
    this.inventoryService.loadLots({ branchId: this.branchId(), inventoryItemId: itemId }).subscribe({
      next: (lots) => this.itemLots.set((lots ?? []).filter((l) => l.currentQuantity > 0)),
      error: () => this.itemLots.set([]),
    });
  }

  submit(): void {
    const itemId = this.selectedItemId();
    if (!itemId || this.quantity <= 0) return;
    this.saving.set(true);
    this.inventoryService
      .recordTypedAdjustment(
        {
          branchId: this.branchId(),
          inventoryItemId: itemId,
          reason: this.selectedReason(),
          quantity: this.quantity,
          lotId: this.selectedLotId || null,
          unitCost: this.direction() === 'IN' ? this.unitCost : null,
          notes: this.notes.trim() || null,
        },
        this.branchId()
      )
      .subscribe({
        next: () => {
          this.saving.set(false);
          this.drawerOpen.set(false);
          this.completed.emit();
        },
        error: () => this.saving.set(false),
      });
  }

  getMovementLabel(type: string): string {
    switch (type) {
      case 'PURCHASE_IN': return 'Compra';
      case 'INITIAL_STOCK':
      case 'INITIAL_INVENTORY': return 'Stock Inicial';
      case 'SALE_OUT':
      case 'SALE_CONSUMPTION': return 'Venta POS';
      case 'OPERATIONAL_CONSUMPTION': return 'Consumo Op.';
      case 'EXPIRED_WRITE_OFF': return 'Vencimiento';
      case 'WASTE_DAMAGE':
      case 'WASTE_ADJUSTMENT':
      case 'WASTE_OUT': return 'Merma / Daño';
      case 'INTERNAL_CAPITALIZATION': return 'Uso Interno';
      case 'PHYSICAL_COUNT_ADJUSTMENT': return 'Conteo Físico';
      case 'FOUND_SURPLUS': return 'Sobrante';
      case 'SUPPLIER_BONUS': return 'Bonificación';
      case 'CANCELLATION_REVERSAL': return 'Anulación';
      case 'TRANSFER_OUT': return 'Traslado (salida)';
      case 'TRANSFER_IN': return 'Traslado (entrada)';
      default: return type;
    }
  }

  private readonly outboundTypes = new Set([
    'SALE_OUT',
    'SALE_CONSUMPTION',
    'OPERATIONAL_CONSUMPTION',
    'EXPIRED_WRITE_OFF',
    'WASTE_DAMAGE',
    'WASTE_ADJUSTMENT',
    'WASTE_OUT',
    'INTERNAL_CAPITALIZATION',
    'ADJUSTMENT_OUT',
    'TRANSFER_OUT',
  ]);

  private readonly inboundTypes = new Set([
    'PURCHASE_IN',
    'INITIAL_STOCK',
    'INITIAL_INVENTORY',
    'FOUND_SURPLUS',
    'SUPPLIER_BONUS',
    'RETURN_IN',
    'CANCELLATION_REVERSAL',
    'ADJUSTMENT_IN',
    'TRANSFER_IN',
  ]);

  private readonly outboundReasons = new Set([
    'OPERATIONAL_CONSUMPTION',
    'EXPIRED_WRITE_OFF',
    'WASTE_DAMAGE',
    'INTERNAL_CAPITALIZATION',
  ]);

  private readonly inboundReasons = new Set([
    'PURCHASE',
    'FOUND_SURPLUS',
    'SUPPLIER_BONUS',
  ]);

  getMovementDirection(movement: Pick<KardexMovementDto, 'movementType' | 'movementReason' | 'quantity'>): 'IN' | 'OUT' | 'NEUTRAL' {
    if ((movement.quantity ?? 0) < 0) return 'OUT';
    const type = (movement.movementType ?? '').toUpperCase();
    if (this.outboundTypes.has(type) || type.endsWith('_OUT')) return 'OUT';
    if (this.inboundTypes.has(type) || type.endsWith('_IN')) return 'IN';
    const reason = (movement.movementReason ?? '').toUpperCase();
    if (this.outboundReasons.has(reason)) return 'OUT';
    if (this.inboundReasons.has(reason)) return 'IN';
    return 'NEUTRAL';
  }

  getMovementDisplayQuantity(movement: Pick<KardexMovementDto, 'quantity'>): number {
    return Math.abs(movement.quantity ?? 0);
  }

  getMovementSignPrefix(movement: Pick<KardexMovementDto, 'movementType' | 'movementReason' | 'quantity'>): string {
    const dir = this.getMovementDirection(movement);
    if (dir === 'OUT') return '-';
    if (dir === 'IN') return '+';
    return '';
  }

  getMovementQuantityClass(movement: Pick<KardexMovementDto, 'movementType' | 'movementReason' | 'quantity'>): string {
    const dir = this.getMovementDirection(movement);
    if (dir === 'OUT') return 'text-error';
    if (dir === 'IN') return 'text-success';
    return 'text-link';
  }

  getMovementColor(type: string): 'success' | 'primary' | 'warning' | 'error' | 'neutral' {
    if (['PURCHASE_IN', 'INITIAL_STOCK', 'INITIAL_INVENTORY', 'FOUND_SURPLUS', 'SUPPLIER_BONUS', 'CANCELLATION_REVERSAL'].includes(type)) {
      return 'success';
    }
    if (['SALE_OUT', 'SALE_CONSUMPTION'].includes(type)) return 'primary';
    if (['OPERATIONAL_CONSUMPTION', 'INTERNAL_CAPITALIZATION'].includes(type)) return 'warning';
    if (['EXPIRED_WRITE_OFF', 'WASTE_DAMAGE', 'WASTE_ADJUSTMENT', 'WASTE_OUT'].includes(type)) return 'error';
    return 'neutral';
  }
}
