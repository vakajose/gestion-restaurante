import Dexie, { type Table, type DexieOptions } from 'dexie';
import {
  ActiveShiftEntity,
  CachedCategory,
  CachedProduct,
  PendingOrderEntity,
  PricingRuleDto,
} from '../models/pos.models';
import { ComboDto, ShiftMenuDto, ShiftMenuItemDto } from '../models/catalog.models';
import { CachedCustomerEntity, PendingAttendanceEntity } from '../models/gym.models';

export interface ScopedCachedCategory extends CachedCategory {
  tenantId?: string;
  branchId?: string;
}

export interface ScopedCachedProduct extends CachedProduct {
  tenantId?: string;
  branchId?: string;
}

export interface CachedCombo extends ComboDto {
  tenantId: string;
  branchId: string;
  sourceBranchId?: string | null;
  cachedAt?: string;
}

export interface CachedShiftMenuItem extends ShiftMenuItemDto {
  overridePrice?: number | null;
}

export interface CachedShiftMenu extends Omit<ShiftMenuDto, 'tenantId' | 'branchId' | 'items'> {
  tenantId: string;
  branchId: string;
  categoryId?: string | null;
  menuMode?: string;
  serviceDate?: string | null;
  items: CachedShiftMenuItem[];
  cachedAt?: string;
}

export interface CachedPricingRule extends PricingRuleDto {
  tenantId?: string;
  branchId?: string | null;
}

export type InventoryDraftType = 'BULK_ONBOARDING' | 'PURCHASE_RECEIPT' | 'PHYSICAL_COUNT';

export interface LocalInventoryDraftEntity {
  id: string;
  tenantId: string;
  branchId: string;
  draftType: InventoryDraftType;
  payloadJson: string;
  rowCount: number;
  updatedAt: string;
}

export class RestaurantPosDb extends Dexie {
  cachedCategories!: Table<ScopedCachedCategory, string>;
  cachedProducts!: Table<ScopedCachedProduct, string>;
  cachedCombos!: Table<CachedCombo, string>;
  cachedShiftMenus!: Table<CachedShiftMenu, string>;
  cachedPricingRules!: Table<CachedPricingRule, string>;
  pendingOrders!: Table<PendingOrderEntity, number>;
  activeShift!: Table<ActiveShiftEntity, string>;
  cachedCustomers!: Table<CachedCustomerEntity, string>;
  pendingAttendanceLogs!: Table<PendingAttendanceEntity, number>;
  inventoryDrafts!: Table<LocalInventoryDraftEntity, string>;

  constructor(options?: DexieOptions) {
    super('RestaurantPosDb', options);
    this.version(1).stores({
      cachedCategories: 'id, name, sortOrder',
      cachedProducts: 'id, categoryId, code, name, salePrice, isAvailable',
      pendingOrders: '++localId, clientTransactionId, syncStatus, createdAt, orderData',
      activeShift: 'id, branchId, openedAt, status',
    });
    this.version(2).stores({
      pendingOrders: '++localId, clientTransactionId, tenantId, branchId, syncStatus, createdAt, orderData',
    }).upgrade(async (tx) => {
      // Purgar de forma autónoma órdenes locales huérfanas sin tenantId de sesiones previas
      const table = tx.table('pendingOrders');
      const keysToDelete = await table.filter((o: PendingOrderEntity) => !o.tenantId).primaryKeys();
      if (keysToDelete.length > 0) {
        await table.bulkDelete(keysToDelete);
      }
    });
    this.version(3).stores({
      cachedCategories: 'id, tenantId, branchId, name, sortOrder',
      cachedProducts: 'id, tenantId, branchId, categoryId, code, name, salePrice, isAvailable',
      cachedCombos: 'id, tenantId, branchId, categoryId, code, name, isActive',
      cachedShiftMenus: 'id, tenantId, branchId, categoryId, cashShiftId, menuId, serviceSessionId',
    });
    this.version(4).stores({
      cachedPricingRules: 'id, tenantId, branchId, ruleType, isActive',
    });
    this.version(5).stores({
      cachedCustomers: 'id, tenantId, homeBranchId, documentNumber, fullName, status',
      pendingAttendanceLogs: '++localId, clientEventId, tenantId, branchId, syncStatus, checkedInAt',
    });

    this.version(6).stores({
      cachedProducts: 'id, tenantId, branchId, categoryId, code, name, salePrice, isAvailable, sortOrder',
      cachedCombos: 'id, tenantId, branchId, categoryId, code, name, isActive, sortOrder',
    });

    this.version(7).stores({
      inventoryDrafts: 'id, tenantId, branchId, draftType, updatedAt',
    });
  }
}

export const appDb = new RestaurantPosDb();
