import { CommonModule } from '@angular/common';
import { Component, OnInit, computed, effect, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { CategoryDto } from '../../../core/models/catalog.models';
import { InventoryItemNature, getInventoryNatureLabel } from '../../../core/models/inventory.models';
import {
  CatalogService,
  SyncBatchResultDto,
  UnlinkedCatalogItemDto,
  UnlinkedInventoryItemDto,
} from '../../../core/services/catalog.service';
import { BadgeComponent } from '../ui/badge/badge.component';
import { ButtonComponent } from '../ui/button/button.component';
import { IconComponent } from '../ui/icon/icon.component';

export type SyncDirection = 'inventory-to-catalog' | 'catalog-to-inventory';
export type SyncSortField = 'code' | 'name' | 'amount' | 'stock';

export interface InvSyncRow extends UnlinkedInventoryItemDto {
  selected: boolean;
  categoryId: string | null;
  salePrice: number | null;
}

export interface CatSyncRow extends UnlinkedCatalogItemDto {
  selected: boolean;
  unit: string;
  initialStock: number;
  unitCost: number;
}

@Component({
  selector: 'app-inventory-catalog-sync',
  standalone: true,
  imports: [CommonModule, FormsModule, BadgeComponent, ButtonComponent, IconComponent],
  templateUrl: './inventory-catalog-sync.component.html',
})
export class InventoryCatalogSyncComponent implements OnInit {
  private readonly catalogService = inject(CatalogService);

  readonly branchId = input<string | null>(null);
  readonly initialDirection = input<SyncDirection>('inventory-to-catalog');
  readonly catalogCategories = input<CategoryDto[]>([]);
  readonly completed = output<SyncBatchResultDto>();

  readonly direction = signal<SyncDirection>('inventory-to-catalog');
  readonly loading = signal<boolean>(false);
  readonly submitting = signal<boolean>(false);
  readonly searchQuery = signal<string>('');
  readonly natureFilter = signal<string>('MERCHANDISE');
  readonly sortField = signal<SyncSortField>('name');
  readonly sortAsc = signal<boolean>(true);
  readonly bulkCategoryId = signal<string | null>(null);
  readonly lastResult = signal<SyncBatchResultDto | null>(null);
  readonly errorMsg = signal<string | null>(null);

  readonly invRows = signal<InvSyncRow[]>([]);
  readonly catRows = signal<CatSyncRow[]>([]);

  readonly sortedCategories = computed<CategoryDto[]>(() => {
    const list = [...this.catalogCategories()];
    return list.sort((a, b) => {
      const orderDiff = (a.sortOrder ?? 0) - (b.sortOrder ?? 0);
      if (orderDiff !== 0) return orderDiff;
      return a.name.localeCompare(b.name);
    });
  });

  readonly defaultCategoryId = computed<string | null>(() => {
    const first = this.sortedCategories()[0];
    return first ? first.id : null;
  });

  readonly filteredInvRows = computed<InvSyncRow[]>(() => {
    const q = this.searchQuery().trim().toLowerCase();
    const nature = this.natureFilter();
    const field = this.sortField();
    const asc = this.sortAsc();

    return this.invRows()
      .filter((r) => {
        if (nature !== 'ALL' && r.itemNature !== nature) return false;
        if (!q) return true;
        return r.name.toLowerCase().includes(q) || r.code.toLowerCase().includes(q);
      })
      .sort((a, b) => {
        let cmp: number;
        if (field === 'code') cmp = a.code.localeCompare(b.code);
        else if (field === 'name') cmp = a.name.localeCompare(b.name);
        else if (field === 'amount') cmp = (a.baseUnitCost ?? 0) - (b.baseUnitCost ?? 0);
        else cmp = (a.currentStock ?? 0) - (b.currentStock ?? 0);
        return asc ? cmp : -cmp;
      });
  });

  readonly filteredCatRows = computed<CatSyncRow[]>(() => {
    const q = this.searchQuery().trim().toLowerCase();
    const field = this.sortField();
    const asc = this.sortAsc();

    return this.catRows()
      .filter((r) => {
        if (!q) return true;
        return r.name.toLowerCase().includes(q) || r.code.toLowerCase().includes(q);
      })
      .sort((a, b) => {
        let cmp: number;
        if (field === 'code') cmp = a.code.localeCompare(b.code);
        else if (field === 'name') cmp = a.name.localeCompare(b.name);
        else cmp = (a.basePrice ?? 0) - (b.basePrice ?? 0);
        return asc ? cmp : -cmp;
      });
  });

  readonly selectedInvCount = computed(() =>
    this.invRows().filter((r) => r.selected).length
  );

  readonly selectedCatCount = computed(() =>
    this.catRows().filter((r) => r.selected).length
  );

  readonly allVisibleInvSelected = computed(() => {
    const visible = this.filteredInvRows();
    return visible.length > 0 && visible.every((r) => r.selected);
  });

  readonly allVisibleCatSelected = computed(() => {
    const visible = this.filteredCatRows();
    return visible.length > 0 && visible.every((r) => r.selected);
  });

  readonly invalidSelectedInvCount = computed(() =>
    this.invRows().filter((r) => r.selected && (!r.salePrice || r.salePrice <= 0)).length
  );

  constructor() {
    effect(() => {
      const def = this.defaultCategoryId();
      if (def && !this.bulkCategoryId()) {
        this.bulkCategoryId.set(def);
      }
      if (def) {
        this.invRows.update((rows) =>
          rows.map((r) => (r.categoryId ? r : { ...r, categoryId: def }))
        );
      }
    });
  }

  ngOnInit(): void {
    this.direction.set(this.initialDirection());
    this.refresh();
  }

  setDirection(dir: SyncDirection): void {
    this.direction.set(dir);
    this.searchQuery.set('');
    this.lastResult.set(null);
    this.errorMsg.set(null);
  }

  toggleSort(field: SyncSortField): void {
    if (this.sortField() === field) {
      this.sortAsc.update((v) => !v);
    } else {
      this.sortField.set(field);
      this.sortAsc.set(true);
    }
  }

  getNatureLabel(nature: string): string {
    return getInventoryNatureLabel(nature as InventoryItemNature);
  }

  refresh(): void {
    this.loading.set(true);
    this.errorMsg.set(null);

    this.catalogService.getUnlinkedInventory().subscribe({
      next: (items) => {
        const defCat = this.defaultCategoryId();
        this.invRows.set(
          items.map((item) => ({
            ...item,
            selected: false,
            categoryId: defCat,
            salePrice: null,
          }))
        );
        this.loading.set(false);
      },
      error: () => {
        this.errorMsg.set('No se pudieron cargar los artículos pendientes de Inventario.');
        this.loading.set(false);
      },
    });

    this.catalogService.getUnlinkedCatalog().subscribe({
      next: (dishes) => {
        this.catRows.set(
          dishes.map((dish) => ({
            ...dish,
            selected: false,
            unit: 'UNIT',
            initialStock: 0,
            unitCost: 0,
          }))
        );
      },
      error: () => {
        this.errorMsg.set('No se pudieron cargar los productos físicos pendientes de Catálogo.');
      },
    });
  }

  toggleAllVisibleInv(checked: boolean): void {
    const visibleIds = new Set(this.filteredInvRows().map((r) => r.inventoryItemId));
    this.invRows.update((rows) =>
      rows.map((r) => (visibleIds.has(r.inventoryItemId) ? { ...r, selected: checked } : r))
    );
  }

  toggleAllVisibleCat(checked: boolean): void {
    const visibleIds = new Set(this.filteredCatRows().map((r) => r.dishId));
    this.catRows.update((rows) =>
      rows.map((r) => (visibleIds.has(r.dishId) ? { ...r, selected: checked } : r))
    );
  }

  toggleInvRow(id: string, checked: boolean): void {
    this.invRows.update((rows) =>
      rows.map((r) => (r.inventoryItemId === id ? { ...r, selected: checked } : r))
    );
  }

  toggleCatRow(id: string, checked: boolean): void {
    this.catRows.update((rows) =>
      rows.map((r) => (r.dishId === id ? { ...r, selected: checked } : r))
    );
  }

  applyBulkCategoryToSelected(): void {
    const catId = this.bulkCategoryId();
    if (!catId) return;
    this.invRows.update((rows) =>
      rows.map((r) => (r.selected ? { ...r, categoryId: catId } : r))
    );
  }

  submit(): void {
    this.lastResult.set(null);
    this.errorMsg.set(null);

    if (this.direction() === 'inventory-to-catalog') {
      const selected = this.invRows().filter((r) => r.selected);
      if (selected.length === 0) return;
      if (selected.some((r) => !r.salePrice || r.salePrice <= 0)) {
        this.errorMsg.set('Todos los artículos seleccionados requieren un precio de venta mayor a 0.');
        return;
      }

      this.submitting.set(true);
      this.catalogService
        .publishFromInventory({
          branchId: this.branchId(),
          items: selected.map((r) => ({
            inventoryItemId: r.inventoryItemId,
            categoryId: r.categoryId ?? this.defaultCategoryId(),
            salePrice: Number(r.salePrice),
          })),
        })
        .subscribe({
          next: (res) => {
            this.submitting.set(false);
            this.lastResult.set(res);
            this.completed.emit(res);
            this.refresh();
          },
          error: () => {
            this.submitting.set(false);
            this.errorMsg.set('No se pudo publicar la selección en Catálogo.');
          },
        });
      return;
    }

    const selected = this.catRows().filter((r) => r.selected);
    if (selected.length === 0) return;

    this.submitting.set(true);
    this.catalogService
      .linkToInventory({
        branchId: this.branchId(),
        items: selected.map((r) => ({
          dishId: r.dishId,
          unit: r.unit || 'UNIT',
          initialStock: Number(r.initialStock) || 0,
          unitCost: Number(r.unitCost) || 0,
        })),
      })
      .subscribe({
        next: (res) => {
          this.submitting.set(false);
          this.lastResult.set(res);
          this.completed.emit(res);
          this.refresh();
        },
        error: () => {
          this.submitting.set(false);
          this.errorMsg.set('No se pudo vincular la selección en Inventario.');
        },
      });
  }
}
