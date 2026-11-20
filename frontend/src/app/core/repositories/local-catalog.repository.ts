import { Injectable, inject } from '@angular/core';
import type { Table } from 'dexie';
import { APP_DATABASE } from './app-database.token';
import { CachedCategory, CachedProduct } from '../models/pos.models';
import { ComboDto, ComboItemDto, ShiftMenuDto, ShiftMenuItemDto } from '../models/catalog.models';
import type {
  CachedCombo,
  CachedShiftMenu,
  CachedShiftMenuItem,
  ScopedCachedCategory,
  ScopedCachedProduct,
} from '../db/app.database';

export interface SyncCatalogOptions {
  tenantId?: string;
  branchId?: string;
  combos?: ComboDto[];
  shiftMenu?: ShiftMenuDto | null;
}

/**
 * Data Access Layer (DAL) para la caché offline del catálogo (categorías, productos,
 * combos y menús activos del turno) en Dexie.js con aislamiento estricto por tenant y sucursal.
 */
@Injectable({
  providedIn: 'root',
})
export class LocalCatalogRepository {
  private readonly db = inject(APP_DATABASE);

  /**
   * Reemplaza las categorías cacheadas localmente (opcionalmente aisladas por tenantId y branchId).
   */
  async saveCategories(
    categories: CachedCategory[],
    tenantId?: string,
    branchId?: string
  ): Promise<void> {
    const table = this.db?.cachedCategories;
    if (!table) {
      return;
    }

    await this.clearScopedTable(table, tenantId, branchId);
    if (categories.length === 0) {
      return;
    }

    const records: ScopedCachedCategory[] = categories.map((cat) => ({
      ...cat,
      ...(tenantId !== undefined ? { tenantId } : {}),
      ...(branchId !== undefined ? { branchId } : {}),
    }));
    await table.bulkPut(records);
  }

  /**
   * Obtiene las categorías cacheadas en IndexedDB, filtradas estrictamente por tenantId/branchId si se proveen.
   */
  async getCategories(tenantId?: string, branchId?: string): Promise<CachedCategory[]> {
    const table = this.db?.cachedCategories;
    if (!table) {
      return [];
    }
    return await this.queryScopedTable(table, tenantId, branchId);
  }

  /**
   * Limpia la caché local de categorías (total o por tenant/branch).
   */
  async clearCategories(tenantId?: string, branchId?: string): Promise<void> {
    await this.clearScopedTable(this.db?.cachedCategories, tenantId, branchId);
  }

  /**
   * Reemplaza los productos cacheados localmente (opcionalmente aislados por tenantId y branchId).
   */
  async saveProducts(
    products: CachedProduct[],
    tenantId?: string,
    branchId?: string
  ): Promise<void> {
    const table = this.db?.cachedProducts;
    if (!table) {
      return;
    }

    await this.clearScopedTable(table, tenantId, branchId);
    if (products.length === 0) {
      return;
    }

    const records: ScopedCachedProduct[] = products.map((prod) => ({
      ...prod,
      ...(tenantId !== undefined ? { tenantId } : {}),
      ...(branchId !== undefined ? { branchId } : {}),
    }));
    await table.bulkPut(records);
  }

  /**
   * Obtiene los productos cacheados en IndexedDB, filtrados estrictamente por tenantId/branchId si se proveen.
   */
  async getProducts(tenantId?: string, branchId?: string): Promise<CachedProduct[]> {
    const table = this.db?.cachedProducts;
    if (!table) {
      return [];
    }
    return await this.queryScopedTable(table, tenantId, branchId);
  }

  /**
   * Limpia la caché local de productos (total o por tenant/branch).
   */
  async clearProducts(tenantId?: string, branchId?: string): Promise<void> {
    await this.clearScopedTable(this.db?.cachedProducts, tenantId, branchId);
  }

  /**
   * Guarda offline los combos del tenant/sucursal preservando bloques CATEGORY
   * (categoryId, minSelections/maxSelections) y modifierGroups.
   */
  async saveCombos(combos: ComboDto[], tenantId?: string, branchId?: string): Promise<void> {
    const table = this.db?.cachedCombos;
    if (!table) {
      return;
    }

    await this.clearScopedTable(table, tenantId, branchId);
    if (combos.length === 0) {
      return;
    }

    const now = new Date().toISOString();
    const records: CachedCombo[] = combos.map((combo) =>
      this.toCachedCombo(combo, tenantId ?? combo.tenantId ?? '', branchId ?? combo.branchId ?? '', now)
    );
    await table.bulkPut(records);
  }

  /**
   * Obtiene combos cacheados offline filtrados estrictamente por tenantId y branchId.
   */
  async getCombos(tenantId?: string, branchId?: string): Promise<CachedCombo[]> {
    const table = this.db?.cachedCombos;
    if (!table) {
      return [];
    }
    return await this.queryScopedTable(table, tenantId, branchId);
  }

  /**
   * Limpia la caché local de combos (total o por tenant/branch).
   */
  async clearCombos(tenantId?: string, branchId?: string): Promise<void> {
    await this.clearScopedTable(this.db?.cachedCombos, tenantId, branchId);
  }

  /**
   * Guarda offline el menú activo del turno/jornada (incluyendo overridePrice, cupos y combos habilitados)
   * aislado por tenantId y branchId.
   */
  async saveShiftMenu(
    shiftMenu: ShiftMenuDto | null,
    tenantId?: string,
    branchId?: string
  ): Promise<void> {
    const table = this.db?.cachedShiftMenus;
    if (!table) {
      return;
    }

    const effectiveTenantId = tenantId ?? shiftMenu?.tenantId;
    const effectiveBranchId = branchId ?? shiftMenu?.branchId;
    await this.clearScopedTable(table, effectiveTenantId, effectiveBranchId);

    if (!shiftMenu) {
      return;
    }

    const scopedTenantId = effectiveTenantId ?? '';
    const scopedBranchId = effectiveBranchId ?? '';
    const now = new Date().toISOString();

    const record: CachedShiftMenu = {
      ...shiftMenu,
      id: shiftMenu.id || `${scopedTenantId}:${scopedBranchId}:active-shift-menu`,
      tenantId: scopedTenantId,
      branchId: scopedBranchId,
      categoryId: (shiftMenu as CachedShiftMenu).categoryId ?? null,
      items: (shiftMenu.items ?? []).map((item) => this.toCachedShiftMenuItem(item)),
      combos: (shiftMenu.combos ?? []).map((combo) =>
        this.toCachedCombo(combo, scopedTenantId, scopedBranchId, now)
      ),
      cachedAt: now,
    };
    await table.bulkPut([record]);
  }

  /**
   * Obtiene el menú activo del turno cacheado en IndexedDB, filtrado por tenantId, branchId
   * y opcionalmente cashShiftId.
   */
  async getShiftMenu(
    tenantId?: string,
    branchId?: string,
    cashShiftId?: string | null
  ): Promise<CachedShiftMenu | null> {
    const table = this.db?.cachedShiftMenus;
    if (!table) {
      return null;
    }

    const matches = await this.queryScopedTable(table, tenantId, branchId);
    if (matches.length === 0) {
      return null;
    }

    if (cashShiftId) {
      const exactShiftMatch = matches.find((m) => m.cashShiftId === cashShiftId);
      if (exactShiftMatch) {
        return exactShiftMatch;
      }
    }

    return matches[0];
  }

  /**
   * Limpia la caché local del menú activo del turno (total o por tenant/branch).
   */
  async clearShiftMenu(tenantId?: string, branchId?: string): Promise<void> {
    await this.clearScopedTable(this.db?.cachedShiftMenus, tenantId, branchId);
  }

  /**
   * Descuenta cupos en la caché offline del menú del turno al confirmar una venta offline.
   */
  async decrementShiftMenuQuotas(
    soldItems: { dishId?: string | null; quantity: number }[],
    tenantId?: string,
    branchId?: string,
    cashShiftId?: string | null
  ): Promise<CachedShiftMenu | null> {
    const table = this.db?.cachedShiftMenus;
    if (!table || soldItems.length === 0) {
      return null;
    }

    const activeMenu = await this.getShiftMenu(tenantId, branchId, cashShiftId);
    if (!activeMenu) {
      return null;
    }

    let changed = false;
    const qtyByDish = new Map<string, number>();
    for (const sold of soldItems) {
      if (sold.dishId && sold.quantity > 0) {
        qtyByDish.set(sold.dishId, (qtyByDish.get(sold.dishId) ?? 0) + sold.quantity);
      }
    }

    const updatedItems = activeMenu.items.map((item) => {
      const soldQty = qtyByDish.get(item.dishId);
      if (!soldQty) {
        return item;
      }
      changed = true;
      if (item.isUnlimited) {
        return {
          ...item,
          soldCount: (item.soldCount ?? 0) + soldQty,
        };
      }
      const nextQuota = Math.max(0, item.currentQuota - soldQty);
      return {
        ...item,
        currentQuota: nextQuota,
        soldCount: (item.soldCount ?? 0) + soldQty,
        isSoldOut: nextQuota <= 0,
      };
    });

    if (!changed) {
      return activeMenu;
    }

    const updatedMenu: CachedShiftMenu = {
      ...activeMenu,
      items: updatedItems,
      cachedAt: new Date().toISOString(),
    };
    await table.bulkPut([updatedMenu]);
    return updatedMenu;
  }

  /**
   * Sincroniza atómicamente todo el catálogo local (categorías, productos y opcionalmente combos/menú del turno).
   */
  async syncCatalog(
    categories: CachedCategory[],
    products: CachedProduct[],
    options?: SyncCatalogOptions
  ): Promise<void> {
    const tenantId = options?.tenantId;
    const branchId = options?.branchId;
    await this.saveCategories(categories, tenantId, branchId);
    await this.saveProducts(products, tenantId, branchId);
    if (options?.combos !== undefined) {
      await this.saveCombos(options.combos, tenantId, branchId);
    }
    if (options?.shiftMenu !== undefined) {
      await this.saveShiftMenu(options.shiftMenu, tenantId, branchId);
    }
  }

  /**
   * Limpia todas las tablas de catálogo local (o solo las correspondientes al tenant/sucursal indicados).
   */
  async clearAll(tenantId?: string, branchId?: string): Promise<void> {
    await this.clearCategories(tenantId, branchId);
    await this.clearProducts(tenantId, branchId);
    await this.clearCombos(tenantId, branchId);
    await this.clearShiftMenu(tenantId, branchId);
  }

  private toCachedCombo(
    combo: ComboDto,
    tenantId: string,
    branchId: string,
    cachedAt: string
  ): CachedCombo {
    return {
      ...combo,
      tenantId,
      branchId,
      sourceBranchId: (combo as CachedCombo).sourceBranchId ?? combo.branchId ?? null,
      items: (combo.items ?? []).map((slot: ComboItemDto) => ({
        ...slot,
        selectionSource: slot.selectionSource,
        categoryId: slot.categoryId ?? null,
        minSelections: slot.minSelections,
        maxSelections: slot.maxSelections,
        options: (slot.options ?? []).map((opt) => ({ ...opt })),
      })),
      modifierGroups: (combo.modifierGroups ?? []).map((group) => ({
        ...group,
        modifiers: (group.modifiers ?? []).map((mod) => ({ ...mod })),
      })),
      cachedAt,
    };
  }

  private toCachedShiftMenuItem(item: ShiftMenuItemDto): CachedShiftMenuItem {
    const rawOverride = (item as CachedShiftMenuItem).overridePrice;
    return {
      ...item,
      overridePrice: rawOverride !== undefined ? rawOverride : item.effectivePrice,
    };
  }

  private matchesScope(
    row: { tenantId?: string; branchId?: string },
    tenantId?: string,
    branchId?: string
  ): boolean {
    if (tenantId && row.tenantId !== tenantId) {
      return false;
    }
    if (branchId && row.branchId !== branchId) {
      return false;
    }
    return true;
  }

  private async queryScopedTable<T extends { tenantId?: string; branchId?: string }>(
    table: Table<T, string>,
    tenantId?: string,
    branchId?: string
  ): Promise<T[]> {
    let rows: T[];
    if (tenantId && typeof table.where === 'function') {
      rows = await table.where('tenantId').equals(tenantId).toArray();
    } else if (branchId && typeof table.where === 'function') {
      rows = await table.where('branchId').equals(branchId).toArray();
    } else {
      rows = await table.toArray();
    }

    if (!tenantId && !branchId) {
      return rows;
    }

    return rows.filter((row) => this.matchesScope(row, tenantId, branchId));
  }

  private async clearScopedTable<T extends { id: string; tenantId?: string; branchId?: string }>(
    table: Table<T, string> | undefined,
    tenantId?: string,
    branchId?: string
  ): Promise<void> {
    if (!table) {
      return;
    }

    if (!tenantId && !branchId) {
      await table.clear();
      return;
    }

    const all = await table.toArray();
    const toDelete = all.filter((row) => this.matchesScope(row, tenantId, branchId));
    if (toDelete.length === 0) {
      return;
    }

    const idsToDelete = toDelete
      .map((row) => row.id)
      .filter((id): id is string => Boolean(id));

    if (typeof table.bulkDelete === 'function' && idsToDelete.length === toDelete.length) {
      await table.bulkDelete(idsToDelete);
      return;
    }

    const remaining = all.filter((row) => !this.matchesScope(row, tenantId, branchId));
    await table.clear();
    if (remaining.length > 0) {
      await table.bulkPut(remaining);
    }
  }
}
