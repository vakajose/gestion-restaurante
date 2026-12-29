import { TestBed } from '@angular/core/testing';
import { APP_DATABASE } from './app-database.token';
import { LocalOrderRepository } from './local-order.repository';
import { LocalCatalogRepository } from './local-catalog.repository';
import { LocalShiftRepository } from './local-shift.repository';
import {
  RestaurantPosDb,
  type CachedCombo,
  type CachedShiftMenu,
} from '../db/app.database';
import {
  ActiveShiftEntity,
  CachedCategory,
  CachedProduct,
  PendingOrderEntity,
} from '../models/pos.models';
import { ComboDto, ShiftMenuDto } from '../models/catalog.models';

function createInMemoryMockDb(): RestaurantPosDb {
  const categories: (CachedCategory & { tenantId?: string; branchId?: string })[] = [];
  const products: (CachedProduct & { tenantId?: string; branchId?: string })[] = [];
  const combos: CachedCombo[] = [];
  const shiftMenus: CachedShiftMenu[] = [];
  const orders: PendingOrderEntity[] = [];
  const shifts: ActiveShiftEntity[] = [];
  let nextOrderId = 1;

  function createScopedTableMock<T extends { id: string }>(backing: T[]) {
    return {
      async bulkPut(items: T[]) {
        for (const item of items) {
          const idx = backing.findIndex((existing) => existing.id === item.id);
          if (idx >= 0) {
            backing[idx] = { ...item };
          } else {
            backing.push({ ...item });
          }
        }
      },
      async bulkDelete(ids: string[]) {
        for (let i = backing.length - 1; i >= 0; i--) {
          if (ids.includes(backing[i].id)) {
            backing.splice(i, 1);
          }
        }
      },
      where(field: string) {
        return {
          equals(val: unknown) {
            return {
              async toArray() {
                return backing.filter(
                  (row) => (row as unknown as Record<string, unknown>)[field] === val
                );
              },
            };
          },
        };
      },
      async toArray() {
        return [...backing];
      },
      async clear() {
        backing.length = 0;
      },
    };
  }

  const mockDb = {
    cachedCategories: createScopedTableMock(categories),
    cachedProducts: createScopedTableMock(products),
    cachedCombos: createScopedTableMock(combos),
    cachedShiftMenus: createScopedTableMock(shiftMenus),
    pendingOrders: {
      async add(item: PendingOrderEntity) {
        const entity = { ...item, localId: nextOrderId++ };
        orders.push(entity);
        return entity.localId;
      },
      async update(id: number, changes: Partial<PendingOrderEntity>) {
        const found = orders.find((o) => o.localId === id);
        if (found) {
          Object.assign(found, changes);
          return 1;
        }
        return 0;
      },
      where(field: string) {
        return {
          equals(val: unknown) {
            const filtered = orders.filter((o) => (o as unknown as Record<string, unknown>)[field] === val);
            return {
              async toArray() {
                return [...filtered];
              },
              async count() {
                return filtered.length;
              },
            };
          },
        };
      },
      async toArray() {
        return [...orders];
      },
      async clear() {
        orders.length = 0;
      },
    },
    activeShift: {
      async put(entity: ActiveShiftEntity) {
        shifts.length = 0;
        shifts.push(entity);
      },
      async toArray() {
        return [...shifts];
      },
      async clear() {
        shifts.length = 0;
      },
    },
  };

  return mockDb as unknown as RestaurantPosDb;
}

describe('Repositories (Data Access Layer for Dexie.js)', () => {
  let mockDb: RestaurantPosDb;
  let orderRepo: LocalOrderRepository;
  let catalogRepo: LocalCatalogRepository;
  let shiftRepo: LocalShiftRepository;

  beforeEach(() => {
    mockDb = createInMemoryMockDb();

    TestBed.configureTestingModule({
      providers: [
        LocalOrderRepository,
        LocalCatalogRepository,
        LocalShiftRepository,
        { provide: APP_DATABASE, useValue: mockDb },
      ],
    });

    orderRepo = TestBed.inject(LocalOrderRepository);
    catalogRepo = TestBed.inject(LocalCatalogRepository);
    shiftRepo = TestBed.inject(LocalShiftRepository);
  });

  describe('LocalOrderRepository', () => {
    it('debe agregar una orden local y retornar su ID autoincremental', async () => {
      const orderReq = {
        clientTransactionId: 'tx-100',
        syncStatus: 'PENDING' as const,
        createdAt: '2026-10-28T12:00:00Z',
        orderData: { branchId: 'b-1', paymentMethod: 'CASH', items: [] },
        ticketNumber: 'T-001',
        totalAmount: 50.0,
      };

      const localId = await orderRepo.addPendingOrder(orderReq);
      expect(localId).toBe(1);

      const pendingOrders = await orderRepo.getPendingOrders();
      expect(pendingOrders.length).toBe(1);
      expect(pendingOrders[0].clientTransactionId).toBe('tx-100');
      expect(pendingOrders[0].localId).toBe(1);
    });

    it('debe actualizar el estado de sincronización a SYNCED', async () => {
      const localId = await orderRepo.addPendingOrder({
        clientTransactionId: 'tx-200',
        syncStatus: 'PENDING',
        createdAt: '2026-10-28T12:00:00Z',
        orderData: { branchId: 'b-1', paymentMethod: 'CASH', items: [] },
        ticketNumber: 'T-002',
        totalAmount: 120.0,
      });

      const countBefore = await orderRepo.getPendingCount();
      expect(countBefore).toBe(1);

      await orderRepo.updateSyncStatus(localId, 'SYNCED');

      const countAfter = await orderRepo.getPendingCount();
      expect(countAfter).toBe(0);

      const allOrders = await orderRepo.getAll();
      expect(allOrders[0].syncStatus).toBe('SYNCED');
    });

    it('debe limpiar todas las órdenes pendientes', async () => {
      await orderRepo.addPendingOrder({
        clientTransactionId: 'tx-300',
        syncStatus: 'PENDING',
        createdAt: '2026-10-28T12:00:00Z',
        orderData: { branchId: 'b-1', paymentMethod: 'CASH', items: [] },
        ticketNumber: 'T-003',
        totalAmount: 75.0,
      });

      await orderRepo.clear();
      const allOrders = await orderRepo.getAll();
      expect(allOrders.length).toBe(0);
    });
  });

  describe('LocalCatalogRepository', () => {
    const mockCategories: CachedCategory[] = [
      { id: 'cat-1', name: 'Hamburguesas', icon: 'burger', sortOrder: 1 },
      { id: 'cat-2', name: 'Bebidas', icon: 'cup', sortOrder: 2 },
    ];

    const mockProducts: CachedProduct[] = [
      { id: 'p-1', code: 'HAMB-1', name: 'Clásica', salePrice: 35.0, isAvailable: true, categoryId: 'cat-1' },
      { id: 'p-2', code: 'BEB-1', name: 'Gaseosa', salePrice: 10.0, isAvailable: true, categoryId: 'cat-2' },
    ];

    it('debe sincronizar y recuperar categorías y productos', async () => {
      await catalogRepo.syncCatalog(mockCategories, mockProducts);

      const savedCategories = await catalogRepo.getCategories();
      const savedProducts = await catalogRepo.getProducts();

      expect(savedCategories.length).toBe(2);
      expect(savedProducts.length).toBe(2);
      expect(savedCategories[0].name).toBe('Hamburguesas');
      expect(savedProducts[0].code).toBe('HAMB-1');
    });

    it('debe limpiar el catálogo local', async () => {
      await catalogRepo.syncCatalog(mockCategories, mockProducts);
      await catalogRepo.clearAll();

      const savedCategories = await catalogRepo.getCategories();
      const savedProducts = await catalogRepo.getProducts();

      expect(savedCategories.length).toBe(0);
      expect(savedProducts.length).toBe(0);
    });

    it('debe definir version(7) en RestaurantPosDb conservando v1-v6 y agregando store inventoryDrafts', () => {
      const dbSchema = new RestaurantPosDb();
      expect(dbSchema.verno).toBe(7);
      const productIndexes = dbSchema.cachedProducts.schema.indexes.map((i) => i.name);
      expect(productIndexes).toEqual(expect.arrayContaining(['tenantId', 'branchId', 'categoryId', 'sortOrder']));
      const comboIndexes = dbSchema.cachedCombos.schema.indexes.map((i) => i.name);
      expect(dbSchema.cachedCombos.schema.primKey.name).toBe('id');
      expect(comboIndexes).toEqual(expect.arrayContaining(['tenantId', 'branchId', 'categoryId', 'sortOrder']));
      expect(dbSchema.inventoryDrafts).toBeDefined();

      const shiftMenuIndexes = dbSchema.cachedShiftMenus.schema.indexes.map((i) => i.name);
      expect(dbSchema.cachedShiftMenus.schema.primKey.name).toBe('id');
      expect(shiftMenuIndexes).toEqual(expect.arrayContaining(['tenantId', 'branchId', 'categoryId']));

      const pricingRuleIndexes = dbSchema.cachedPricingRules.schema.indexes.map((i) => i.name);
      expect(dbSchema.cachedPricingRules.schema.primKey.name).toBe('id');
      expect(pricingRuleIndexes).toEqual(expect.arrayContaining(['tenantId', 'branchId', 'ruleType', 'isActive']));

      const customerIndexes = dbSchema.cachedCustomers.schema.indexes.map((i) => i.name);
      expect(dbSchema.cachedCustomers.schema.primKey.name).toBe('id');
      expect(customerIndexes).toEqual(expect.arrayContaining(['tenantId', 'homeBranchId', 'documentNumber']));

      const attendanceIndexes = dbSchema.pendingAttendanceLogs.schema.indexes.map((i) => i.name);
      expect(dbSchema.pendingAttendanceLogs.schema.primKey.name).toBe('localId');
      expect(attendanceIndexes).toEqual(expect.arrayContaining(['clientEventId', 'tenantId', 'branchId', 'syncStatus']));
    });

    it('debe persistir Combos offline con bloques CATEGORY (categoryId, minSelections/maxSelections) y modifierGroups aislados por tenantId y branchId', async () => {
      const comboT1B1: ComboDto = {
        id: 'combo-t1-b1',
        tenantId: 'tenant-1',
        branchId: null,
        categoryId: 'cat-combos',
        code: 'CMB-01',
        name: 'Almuerzo Ejecutivo',
        basePrice: 45,
        isActive: true,
        items: [
          {
            id: 'slot-cat',
            name: 'Guarniciones',
            selectionMode: 'CHOICE',
            selectionSource: 'CATEGORY',
            categoryId: 'cat-sides',
            minSelections: 1,
            maxSelections: 2,
            isRequired: true,
            quantity: 1,
            sortOrder: 1,
            options: [],
          },
        ],
        modifierGroups: [
          {
            id: 'mg-1',
            name: 'Salsas',
            minSelectable: 0,
            maxSelectable: 2,
            isRequired: false,
            modifiers: [
              { id: 'mod-1', name: 'Llajua', additionalPrice: 0, sortOrder: 1 },
            ],
          },
        ],
      };

      const comboT2B1: ComboDto = {
        ...comboT1B1,
        id: 'combo-t2-b1',
        tenantId: 'tenant-2',
        code: 'CMB-T2',
        name: 'Combo Otro Tenant',
      };

      const comboT1B2: ComboDto = {
        ...comboT1B1,
        id: 'combo-t1-b2',
        tenantId: 'tenant-1',
        branchId: 'branch-2',
        code: 'CMB-B2',
        name: 'Combo Otra Sucursal',
      };

      await catalogRepo.saveCombos([comboT1B1], 'tenant-1', 'branch-1');
      await catalogRepo.saveCombos([comboT2B1], 'tenant-2', 'branch-1');
      await catalogRepo.saveCombos([comboT1B2], 'tenant-1', 'branch-2');

      const t1b1 = await catalogRepo.getCombos('tenant-1', 'branch-1');
      expect(t1b1.length).toBe(1);
      expect(t1b1[0].tenantId).toBe('tenant-1');
      expect(t1b1[0].branchId).toBe('branch-1');
      expect(t1b1[0].items[0].selectionSource).toBe('CATEGORY');
      expect(t1b1[0].items[0].categoryId).toBe('cat-sides');
      expect(t1b1[0].items[0].minSelections).toBe(1);
      expect(t1b1[0].items[0].maxSelections).toBe(2);
      expect(t1b1[0].modifierGroups?.[0].name).toBe('Salsas');

      const t2b1 = await catalogRepo.getCombos('tenant-2', 'branch-1');
      expect(t2b1.length).toBe(1);
      expect(t2b1[0].id).toBe('combo-t2-b1');

      const t1b2 = await catalogRepo.getCombos('tenant-1', 'branch-2');
      expect(t1b2.length).toBe(1);
      expect(t1b2[0].id).toBe('combo-t1-b2');

      // Otro scope sin combos debe devolver vacío sin fugas cruzadas
      const t2b2 = await catalogRepo.getCombos('tenant-2', 'branch-2');
      expect(t2b2).toEqual([]);
    });

    it('debe persistir y aislar ShiftMenu offline con overridePrice, cupos, decremento local y combos habilitados', async () => {
      const shiftMenuT1B1: ShiftMenuDto = {
        id: 'shift-menu-t1-b1',
        cashShiftId: 'shift-1',
        menuId: 'daily-menu-1',
        menuName: 'Menú Viernes',
        items: [
          {
            id: 'smi-1',
            dishId: 'dish-1',
            dishName: 'Silpancho',
            dishCode: 'PLA-1',
            courseType: 'MAIN',
            initialQuota: 10,
            currentQuota: 4,
            soldCount: 6,
            effectivePrice: 32,
            isSoldOut: false,
            version: 1,
            allowIndividualSale: true,
            isUnlimited: false,
            overridePrice: 32,
          } as ShiftMenuDto['items'][number] & { overridePrice?: number },
        ],
        combos: [
          {
            id: 'combo-day-1',
            categoryId: 'cat-1',
            code: 'DAY-1',
            name: 'Combo del Día',
            basePrice: 38,
            isActive: true,
            items: [],
            modifierGroups: [],
          },
        ],
      };

      const shiftMenuT2B1: ShiftMenuDto = {
        ...shiftMenuT1B1,
        id: 'shift-menu-t2-b1',
        menuName: 'Menú Tenant 2',
      };

      await catalogRepo.saveShiftMenu(shiftMenuT1B1, 'tenant-1', 'branch-1');
      await catalogRepo.saveShiftMenu(shiftMenuT2B1, 'tenant-2', 'branch-1');

      const readT1B1 = await catalogRepo.getShiftMenu('tenant-1', 'branch-1', 'shift-1');
      expect(readT1B1?.menuName).toBe('Menú Viernes');
      expect(readT1B1?.items[0].overridePrice).toBe(32);
      expect(readT1B1?.items[0].currentQuota).toBe(4);
      expect(readT1B1?.combos?.length).toBe(1);
      expect(readT1B1?.combos?.[0].name).toBe('Combo del Día');

      // Otro tenant/sucursal no accede ni al menú ni a combos de tenant-1/branch-1
      expect(await catalogRepo.getShiftMenu('tenant-1', 'branch-2')).toBeNull();
      expect((await catalogRepo.getShiftMenu('tenant-2', 'branch-1'))?.menuName).toBe('Menú Tenant 2');

      // Decrementar cupo offline
      const updated = await catalogRepo.decrementShiftMenuQuotas(
        [{ dishId: 'dish-1', quantity: 4 }],
        'tenant-1',
        'branch-1',
        'shift-1'
      );
      expect(updated?.items[0].currentQuota).toBe(0);
      expect(updated?.items[0].soldCount).toBe(10);
      expect(updated?.items[0].isSoldOut).toBe(true);
    });
  });

  describe('LocalShiftRepository', () => {
    it('debe guardar y recuperar el turno de caja activo', async () => {
      const activeShift: ActiveShiftEntity = {
        id: 'shift-100',
        branchId: 'branch-1',
        openedAt: '2026-10-28T08:00:00Z',
        status: 'OPEN',
        openedBy: 'cajero_demo',
      };

      await shiftRepo.saveActiveShift(activeShift);
      const retrieved = await shiftRepo.getActiveShift();

      expect(retrieved).toBeDefined();
      expect(retrieved?.id).toBe('shift-100');
      expect(retrieved?.status).toBe('OPEN');
    });

    it('debe limpiar el turno de caja activo al cerrar', async () => {
      await shiftRepo.saveActiveShift({
        id: 'shift-200',
        branchId: 'branch-1',
        openedAt: '2026-10-28T08:00:00Z',
        status: 'OPEN',
      });

      await shiftRepo.clearActiveShift();
      const retrieved = await shiftRepo.getActiveShift();

      expect(retrieved).toBeUndefined();
    });
  });
});
