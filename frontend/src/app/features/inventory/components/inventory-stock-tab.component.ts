import { CommonModule } from '@angular/common';
import { Component, computed, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import {
  CreateInventoryCategoryRequest,
  CreateInventoryItemRequest,
  INVENTORY_NATURE_OPTIONS,
  InventoryCategoryDto,
  InventoryItemDto,
  InventoryItemNature,
  InventoryItemPackagingDto,
  InventoryLotDto,
  RotationPolicy,
  StockBalanceDto,
  UpdateInventoryItemRequest,
  getInventoryNatureLabel,
} from '../../../core/models/inventory.models';
import { CategoryDto } from '../../../core/models/catalog.models';
import { InventoryService } from '../../../core/services/inventory.service';
import { BadgeComponent } from '../../../shared/components/ui/badge/badge.component';
import { ButtonComponent } from '../../../shared/components/ui/button/button.component';
import { DrawerComponent } from '../../../shared/components/ui/drawer/drawer.component';
import { IconComponent } from '../../../shared/components/ui/icon/icon.component';
import { StepSectionComponent } from '../../../shared/components/ui/step-section/step-section.component';
import { TablePaginationComponent } from '../../../shared/components/ui/table-pagination/table-pagination.component';
import { LifecycleImpactModalComponent } from '../../../shared/components/ui/lifecycle-impact-modal/lifecycle-impact-modal.component';
import {
  LifecycleAction,
  LifecycleExecutionRequest,
  LifecycleImpactDto,
} from '../../../core/models/lifecycle.models';

export interface InventoryStockRow {
  item: InventoryItemDto;
  stock: StockBalanceDto | null;
  displayQty: number;
  displayCost: number;
  displayValue: number;
  isLowStock: boolean;
  isOutOfStock: boolean;
  activeLotsCount: number;
  expiringSoonQty: number;
  expiredQty: number;
  earliestExpiry: string | null;
}

@Component({
  selector: 'app-inventory-stock-tab',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    BadgeComponent,
    ButtonComponent,
    DrawerComponent,
    IconComponent,
    StepSectionComponent,
    TablePaginationComponent,
    LifecycleImpactModalComponent,
  ],
  template: `
    <div class="space-y-4">
      <!-- KPI Row -->
      <section class="grid grid-cols-2 lg:grid-cols-4 gap-3">
        <div class="tecton-card p-4">
          <span class="text-[11px] font-semibold uppercase tracking-wider text-bodytext block">Artículos Activos</span>
          <strong class="text-2xl font-bold text-link tabular-nums mt-1 block" data-testid="kpi-active-items">
            {{ activeItemsCount() }}
          </strong>
        </div>
        <div class="tecton-card p-4">
          <span class="text-[11px] font-semibold uppercase tracking-wider text-bodytext block">Valor Total Stock (WAC)</span>
          <strong class="text-2xl font-bold text-primary tabular-nums mt-1 block" data-testid="kpi-total-value">
            Bs {{ totalValuation() | number:'1.2-2' }}
          </strong>
        </div>
        <div class="tecton-card p-4">
          <span class="text-[11px] font-semibold uppercase tracking-wider text-bodytext block">Stock Bajo / Agotado</span>
          <strong class="text-2xl font-bold text-warning tabular-nums mt-1 block" data-testid="kpi-low-stock">
            {{ lowOrOutCount() }}
          </strong>
        </div>
        <div class="tecton-card p-4">
          <span class="text-[11px] font-semibold uppercase tracking-wider text-bodytext block">Lotes por Vencer (30d)</span>
          <strong
            class="text-2xl font-bold tabular-nums mt-1 block"
            [ngClass]="expiringLotsCount() > 0 ? 'text-error' : 'text-success'"
            data-testid="kpi-expiring-lots"
          >
            {{ expiringLotsCount() }}
          </strong>
        </div>
      </section>

      <!-- Main Push-Container Workspace (Tree + Stock Table | Relative Drawer) -->
      <div class="flex flex-col lg:flex-row gap-4 items-start">
        <div class="flex-1 min-w-0 w-full flex flex-col xl:flex-row gap-4 items-start">
          <!-- Collapsible Left Category Tree -->
          @if (!treeCollapsed()) {
            <aside
              data-testid="inventory-category-tree"
              class="w-full xl:w-64 shrink-0 tecton-card overflow-hidden"
            >
              <div class="px-3.5 py-3 border-b border-border flex items-center justify-between gap-2">
                <span class="text-xs font-bold uppercase tracking-wider text-link">Categorías</span>
                <div class="flex items-center gap-1">
                  <button
                    type="button"
                    data-testid="create-inv-category-btn"
                    (click)="openCategoryDrawer()"
                    class="text-[11px] font-bold text-primary hover:underline px-1.5 py-0.5 rounded cursor-pointer"
                  >
                    + Categoría
                  </button>
                  <button
                    type="button"
                    (click)="treeCollapsed.set(true)"
                    class="p-1 rounded hover:bg-surface-muted text-bodytext cursor-pointer"
                    title="Ocultar árbol"
                    aria-label="Ocultar árbol de categorías"
                  >
                    <app-icon name="arrow-left" size="xs"></app-icon>
                  </button>
                </div>
              </div>

              <div class="p-2 space-y-0.5 max-h-[540px] overflow-y-auto text-xs">
                <button
                  type="button"
                  data-testid="category-tree-all"
                  (click)="selectedCategoryId.set(null); pageIndex.set(0)"
                  class="w-full text-left px-2.5 py-2 rounded-lg flex items-center justify-between transition-colors cursor-pointer"
                  [ngClass]="
                    selectedCategoryId() === null
                      ? 'bg-lightprimary text-primary font-bold'
                      : 'text-link hover:bg-surface-muted'
                  "
                >
                  <span class="truncate">Todas las categorías</span>
                  <span class="text-[11px] font-semibold opacity-80 tabular-nums">{{ allRows().length }}</span>
                </button>

                @for (cat of sortedCategories(); track cat.id) {
                  <div class="group flex items-center gap-1">
                    <button
                      type="button"
                      [attr.data-testid]="'category-tree-node-' + cat.code"
                      (click)="selectedCategoryId.set(cat.id); pageIndex.set(0)"
                      class="flex-1 min-w-0 text-left py-1.5 pr-2 rounded-lg flex items-center justify-between transition-colors cursor-pointer"
                      [style.paddingLeft.px]="10 + Math.min(cat.depth, 3) * 14"
                      [ngClass]="
                        selectedCategoryId() === cat.id
                          ? 'bg-lightprimary text-primary font-bold'
                          : 'text-bodytext hover:text-link hover:bg-surface-muted'
                      "
                    >
                      <span class="truncate">{{ cat.code }} · {{ cat.name }}</span>
                      <span class="text-[10px] tabular-nums opacity-75 shrink-0 ml-1">{{ getCategoryCount(cat.id) }}</span>
                    </button>
                    <button
                      type="button"
                      (click)="editCategory(cat)"
                      class="opacity-0 group-hover:opacity-100 p-1 rounded hover:bg-surface-muted text-bodytext hover:text-primary transition-opacity cursor-pointer"
                      title="Editar categoría"
                    >
                      <app-icon name="pen-new-square" size="xs"></app-icon>
                    </button>
                  </div>
                }
              </div>
            </aside>
          }

          <!-- Center Stock Table -->
          <section class="flex-1 min-w-0 w-full tecton-card overflow-hidden">
            <!-- Filters -->
            <div class="p-4 border-b border-border space-y-3 bg-surface-muted/40">
              <div class="flex flex-wrap items-center gap-2">
                @if (treeCollapsed()) {
                  <button
                    type="button"
                    (click)="treeCollapsed.set(false)"
                    class="px-2.5 py-1.5 rounded-lg border border-border bg-surface text-xs font-semibold text-link hover:border-primary flex items-center gap-1.5 cursor-pointer"
                  >
                    <app-icon name="list" size="xs"></app-icon>
                    <span>Categorías</span>
                  </button>
                }
                <div class="relative flex-1 min-w-[200px]">
                  <app-icon
                    name="magnifer"
                    size="xs"
                    class="absolute left-3 top-1/2 -translate-y-1/2 text-bodytext pointer-events-none"
                  ></app-icon>
                  <input
                    type="text"
                    data-testid="stock-search-input"
                    [ngModel]="searchTerm()"
                    (ngModelChange)="searchTerm.set($event); pageIndex.set(0)"
                    placeholder="Buscar por nombre, SKU o escanear código de barras..."
                    class="form-control pl-8 text-xs w-full"
                  />
                </div>
                <label class="inline-flex items-center gap-2 px-3 py-1.5 rounded-lg border border-border bg-surface text-xs font-medium text-link cursor-pointer select-none">
                  <input
                    type="checkbox"
                    data-testid="stock-alerts-only-toggle"
                    [ngModel]="alertsOnly()"
                    (ngModelChange)="alertsOnly.set($event); pageIndex.set(0)"
                    class="w-3.5 h-3.5 rounded text-primary"
                  />
                  <span>Con alertas</span>
                </label>
                <select
                  data-testid="stock-status-filter"
                  [ngModel]="statusFilter()"
                  (ngModelChange)="statusFilter.set($event); pageIndex.set(0)"
                  class="form-control text-xs w-auto"
                >
                  <option value="ACTIVE">Activos</option>
                  <option value="PAUSED">Pausados</option>
                  <option value="ALL">Todos</option>
                </select>
              </div>

              <!-- Nature Chips -->
              <div class="flex flex-wrap gap-1.5">
                <button
                  type="button"
                  (click)="selectedNature.set(''); pageIndex.set(0)"
                  class="px-3 py-1 rounded-full text-[11px] font-semibold border transition-colors cursor-pointer"
                  [ngClass]="
                    selectedNature() === ''
                      ? 'bg-lightprimary border-primary/40 text-primary'
                      : 'bg-surface border-border text-bodytext hover:text-link'
                  "
                >
                  Todos
                </button>
                @for (opt of natureOptions; track opt.value) {
                  <button
                    type="button"
                    [attr.data-testid]="'nature-chip-' + opt.value"
                    (click)="selectedNature.set(opt.value); pageIndex.set(0)"
                    class="px-3 py-1 rounded-full text-[11px] font-semibold border transition-colors cursor-pointer"
                    [ngClass]="
                      selectedNature() === opt.value
                        ? 'bg-lightprimary border-primary/40 text-primary'
                        : 'bg-surface border-border text-bodytext hover:text-link'
                    "
                  >
                    {{ opt.shortLabel }}
                  </button>
                }
              </div>
            </div>

            <!-- Table -->
            <div class="overflow-x-auto">
              <table class="w-full text-left border-collapse text-xs" data-testid="inventory-stock-table">
                <thead>
                  <tr class="border-b border-border bg-surface-muted text-[11px] uppercase tracking-wider text-bodytext">
                    <th class="px-4 py-2.5 font-semibold">Artículo / SKU</th>
                    <th class="px-3 py-2.5 font-semibold">Naturaleza</th>
                    <th class="px-3 py-2.5 font-semibold text-right">Stock Actual</th>
                    <th class="px-3 py-2.5 font-semibold text-right">Costo Prom. (WAC)</th>
                    <th class="px-3 py-2.5 font-semibold">Lotes / Venc.</th>
                    <th class="px-3 py-2.5 font-semibold text-right">Acciones</th>
                  </tr>
                </thead>
                <tbody class="divide-y divide-border">
                  @for (row of paginatedRows(); track row.item.id) {
                    <tr class="hover:bg-surface-muted/50 transition-colors" [class.opacity-60]="!row.item.isActive">
                      <td class="px-4 py-3">
                        <div class="font-semibold text-link flex items-center gap-1.5">
                          <span>{{ row.item.name }}</span>
                          @if (!row.item.isActive) {
                            <app-badge color="neutral" size="sm">Pausado</app-badge>
                          }
                        </div>
                        <div class="text-[11px] text-bodytext font-mono">
                          SKU: {{ row.item.code }}
                          @if (row.item.barcode) {
                            <span> · EAN {{ row.item.barcode }}</span>
                          }
                          @if (row.item.categoryName) {
                            <span class="font-sans"> · {{ row.item.categoryName }}</span>
                          }
                        </div>
                      </td>
                      <td class="px-3 py-3 whitespace-nowrap">
                        <app-badge
                          size="sm"
                          [color]="row.item.itemNature === 'OPERATIONAL_SUPPLY' ? 'secondary' : row.item.itemNature === 'PACKAGING' ? 'info' : row.item.itemNature === 'RAW_MATERIAL' ? 'warning' : 'primary'"
                        >
                          {{ natureLabel(row.item.itemNature) }}
                        </app-badge>
                      </td>
                      <td class="px-3 py-3 text-right whitespace-nowrap tabular-nums font-bold">
                        <span
                          [ngClass]="row.isOutOfStock ? 'text-error' : row.isLowStock ? 'text-warning' : 'text-link'"
                        >
                          {{ row.displayQty | number:'1.0-4' }} {{ row.item.unit }}
                        </span>
                        @if (row.isOutOfStock) {
                          <div class="text-[10px] text-error font-semibold">Agotado</div>
                        } @else if (row.isLowStock) {
                          <div class="text-[10px] text-warning font-semibold">Bajo mín. ({{ row.item.minStock }})</div>
                        }
                      </td>
                      <td class="px-3 py-3 text-right whitespace-nowrap tabular-nums font-semibold text-link">
                        Bs {{ row.displayCost | number:'1.2-4' }}
                      </td>
                      <td class="px-3 py-3 whitespace-nowrap">
                        @if (row.expiredQty > 0) {
                          <app-badge color="error" size="sm">
                            Vencido ({{ row.expiredQty | number:'1.0-2' }})
                          </app-badge>
                        } @else if (row.activeLotsCount > 0) {
                          <app-badge [color]="row.expiringSoonQty > 0 ? 'warning' : 'success'" size="sm">
                            {{ row.activeLotsCount }} lote(s)
                            @if (row.earliestExpiry) {
                              · {{ row.earliestExpiry }}
                            }
                          </app-badge>
                        } @else {
                          <span class="text-[11px] text-bodytext/70">Sin lotes</span>
                        }
                      </td>
                      <td class="px-3 py-3 text-right whitespace-nowrap">
                        <div class="inline-flex items-center gap-1">
                          <button
                            type="button"
                            [attr.data-testid]="'edit-item-btn-' + row.item.code"
                            (click)="openEditItem(row.item)"
                            class="p-1.5 rounded hover:bg-lightprimary text-bodytext hover:text-primary cursor-pointer"
                            title="Editar artículo y presentaciones"
                          >
                            <app-icon name="pen-new-square" size="xs"></app-icon>
                          </button>
                          <button
                            type="button"
                            (click)="requestWriteOff.emit(row.item)"
                            class="p-1.5 rounded hover:bg-lightwarning text-bodytext hover:text-warning cursor-pointer"
                            title="Registrar baja o ajuste"
                          >
                            <app-icon name="tune" size="xs"></app-icon>
                          </button>
                          @if (canDelete()) {
                            <button
                              type="button"
                              (click)="openLifecycleModal('DELETE', 'ITEM', row.item.id, row.item.name)"
                              class="p-1.5 rounded hover:bg-lighterror text-bodytext hover:text-error cursor-pointer"
                              title="Archivar artículo"
                            >
                              <app-icon name="trash-bin" size="xs"></app-icon>
                            </button>
                          }
                        </div>
                      </td>
                    </tr>
                  } @empty {
                    <tr>
                      <td colspan="6" class="px-6 py-10 text-center text-bodytext">
                        No se encontraron artículos con los filtros actuales.
                      </td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>

            <div class="border-t border-border px-4 py-2.5">
              <app-table-pagination
                [totalItems]="filteredRows().length"
                [page]="pageIndex()"
                [pageSize]="pageSize()"
                itemLabel="artículos"
                (pageChange)="pageIndex.set($event)"
                (pageSizeChange)="pageSize.set($event); pageIndex.set(0)"
              ></app-table-pagination>
            </div>
          </section>
        </div>

        <!-- Push-Container Drawer: Artículo Maestro (3 pasos en acordeón) -->
        <app-drawer
          pageDrawer
          data-testid="item-master-drawer"
          [isOpen]="itemDrawerOpen()"
          [title]="editingItem() ? 'Editar Artículo de Inventario' : 'Nuevo Artículo de Inventario'"
          [subtitle]="editingItem() ? ('SKU: ' + editingItem()!.code) : 'Configuración progresiva: lo básico primero, empaques y lotes opcionales.'"
          width="md"
          [hasFooter]="true"
          (closed)="closeItemDrawer()"
        >
          <div class="space-y-3">
            <!-- Paso 1: Identificación y Unidad Base -->
            <app-step-section
              testId="item-step-1"
              [stepNumber]="1"
              title="Identificación y Unidad Base"
              subtitle="Categoría, naturaleza, SKU y unidad indivisible."
              [summary]="itemStep1Summary()"
              [expanded]="drawerStep() === 1"
              [completed]="drawerStep() > 1 && !!itemForm.name"
              (headerClick)="drawerStep.set(1)"
            >
              <div class="space-y-3 pt-1">
                <div>
                  <label for="invItemCat" class="text-[11px] font-semibold uppercase text-bodytext block mb-1">Categoría</label>
                  <select
                    id="invItemCat"
                    data-testid="item-category-select"
                    [(ngModel)]="itemForm.categoryId"
                    (ngModelChange)="applyCategoryDefaults($event)"
                    class="form-control text-xs"
                  >
                    <option [ngValue]="null">Sin categoría específica</option>
                    @for (cat of sortedCategories(); track cat.id) {
                      <option [ngValue]="cat.id">{{ cat.code }} · {{ cat.name }}</option>
                    }
                  </select>
                </div>

                <div>
                  <label for="invItemNature" class="text-[11px] font-semibold uppercase text-bodytext block mb-1">Naturaleza</label>
                  <select
                    id="invItemNature"
                    data-testid="item-nature-select"
                    [(ngModel)]="itemForm.itemNature"
                    class="form-control text-xs"
                  >
                    @for (opt of natureOptions; track opt.value) {
                      <option [value]="opt.value">{{ opt.label }}</option>
                    }
                  </select>
                </div>

                <div>
                  <label for="invItemName" class="text-[11px] font-semibold uppercase text-bodytext block mb-1">Nombre del Artículo *</label>
                  <input
                    id="invItemName"
                    type="text"
                    data-testid="item-name-input"
                    [(ngModel)]="itemForm.name"
                    placeholder="Ej. Agua Mineral 500ml o Insumo Base"
                    class="form-control text-xs"
                  />
                </div>

                <div class="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
                  <div>
                    <label for="invItemSku" class="text-[11px] font-semibold uppercase text-bodytext block mb-1">Código SKU (vacío = Auto)</label>
                    <input
                      id="invItemSku"
                      type="text"
                      data-testid="item-code-input"
                      [(ngModel)]="itemForm.code"
                      placeholder="Auto"
                      class="form-control text-xs font-mono"
                    />
                  </div>
                  <div>
                    <label for="invItemBarcode" class="text-[11px] font-semibold uppercase text-bodytext block mb-1">Código de Barras (EAN/UPC)</label>
                    <input
                      id="invItemBarcode"
                      type="text"
                      data-testid="item-barcode-input"
                      [(ngModel)]="itemForm.barcode"
                      placeholder="Escanear código..."
                      class="form-control text-xs font-mono"
                    />
                  </div>
                </div>

                <div class="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
                  <div>
                    <label for="invItemUnit" class="text-[11px] font-semibold uppercase text-bodytext block mb-1">Unidad Base *</label>
                    <select
                      id="invItemUnit"
                      data-testid="item-unit-select"
                      [(ngModel)]="itemForm.unit"
                      class="form-control text-xs"
                    >
                      @for (u of availableUnits; track u.value) {
                        <option [value]="u.value">{{ u.label }}</option>
                      }
                    </select>
                    <p class="text-[10px] text-bodytext mt-1">
                      El stock se actualiza únicamente mediante Compras, Bajas o Conteo Físico.
                    </p>
                  </div>
                  <div>
                    <label for="invItemMin" class="text-[11px] font-semibold uppercase text-bodytext block mb-1">Alerta Stock Mín.</label>
                    <input
                      id="invItemMin"
                      type="number"
                      min="0"
                      step="1"
                      data-testid="item-min-stock-input"
                      [(ngModel)]="itemForm.minStock"
                      class="form-control text-xs font-mono"
                    />
                  </div>
                </div>

                @if (!editingItem()) {
                  <div class="grid grid-cols-2 gap-2.5 p-2.5 rounded-lg bg-surface-muted border border-border">
                    <div>
                      <label for="invItemInitStock" class="text-[10px] font-semibold uppercase text-bodytext block mb-1">Stock Inicial (Opc.)</label>
                      <input
                        id="invItemInitStock"
                        type="number"
                        min="0"
                        step="0.01"
                        data-testid="item-initial-stock-input"
                        [(ngModel)]="itemForm.currentStock"
                        class="form-control text-xs font-mono"
                      />
                    </div>
                    <div>
                      <label for="invItemBaseCost" class="text-[10px] font-semibold uppercase text-bodytext block mb-1">Costo Unit. (Bs)</label>
                      <input
                        id="invItemBaseCost"
                        type="number"
                        min="0"
                        step="0.01"
                        data-testid="item-base-cost-input"
                        [(ngModel)]="itemForm.baseUnitCost"
                        class="form-control text-xs font-mono"
                      />
                    </div>
                  </div>
                }
              </div>
            </app-step-section>

            <!-- Paso 2: Presentaciones de Compra (Packagings) -->
            <app-step-section
              testId="item-step-2"
              [stepNumber]="2"
              title="Presentaciones de Compra (Opcional)"
              subtitle="Compra en cajas o packs y controla por unidad base."
              [summary]="itemStep2Summary()"
              [expanded]="drawerStep() === 2"
              (headerClick)="drawerStep.set(2)"
            >
              @if (!editingItem()) {
                <p class="text-xs text-bodytext py-1">
                  Guarda primero el artículo para agregar presentaciones de compra (ej. Caja × 24 {{ itemForm.unit }}).
                </p>
              } @else {
                <div class="space-y-2.5 pt-1">
                  @for (pkg of itemPackagings(); track pkg.id) {
                    <div class="flex items-center justify-between gap-2 p-2.5 rounded-lg bg-surface border border-border text-xs">
                      <div class="min-w-0">
                        <div class="font-semibold text-link truncate">{{ pkg.name }}</div>
                        <div class="text-[11px] text-bodytext font-mono">
                          Factor: × {{ pkg.factorToBase }} {{ editingItem()!.unit }}
                          @if (pkg.barcode) { · EAN {{ pkg.barcode }} }
                        </div>
                      </div>
                      <button
                        type="button"
                        (click)="removePackaging(pkg.id)"
                        class="p-1 text-error hover:bg-lighterror rounded cursor-pointer"
                        title="Eliminar presentación"
                      >
                        <app-icon name="trash-bin" size="xs"></app-icon>
                      </button>
                    </div>
                  } @empty {
                    <p class="text-[11px] text-bodytext italic">Sin presentaciones configuradas aún.</p>
                  }

                  <div class="p-2.5 rounded-lg bg-surface-muted border border-border space-y-2">
                    <div class="grid grid-cols-2 gap-2">
                      <input
                        type="text"
                        data-testid="packaging-name-input"
                        [(ngModel)]="newPkg.name"
                        placeholder="Ej. Caja proveedor"
                        class="form-control text-xs"
                      />
                      <input
                        type="number"
                        min="0.0001"
                        step="1"
                        data-testid="packaging-factor-input"
                        [(ngModel)]="newPkg.factorToBase"
                        placeholder="Factor x N"
                        class="form-control text-xs font-mono"
                      />
                    </div>
                    <div class="flex items-center gap-2">
                      <input
                        type="text"
                        [(ngModel)]="newPkg.barcode"
                        placeholder="Barcode caja (opcional)"
                        class="form-control text-xs font-mono flex-1"
                      />
                      <app-button
                        variant="neutral"
                        size="sm"
                        data-testid="add-packaging-btn"
                        (btnClick)="addPackaging()"
                      >
                        + Agregar
                      </app-button>
                    </div>
                  </div>
                </div>
              }
            </app-step-section>

            <!-- Paso 3: Lotes, Caducidad y Publicación Directa POS -->
            <app-step-section
              testId="item-step-3"
              [stepNumber]="3"
              title="Control de Lotes, Caducidad y POS"
              subtitle="Trazabilidad FEFO/FIFO y publicación rápida en mostrador."
              [summary]="itemStep3Summary()"
              [expanded]="drawerStep() === 3"
              (headerClick)="drawerStep.set(3)"
            >
              <div class="space-y-3 pt-1 text-xs">
                <label class="flex items-center justify-between gap-2 p-2.5 rounded-lg bg-surface-muted border border-border cursor-pointer">
                  <span class="font-semibold text-link">Controlar por Lotes</span>
                  <input type="checkbox" data-testid="item-track-lots-toggle" [(ngModel)]="itemForm.trackLots" class="w-4 h-4 rounded text-primary" />
                </label>

                @if (itemForm.trackLots) {
                  <label class="flex items-center justify-between gap-2 p-2.5 rounded-lg bg-surface-muted border border-border cursor-pointer">
                    <span class="font-semibold text-link">Controlar Fecha de Vencimiento (FEFO)</span>
                    <input
                      type="checkbox"
                      data-testid="item-track-exp-toggle"
                      [(ngModel)]="itemForm.trackExpiration"
                      (ngModelChange)="itemForm.rotationPolicy = $event ? 'FEFO' : 'FIFO'"
                      class="w-4 h-4 rounded text-primary"
                    />
                  </label>

                  <div class="grid grid-cols-2 gap-2.5">
                    <div>
                      <label for="invRotation" class="text-[10px] font-semibold uppercase text-bodytext block mb-1">Rotación</label>
                      <select id="invRotation" [(ngModel)]="itemForm.rotationPolicy" class="form-control text-xs">
                        <option value="FEFO">FEFO (Próx. a vencer)</option>
                        <option value="FIFO">FIFO (Primero en entrar)</option>
                        <option value="NONE">Sin política</option>
                      </select>
                    </div>
                    <div>
                      <label for="invAlertDays" class="text-[10px] font-semibold uppercase text-bodytext block mb-1">Alerta (días)</label>
                      <input id="invAlertDays" type="number" min="0" [(ngModel)]="itemForm.expiryAlertDays" class="form-control text-xs font-mono" />
                    </div>
                  </div>
                }

                @if (!editingItem()) {
                  <div class="p-3 rounded-lg bg-lightprimary/40 border border-primary/25 space-y-2.5">
                    <label class="flex items-center justify-between gap-2 cursor-pointer">
                      <span class="font-bold text-primary">Publicar como Vendible Directo en POS</span>
                      <input
                        type="checkbox"
                        data-testid="item-publish-pos-toggle"
                        [ngModel]="itemForm.catalogTarget === 'DIRECT_SELLABLE'"
                        (ngModelChange)="itemForm.catalogTarget = $event ? 'DIRECT_SELLABLE' : 'INVENTORY_ONLY'"
                        class="w-4 h-4 rounded text-primary"
                      />
                    </label>
                    @if (itemForm.catalogTarget === 'DIRECT_SELLABLE') {
                      <div class="grid grid-cols-2 gap-2">
                        <select [(ngModel)]="itemForm.catalogCategoryId" class="form-control text-xs">
                          <option [ngValue]="null">Categoría POS...</option>
                          @for (cc of catalogCategories(); track cc.id) {
                            <option [ngValue]="cc.id">{{ cc.name }}</option>
                          }
                        </select>
                        <input
                          type="number"
                          min="0"
                          step="0.5"
                          [(ngModel)]="itemForm.catalogSalePrice"
                          placeholder="Precio venta Bs"
                          class="form-control text-xs font-mono"
                        />
                      </div>
                    }
                  </div>
                }
              </div>
            </app-step-section>
          </div>

          <div drawerFooter class="flex items-center justify-end gap-2">
            <app-button variant="neutral" size="sm" (btnClick)="closeItemDrawer()">Cancelar</app-button>
            <app-button
              variant="primary"
              size="sm"
              data-testid="save-item-btn"
              [disabled]="!itemForm.name.trim() || saving()"
              (btnClick)="saveItem()"
            >
              {{ saving() ? 'Guardando...' : 'Guardar Artículo' }}
            </app-button>
          </div>
        </app-drawer>

        <!-- Push-Container Drawer: Categoría de Inventario -->
        <app-drawer
          pageDrawer
          data-testid="inv-category-drawer"
          [isOpen]="categoryDrawerOpen()"
          [title]="editingCategory() ? 'Editar Categoría' : 'Nueva Categoría de Inventario'"
          subtitle="Estructura jerárquica tipo plan de cuentas."
          width="md"
          [hasFooter]="true"
          (closed)="categoryDrawerOpen.set(false)"
        >
          <div class="space-y-3 text-xs">
            <div>
              <label for="catParent" class="text-[11px] font-semibold uppercase text-bodytext block mb-1">Categoría Padre</label>
              <select id="catParent" [(ngModel)]="categoryForm.parentId" class="form-control text-xs">
                <option [ngValue]="null">Nivel raíz</option>
                @for (cat of sortedCategories(); track cat.id) {
                  <option [ngValue]="cat.id" [disabled]="editingCategory()?.id === cat.id">{{ cat.code }} · {{ cat.name }}</option>
                }
              </select>
            </div>
            <div class="grid grid-cols-3 gap-2">
              <div>
                <label for="catCode" class="text-[11px] font-semibold uppercase text-bodytext block mb-1">Código *</label>
                <input id="catCode" type="text" [(ngModel)]="categoryForm.code" placeholder="10.04" class="form-control text-xs font-mono" />
              </div>
              <div class="col-span-2">
                <label for="catName" class="text-[11px] font-semibold uppercase text-bodytext block mb-1">Nombre *</label>
                <input id="catName" type="text" [(ngModel)]="categoryForm.name" placeholder="Ej. Proteínas" class="form-control text-xs" />
              </div>
            </div>
            <div class="grid grid-cols-2 gap-2">
              <div>
                <label for="catNature" class="text-[11px] font-semibold uppercase text-bodytext block mb-1">Naturaleza por defecto</label>
                <select id="catNature" [(ngModel)]="categoryForm.defaultItemNature" class="form-control text-xs">
                  <option [ngValue]="null">Heredar</option>
                  @for (opt of natureOptions; track opt.value) {
                    <option [ngValue]="opt.value">{{ opt.shortLabel }}</option>
                  }
                </select>
              </div>
              <div>
                <label for="catSkuPrefix" class="text-[11px] font-semibold uppercase text-bodytext block mb-1">Prefijo SKU</label>
                <input id="catSkuPrefix" type="text" [(ngModel)]="categoryForm.skuPrefix" placeholder="SUP" class="form-control text-xs font-mono uppercase" />
              </div>
            </div>
          </div>

          <div drawerFooter class="flex items-center justify-between gap-2">
            @if (editingCategory() && canDelete()) {
              <app-button
                variant="danger"
                size="sm"
                (btnClick)="openLifecycleModal('DELETE', 'CATEGORY', editingCategory()!.id, editingCategory()!.name)"
              >
                Archivar
              </app-button>
            } @else {
              <span></span>
            }
            <div class="flex items-center gap-2">
              <app-button variant="neutral" size="sm" (btnClick)="categoryDrawerOpen.set(false)">Cancelar</app-button>
              <app-button
                variant="primary"
                size="sm"
                data-testid="save-inv-category-btn"
                [disabled]="!categoryForm.code.trim() || !categoryForm.name.trim()"
                (btnClick)="saveCategory()"
              >
                Guardar
              </app-button>
            </div>
          </div>
        </app-drawer>
      </div>
    </div>

    <app-lifecycle-impact-modal
      [isOpen]="lifecycleModalOpen()"
      [impact]="lifecycleImpact()"
      (cancelModal)="lifecycleModalOpen.set(false)"
      (confirmExecution)="confirmLifecycle($event)"
    ></app-lifecycle-impact-modal>
  `,
})
export class InventoryStockTabComponent {
  private readonly inventoryService = inject(InventoryService);
  protected readonly Math = Math;

  readonly branchId = input<string | null>(null);
  readonly catalogCategories = input<CategoryDto[]>([]);
  readonly canDelete = input<boolean>(false);

  readonly dataChanged = output<void>();
  readonly requestWriteOff = output<InventoryItemDto>();

  readonly natureOptions = INVENTORY_NATURE_OPTIONS;
  readonly availableUnits = [
    { value: 'UNIT', label: 'UND — Unidad indivisible' },
    { value: 'KG', label: 'KG — Kilogramo' },
    { value: 'GRAM', label: 'GRAM — Gramo' },
    { value: 'LITER', label: 'LITER — Litro' },
    { value: 'ML', label: 'ML — Mililitro' },
    { value: 'PACK', label: 'PACK — Paquete' },
  ];

  // Filters & UI state
  readonly treeCollapsed = signal(false);
  readonly selectedCategoryId = signal<string | null>(null);
  readonly selectedNature = signal<InventoryItemNature | ''>('');
  readonly searchTerm = signal('');
  readonly alertsOnly = signal(false);
  readonly statusFilter = signal<'ACTIVE' | 'PAUSED' | 'ALL'>('ACTIVE');
  readonly pageIndex = signal(0);
  readonly pageSize = signal(10);

  // Item Drawer state
  readonly itemDrawerOpen = signal(false);
  readonly editingItem = signal<InventoryItemDto | null>(null);
  readonly drawerStep = signal<1 | 2 | 3>(1);
  readonly saving = signal(false);
  readonly itemPackagings = signal<InventoryItemPackagingDto[]>([]);
  itemForm = this.emptyItemForm();
  newPkg = { name: '', factorToBase: 12, barcode: '' };

  // Category Drawer state
  readonly categoryDrawerOpen = signal(false);
  readonly editingCategory = signal<InventoryCategoryDto | null>(null);
  categoryForm: CreateInventoryCategoryRequest = {
    parentId: null,
    code: '',
    name: '',
    defaultItemNature: null,
    skuPrefix: '',
  };

  // Lifecycle modal
  readonly lifecycleModalOpen = signal(false);
  readonly lifecycleAction = signal<LifecycleAction>('DELETE');
  readonly lifecycleKind = signal<'ITEM' | 'CATEGORY'>('ITEM');
  readonly lifecycleTargetId = signal<string | null>(null);
  readonly lifecycleTargetName = signal('');
  readonly lifecycleImpact = signal<LifecycleImpactDto | null>(null);

  readonly sortedCategories = computed(() =>
    [...this.inventoryService.categories()].sort((a, b) => a.code.localeCompare(b.code))
  );

  readonly allRows = computed<InventoryStockRow[]>(() => {
    const stockByItem = new Map<string, StockBalanceDto>();
    for (const s of this.inventoryService.stockList()) {
      stockByItem.set(s.inventoryItemId, s);
    }
    const lotsByItem = new Map<string, InventoryLotDto[]>();
    for (const l of this.inventoryService.lots()) {
      if (l.currentQuantity > 0) {
        const list = lotsByItem.get(l.inventoryItemId) ?? [];
        list.push(l);
        lotsByItem.set(l.inventoryItemId, list);
      }
    }

    return this.inventoryService.inventoryItems().map((item) => {
      const stock = stockByItem.get(item.id) ?? null;
      const itemLots = lotsByItem.get(item.id) ?? [];
      const qty = stock ? stock.currentQuantity : (item.currentStock ?? 0);
      const cost = stock ? stock.averageUnitCost : (item.baseUnitCost ?? 0);
      const minStock = stock ? stock.minStock : (item.minStock ?? 0);
      const expiredQty = stock?.expiredQuantity ?? itemLots.filter((l) => l.expirySemaphore === 'EXPIRED').reduce((a, b) => a + b.currentQuantity, 0);
      const expiringSoonQty = stock?.expiringSoonQuantity ?? itemLots.filter((l) => l.expirySemaphore === 'WARNING').reduce((a, b) => a + b.currentQuantity, 0);
      const earliestExpiry = itemLots.map((l) => l.expirationDate).filter((d): d is string => !!d).sort()[0] ?? null;

      return {
        item,
        stock,
        displayQty: qty,
        displayCost: cost,
        displayValue: stock ? stock.totalValue : qty * cost,
        isOutOfStock: qty <= 0,
        isLowStock: stock ? stock.isLowStock : qty > 0 && qty <= minStock,
        activeLotsCount: stock?.activeLotsCount ?? itemLots.length,
        expiringSoonQty,
        expiredQty,
        earliestExpiry,
      };
    });
  });

  readonly allowedSubtreeIds = computed<Set<string> | null>(() => {
    const rootId = this.selectedCategoryId();
    if (!rootId) return null;
    const root = this.inventoryService.categories().find((c) => c.id === rootId);
    if (!root) return new Set([rootId]);
    const set = new Set<string>();
    for (const c of this.inventoryService.categories()) {
      if (c.materializedPath?.startsWith(root.materializedPath)) {
        set.add(c.id);
      }
    }
    return set;
  });

  readonly filteredRows = computed(() => {
    const q = this.searchTerm().trim().toLowerCase();
    const nature = this.selectedNature();
    const subtree = this.allowedSubtreeIds();
    const alerts = this.alertsOnly();
    const status = this.statusFilter();

    return this.allRows().filter((r) => {
      if (status === 'ACTIVE' && !r.item.isActive) return false;
      if (status === 'PAUSED' && r.item.isActive) return false;
      if (nature && r.item.itemNature !== nature) return false;
      if (subtree && (!r.item.categoryId || !subtree.has(r.item.categoryId))) return false;
      if (alerts && !r.isLowStock && !r.isOutOfStock && r.expiredQty <= 0 && r.expiringSoonQty <= 0) return false;
      if (q) {
        const hit =
          r.item.name.toLowerCase().includes(q) ||
          r.item.code.toLowerCase().includes(q) ||
          (r.item.barcode ?? '').toLowerCase().includes(q);
        if (!hit) return false;
      }
      return true;
    });
  });

  readonly paginatedRows = computed(() => {
    const start = this.pageIndex() * this.pageSize();
    return this.filteredRows().slice(start, start + this.pageSize());
  });

  readonly activeItemsCount = computed(() => this.allRows().filter((r) => r.item.isActive).length);
  readonly totalValuation = computed(() => this.allRows().reduce((acc, r) => acc + (r.displayValue || 0), 0));
  readonly lowOrOutCount = computed(() => this.allRows().filter((r) => r.item.isActive && (r.isLowStock || r.isOutOfStock)).length);
  readonly expiringLotsCount = computed(() => this.inventoryService.expiringSoonLotsCount());

  readonly itemStep1Summary = computed(() => {
    if (!this.itemForm.name.trim()) return 'Pendiente';
    return `${this.itemForm.name} · ${this.itemForm.unit} · ${getInventoryNatureLabel(this.itemForm.itemNature)}`;
  });

  readonly itemStep2Summary = computed(() => {
    const count = this.itemPackagings().length;
    if (count === 0) return 'Sin presentaciones adicionales';
    const first = this.itemPackagings()[0];
    return `${count} presentación(es): ${first.name} × ${first.factorToBase}`;
  });

  readonly itemStep3Summary = computed(() => {
    const parts: string[] = [];
    parts.push(this.itemForm.trackLots ? (this.itemForm.trackExpiration ? 'FEFO / Caducidad' : 'Lotes FIFO') : 'Sin lotes');
    if (!this.editingItem() && this.itemForm.catalogTarget === 'DIRECT_SELLABLE') {
      parts.push(`POS Bs ${this.itemForm.catalogSalePrice ?? 0}`);
    }
    return parts.join(' · ');
  });

  natureLabel(nature?: InventoryItemNature | null): string {
    return getInventoryNatureLabel(nature);
  }

  getCategoryCount(categoryId: string): number {
    const root = this.inventoryService.categories().find((c) => c.id === categoryId);
    if (!root) return 0;
    const ids = new Set(
      this.inventoryService
        .categories()
        .filter((c) => c.materializedPath?.startsWith(root.materializedPath))
        .map((c) => c.id)
    );
    return this.allRows().filter((r) => r.item.categoryId && ids.has(r.item.categoryId)).length;
  }

  openCreateItem(): void {
    this.categoryDrawerOpen.set(false);
    this.editingItem.set(null);
    this.itemPackagings.set([]);
    this.itemForm = this.emptyItemForm();
    if (this.selectedCategoryId()) {
      this.itemForm.categoryId = this.selectedCategoryId();
      this.applyCategoryDefaults(this.itemForm.categoryId);
    }
    this.drawerStep.set(1);
    this.itemDrawerOpen.set(true);
  }

  openEditItem(item: InventoryItemDto): void {
    this.categoryDrawerOpen.set(false);
    this.editingItem.set(item);
    this.itemForm = {
      branchId: item.branchId ?? null,
      categoryId: item.categoryId ?? null,
      code: item.code,
      barcode: item.barcode ?? '',
      name: item.name,
      unit: item.unit,
      itemType: item.itemType,
      itemNature: item.itemNature ?? 'MERCHANDISE',
      trackLots: Boolean(item.trackLots),
      trackExpiration: Boolean(item.trackExpiration),
      rotationPolicy: item.rotationPolicy ?? 'NONE',
      expiryAlertDays: item.expiryAlertDays ?? 30,
      baseUnitCost: item.baseUnitCost,
      currentStock: 0,
      minStock: item.minStock,
      isActive: item.isActive,
      catalogTarget: 'INVENTORY_ONLY',
      catalogCategoryId: null,
      catalogSalePrice: null,
    };
    this.drawerStep.set(1);
    this.itemDrawerOpen.set(true);
    this.inventoryService.getItemPackagings(item.id).subscribe({
      next: (pkgs) => this.itemPackagings.set(pkgs ?? []),
      error: () => this.itemPackagings.set([]),
    });
  }

  closeItemDrawer(): void {
    this.itemDrawerOpen.set(false);
    this.editingItem.set(null);
  }

  applyCategoryDefaults(catId: string | null): void {
    if (!catId || this.editingItem()) return;
    const cat = this.inventoryService.categories().find((c) => c.id === catId);
    if (!cat) return;
    if (cat.effectiveItemNature) {
      this.itemForm.itemNature = cat.effectiveItemNature;
    }
    this.itemForm.trackLots = cat.effectiveTrackLots;
    this.itemForm.trackExpiration = cat.effectiveTrackExpiration;
    this.itemForm.rotationPolicy = cat.effectiveTrackExpiration ? 'FEFO' : cat.effectiveTrackLots ? 'FIFO' : 'NONE';
    this.itemForm.expiryAlertDays = cat.effectiveExpiryAlertDays;
  }

  saveItem(): void {
    if (!this.itemForm.name.trim()) return;
    this.saving.set(true);
    const edit = this.editingItem();
    if (edit) {
      const req: UpdateInventoryItemRequest = {
        branchId: this.itemForm.branchId,
        categoryId: this.itemForm.categoryId,
        code: this.itemForm.code?.trim() || edit.code,
        barcode: this.itemForm.barcode?.trim() || null,
        name: this.itemForm.name.trim(),
        unit: this.itemForm.unit,
        itemType: this.itemForm.itemType,
        itemNature: this.itemForm.itemNature,
        trackLots: this.itemForm.trackLots,
        trackExpiration: this.itemForm.trackExpiration,
        rotationPolicy: this.itemForm.rotationPolicy as RotationPolicy,
        expiryAlertDays: this.itemForm.expiryAlertDays,
        baseUnitCost: this.itemForm.baseUnitCost,
        minStock: this.itemForm.minStock,
        isActive: this.itemForm.isActive,
      };
      this.inventoryService.updateItem(edit.id, req).subscribe({
        next: () => {
          this.saving.set(false);
          this.closeItemDrawer();
          this.dataChanged.emit();
        },
        error: () => this.saving.set(false),
      });
    } else {
      const req: CreateInventoryItemRequest = {
        ...this.itemForm,
        branchId: this.itemForm.branchId ?? this.branchId(),
        code: this.itemForm.code?.trim() || null,
        barcode: this.itemForm.barcode?.trim() || null,
        name: this.itemForm.name.trim(),
      };
      this.inventoryService.createItem(req).subscribe({
        next: () => {
          this.saving.set(false);
          this.closeItemDrawer();
          this.dataChanged.emit();
        },
        error: () => this.saving.set(false),
      });
    }
  }

  addPackaging(): void {
    const edit = this.editingItem();
    if (!edit || !this.newPkg.name.trim() || this.newPkg.factorToBase <= 0) return;
    this.inventoryService
      .createItemPackaging(edit.id, {
        name: this.newPkg.name.trim(),
        factorToBase: this.newPkg.factorToBase,
        barcode: this.newPkg.barcode.trim() || null,
        isDefaultPurchase: this.itemPackagings().length === 0,
        isActive: true,
      })
      .subscribe({
        next: (created) => {
          this.itemPackagings.update((list) => [...list, created]);
          this.newPkg = { name: '', factorToBase: 12, barcode: '' };
        },
      });
  }

  removePackaging(packagingId: string): void {
    const edit = this.editingItem();
    if (!edit) return;
    this.inventoryService.deleteItemPackaging(edit.id, packagingId).subscribe({
      next: () => this.itemPackagings.update((list) => list.filter((p) => p.id !== packagingId)),
    });
  }

  openCategoryDrawer(): void {
    this.itemDrawerOpen.set(false);
    this.editingCategory.set(null);
    this.categoryForm = {
      parentId: this.selectedCategoryId(),
      code: '',
      name: '',
      defaultItemNature: null,
      skuPrefix: '',
    };
    this.categoryDrawerOpen.set(true);
  }

  editCategory(cat: InventoryCategoryDto): void {
    this.itemDrawerOpen.set(false);
    this.editingCategory.set(cat);
    this.categoryForm = {
      parentId: cat.parentId ?? null,
      code: cat.code,
      name: cat.name,
      defaultItemNature: cat.defaultItemNature ?? null,
      skuPrefix: cat.skuPrefix ?? '',
    };
    this.categoryDrawerOpen.set(true);
  }

  saveCategory(): void {
    const edit = this.editingCategory();
    if (edit) {
      this.inventoryService.updateCategory(edit.id, this.categoryForm).subscribe({
        next: () => {
          this.categoryDrawerOpen.set(false);
          this.dataChanged.emit();
        },
      });
    } else {
      this.inventoryService.createCategory(this.categoryForm).subscribe({
        next: () => {
          this.categoryDrawerOpen.set(false);
          this.dataChanged.emit();
        },
      });
    }
  }

  openLifecycleModal(action: LifecycleAction, kind: 'ITEM' | 'CATEGORY', id: string, name: string): void {
    this.lifecycleAction.set(action);
    this.lifecycleKind.set(kind);
    this.lifecycleTargetId.set(id);
    this.lifecycleTargetName.set(name);
    this.lifecycleImpact.set(null);
    const req$ =
      kind === 'ITEM'
        ? this.inventoryService.getItemLifecycleImpact(id, action)
        : this.inventoryService.getCategoryLifecycleImpact(id, action);
    req$.subscribe({
      next: (impact) => {
        this.lifecycleImpact.set(impact);
        this.lifecycleModalOpen.set(true);
      },
    });
  }

  confirmLifecycle(request: LifecycleExecutionRequest): void {
    const id = this.lifecycleTargetId();
    if (!id) return;
    const req$ =
      this.lifecycleKind() === 'ITEM'
        ? this.inventoryService.deleteItem(id, request)
        : this.inventoryService.deleteCategory(id, request);
    req$.subscribe({
      next: () => {
        this.lifecycleModalOpen.set(false);
        this.categoryDrawerOpen.set(false);
        this.itemDrawerOpen.set(false);
        this.dataChanged.emit();
      },
    });
  }

  private emptyItemForm(): CreateInventoryItemRequest {
    return {
      branchId: null,
      categoryId: null,
      code: '',
      barcode: '',
      name: '',
      unit: 'UNIT',
      itemType: 'RAW',
      itemNature: 'MERCHANDISE',
      trackLots: false,
      trackExpiration: false,
      rotationPolicy: 'NONE',
      expiryAlertDays: 30,
      baseUnitCost: 0,
      currentStock: 0,
      minStock: 0,
      isActive: true,
      catalogTarget: 'INVENTORY_ONLY',
      catalogCategoryId: null,
      catalogSalePrice: null,
    };
  }
}
