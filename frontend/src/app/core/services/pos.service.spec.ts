import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { of, throwError } from 'rxjs';
import { PosService } from './pos.service';
import { CatalogService } from './catalog.service';
import { AuthService } from './auth.service';
import {
  CachedCategory,
  CachedProduct,
  OrderDto,
  PendingOrderEntity,
  SyncOrdersResponse,
} from '../models/pos.models';
import { DishPriceDto, ComboDto, ShiftMenuDto } from '../models/catalog.models';
import {
  RestaurantPosDb,
  type CachedCombo,
  type CachedShiftMenu,
} from '../db/app.database';

function createScopedPosTableMock<T extends { id: string }>(initial: T[] = []) {
  const data: T[] = [...initial];
  return {
    data,
    async bulkPut(items: T[]) {
      for (const item of items) {
        const idx = data.findIndex((existing) => existing.id === item.id);
        if (idx >= 0) {
          data[idx] = { ...item };
        } else {
          data.push({ ...item });
        }
      }
    },
    async bulkDelete(ids: string[]) {
      for (let i = data.length - 1; i >= 0; i--) {
        if (ids.includes(data[i].id)) {
          data.splice(i, 1);
        }
      }
    },
    where(field: string) {
      return {
        equals(val: unknown) {
          return {
            async toArray() {
              return data.filter(
                (row) => (row as unknown as Record<string, unknown>)[field] === val
              );
            },
          };
        },
      };
    },
    async toArray() {
      return [...data];
    },
    async clear() {
      data.length = 0;
    },
  };
}

function createMockPosDb(): RestaurantPosDb {
  const mock = {
    cachedCategories: createScopedPosTableMock<CachedCategory & { tenantId?: string; branchId?: string }>(),
    cachedProducts: createScopedPosTableMock<CachedProduct & { tenantId?: string; branchId?: string }>(),
    cachedCombos: createScopedPosTableMock<CachedCombo>(),
    cachedShiftMenus: createScopedPosTableMock<CachedShiftMenu>(),
    pendingOrders: {
      data: [] as PendingOrderEntity[],
      nextId: 1,
      async add(item: PendingOrderEntity) {
        const entity = { ...item, localId: this.nextId++ };
        this.data.push(entity);
        return entity.localId;
      },
      async update(id: number, changes: Partial<PendingOrderEntity>) {
        const found = this.data.find((d: PendingOrderEntity) => d.localId === id);
        if (found) {
          Object.assign(found, changes);
          return 1;
        }
        return 0;
      },
      where(field: string) {
        const data = this.data;
        return {
          equals(val: unknown) {
            const filtered = data.filter((d: PendingOrderEntity) => (d as unknown as Record<string, unknown>)[field] === val);
            return {
              async toArray() {
                return [...filtered];
              },
              async count() {
                return filtered.length;
              },
              async modify(changes: Partial<PendingOrderEntity>) {
                for (const item of filtered) {
                  Object.assign(item, changes);
                }
                return filtered.length;
              },
            };
          },
        };
      },
      async count() {
        return this.data.length;
      },
      async toArray() {
        return [...this.data];
      },
      async delete(id: number) {
        const idx = this.data.findIndex((d: PendingOrderEntity) => d.localId === id);
        if (idx >= 0) {
          this.data.splice(idx, 1);
        }
      },
    },
  };

  return mock as unknown as RestaurantPosDb;
}

describe('PosService', () => {
  let service: PosService;
  let httpTesting: HttpTestingController;
  let catalogServiceSpy: {
    getCategories: ReturnType<typeof vi.fn>;
    getDishes: ReturnType<typeof vi.fn>;
    getCombos: ReturnType<typeof vi.fn>;
    getShiftMenu: ReturnType<typeof vi.fn>;
    getCurrentServiceSession: ReturnType<typeof vi.fn>;
  };
  let authServiceSpy: { currentUser: ReturnType<typeof vi.fn> };


  const mockDishes: DishPriceDto[] = [
    {
      dishId: 'dish-1',
      code: 'HAMB-01',
      name: 'Hamburguesa Doble',
      categoryId: 'cat-1',
      categoryName: 'Hamburguesas',
      basePrice: 35.0,
      effectivePrice: 35.0,
      hasOverride: false,
      isAvailable: true,
    },
    {
      dishId: 'dish-2',
      code: 'BEB-01',
      name: 'Gaseosa 500ml',
      categoryId: 'cat-2',
      categoryName: 'Bebidas',
      basePrice: 10.0,
      effectivePrice: 12.0,
      hasOverride: true,
      isAvailable: true,
    },
  ];

  beforeEach(() => {
    catalogServiceSpy = {
      getCategories: vi.fn().mockReturnValue(
        of([
          { id: 'cat-1', name: 'Hamburguesas', icon: '🍔', sortOrder: 1 },
          { id: 'cat-2', name: 'Bebidas', icon: '🥤', sortOrder: 2 },
        ])
      ),
      getDishes: vi.fn().mockReturnValue(of(mockDishes)),
      getCombos: vi.fn().mockReturnValue(of([])),
      getShiftMenu: vi.fn().mockReturnValue(of(null)),
      getCurrentServiceSession: vi.fn().mockReturnValue(of(null)),
    };

    authServiceSpy = {
      currentUser: vi.fn().mockReturnValue({
        id: 'user-1',
        username: 'cajero',
        branchId: 'branch-uuid-100',
        tenantId: 'tenant-uuid-1',
        role: 'CASHIER',
      }),
    };

    TestBed.configureTestingModule({
      providers: [
        PosService,
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: CatalogService, useValue: catalogServiceSpy },
        { provide: AuthService, useValue: authServiceSpy },
      ],
    });

    service = TestBed.inject(PosService);
    httpTesting = TestBed.inject(HttpTestingController);
    service.db = createMockPosDb();
  });

  afterEach(() => {
    httpTesting.verify();
  });

  it('debe inicializarse correctamente con estados por defecto', () => {
    expect(service).toBeTruthy();
    expect(service.cartItems()).toEqual([]);
    expect(service.totalAmount()).toBe(0);
    expect(service.totalItemsCount()).toBe(0);
    expect(service.pendingCount()).toBe(0);
    expect(service.isSyncing()).toBe(false);
  });

  describe('Gestión del Carrito de Venta', () => {
    it('debe agregar un plato nuevo al carrito y calcular subtotales y totales reactivos', () => {
      service.addToCart(mockDishes[0], 2);

      const items = service.cartItems();
      expect(items.length).toBe(1);
      expect(items[0].dishId).toBe('dish-1');
      expect(items[0].name).toBe('Hamburguesa Doble');
      expect(items[0].quantity).toBe(2);
      expect(items[0].unitPrice).toBe(35.0);
      expect(items[0].subtotal).toBe(70.0);

      expect(service.totalAmount()).toBe(70.0);
      expect(service.totalItemsCount()).toBe(2);
    });

    it('debe incrementar la cantidad si se vuelve a agregar el mismo plato', () => {
      service.addToCart(mockDishes[0], 1);
      service.addToCart(mockDishes[0], 2);

      const items = service.cartItems();
      expect(items.length).toBe(1);
      expect(items[0].quantity).toBe(3);
      expect(items[0].subtotal).toBe(105.0);
      expect(service.totalAmount()).toBe(105.0);
      expect(service.totalItemsCount()).toBe(3);
    });

    it('debe permitir agregar múltiples ítems distintos', () => {
      service.addToCart(mockDishes[0], 1);
      service.addToCart(mockDishes[1], 3);

      expect(service.cartItems().length).toBe(2);
      expect(service.totalItemsCount()).toBe(4);
      expect(service.totalAmount()).toBe(71.0); // 35 + (3 * 12) = 71
    });

    it('debe modificar la cantidad de un ítem con updateQuantity(+1 / -1)', () => {
      service.addToCart(mockDishes[0], 2);
      service.updateQuantity('dish-1', 1);

      expect(service.cartItems()[0].quantity).toBe(3);
      expect(service.totalAmount()).toBe(105.0);

      service.updateQuantity('dish-1', -1);
      expect(service.cartItems()[0].quantity).toBe(2);
      expect(service.totalAmount()).toBe(70.0);
    });

    it('debe remover el ítem si la cantidad se reduce a 0 o menor', () => {
      service.addToCart(mockDishes[0], 1);
      service.updateQuantity('dish-1', -1);

      expect(service.cartItems().length).toBe(0);
      expect(service.totalAmount()).toBe(0);
      expect(service.totalItemsCount()).toBe(0);
    });

    it('debe remover un ítem directamente con removeFromCart', () => {
      service.addToCart(mockDishes[0], 1);
      service.addToCart(mockDishes[1], 1);

      service.removeFromCart('dish-1');

      expect(service.cartItems().length).toBe(1);
      expect(service.cartItems()[0].dishId).toBe('dish-2');
      expect(service.totalAmount()).toBe(12.0);
    });

    it('debe vaciar todos los ítems con clearCart', () => {
      service.addToCart(mockDishes[0], 2);
      service.addToCart(mockDishes[1], 2);
      service.clearCart();

      expect(service.cartItems()).toEqual([]);
      expect(service.totalAmount()).toBe(0);
      expect(service.totalItemsCount()).toBe(0);
    });

    it('debe mantener ítems iguales con distintas notas o modificadores como líneas separadas en el carrito (TASK-502)', () => {
      service.addToCart(mockDishes[0], 1, 'Término medio');
      service.addToCart(mockDishes[0], 1, 'Bien cocido');

      expect(service.cartItems().length).toBe(2);
      expect(service.cartItems()[0].notes).toBe('Término medio');
      expect(service.cartItems()[1].notes).toBe('Bien cocido');
      expect(service.totalItemsCount()).toBe(2);
    });

    it('debe agrupar ítems idénticos con las mismas notas y modificadores', () => {
      service.addToCart(mockDishes[0], 1, 'Salsa aparte');
      service.addToCart(mockDishes[0], 2, 'Salsa aparte');

      expect(service.cartItems().length).toBe(1);
      expect(service.cartItems()[0].quantity).toBe(3);
      expect(service.cartItems()[0].subtotal).toBe(105.0);
    });

    it('debe mantener líneas separadas cuando un ítem tiene modificadores y otro no', () => {
      service.addToCart(mockDishes[0], 1);
      service.addToCart(mockDishes[0], 1, undefined, [
        { modifierId: 'm-1', modifierName: 'Extra Queso', additionalPrice: 5.0 },
      ]);

      expect(service.cartItems().length).toBe(2);
      expect(service.cartItems()[0].unitPrice).toBe(35.0);
      expect(service.cartItems()[1].unitPrice).toBe(40.0);
      expect(service.totalAmount()).toBe(75.0);
    });

    it('debe actualizar cantidad y remover por índice de línea cuando hay ítems duplicados', () => {
      service.addToCart(mockDishes[0], 1, 'Nota 1');
      service.addToCart(mockDishes[0], 1, 'Nota 2');

      service.updateQuantity('dish-1', 1, 0);
      expect(service.cartItems()[0].quantity).toBe(2);
      expect(service.cartItems()[1].quantity).toBe(1);

      service.removeFromCart('dish-1', 0);
      expect(service.cartItems().length).toBe(1);
      expect(service.cartItems()[0].notes).toBe('Nota 2');
    });
  });

  describe('Carga de Catálogo y Persistencia Local Dexie.js', () => {
    it('debe cargar catálogo desde CatalogService y almacenarlo en Dexie cuando está online', async () => {
      service.isOnline.set(true);

      const result = await service.loadCatalog('branch-uuid-100');

      expect(result.categories.length).toBe(2);
      expect(result.products.length).toBe(2);
      expect(service.categories().length).toBe(2);
      expect(service.products().length).toBe(2);

      const inDbCats = await service.db.cachedCategories.toArray();
      const inDbProds = await service.db.cachedProducts.toArray();
      expect(inDbCats.length).toBe(2);
      expect(inDbProds.length).toBe(2);
    });

    it('debe recurrir a Dexie local si la petición HTTP falla', async () => {
      await service.db.cachedCategories.bulkPut([
        {
          id: 'cat-offline',
          name: 'Comida Rápida',
          sortOrder: 1,
          tenantId: 'tenant-uuid-1',
          branchId: 'branch-uuid-100',
        },
      ]);
      await service.db.cachedProducts.bulkPut([
        {
          id: 'dish-offline',
          categoryId: 'cat-offline',
          code: 'OFF-01',
          name: 'Plato Offline',
          salePrice: 25.0,
          isAvailable: true,
          tenantId: 'tenant-uuid-1',
          branchId: 'branch-uuid-100',
        },
      ]);

      (catalogServiceSpy.getCategories as ReturnType<typeof vi.fn>).mockReturnValue(
        throwError(() => new Error('Error de red'))
      );

      service.isOnline.set(true);
      const result = await service.loadCatalog('branch-uuid-100');

      expect(result.categories.length).toBe(1);
      expect(result.categories[0].name).toBe('Comida Rápida');
      expect(result.products.length).toBe(1);
      expect(result.products[0].name).toBe('Plato Offline');
    });
  });

  describe('Flujo de Cobro (Checkout) y Sincronización Idempotente', () => {
    it('debe lanzar error al hacer checkout con carrito vacío', async () => {
      await expect(service.checkout('CASH')).rejects.toThrow('El carrito de venta está vacío');
    });

    it('debe cobrar orden online exitosamente, enviando X-Client-Transaction-Id y marcando como SYNCED en Dexie', async () => {
      service.isOnline.set(true);
      service.addToCart(mockDishes[0], 2);

      const checkoutPromise = service.checkout('CASH', 'Para mesa 4');
      await new Promise((r) => setTimeout(r, 0));

      const req = httpTesting.expectOne('/api/v1/pos/orders');

      expect(req.request.method).toBe('POST');
      expect(req.request.headers.has('X-Client-Transaction-Id')).toBe(true);
      expect(req.request.body.paymentMethod).toBe('CASH');
      expect(req.request.body.items.length).toBe(1);

      const mockResponse: OrderDto = {
        id: 'order-uuid-999',
        tenantId: 'tenant-uuid-1',
        branchId: 'branch-uuid-100',
        cashShiftId: null,
        ticketNumber: 'TKT-20261001-0001',
        orderStatus: 'PAID',
        paymentMethod: 'CASH',
        totalAmount: 70.0,
        clientTransactionId: req.request.body.clientTransactionId,
        notes: 'Para mesa 4',
        createdAt: '2026-10-01T00:00:00Z',
        items: [
          {
            dishId: 'dish-1',
            dishName: 'Hamburguesa Doble',
            quantity: 2,
            unitPrice: 35.0,
            subtotal: 70.0,
          },
        ],
      };

      req.flush(mockResponse, { status: 201, statusText: 'Created' });

      const finalOrder = await checkoutPromise;
      expect(finalOrder.ticketNumber).toBe('TKT-20261001-0001');
      expect(service.cartItems()).toEqual([]);

      const pendingInDb = await service.db.pendingOrders.where('syncStatus').equals('PENDING').count();
      expect(pendingInDb).toBe(0);
      expect(service.pendingCount()).toBe(0);
    });

    it('debe guardar orden en Dexie como PENDING y emitir ticket local si está en modo offline', async () => {
      service.isOnline.set(false);
      service.addToCart(mockDishes[0], 1);

      const localOrder = await service.checkout('CARD', 'Cobro offline');

      expect(localOrder.ticketNumber).toMatch(/^LOCAL-/);
      expect(localOrder.paymentMethod).toBe('CARD');
      expect(localOrder.totalAmount).toBe(35.0);
      expect(service.cartItems()).toEqual([]);

      const pendingInDb = await service.db.pendingOrders.where('syncStatus').equals('PENDING').toArray();
      expect(pendingInDb.length).toBe(1);
      expect(pendingInDb[0].syncStatus).toBe('PENDING');
      expect(service.pendingCount()).toBe(1);
    });

    it('debe guardar orden en Dexie con notas y modificadores en LocalOrderItem al cobrar offline (TASK-501 / TASK-502)', async () => {
      service.isOnline.set(false);
      service.addToCart(mockDishes[0], 2, 'Poco cocido, sin sal', [
        {
          modifierId: 'mod-1',
          modifierName: 'Extra Queso',
          additionalPrice: 5.0,
          inventoryItemId: 'inv-1',
          quantityConsumed: 0.05,
        },
      ]);

      const localOrder = await service.checkout('CASH', 'Para mesa 8');

      expect(localOrder.ticketNumber).toMatch(/^LOCAL-/);
      expect(localOrder.totalAmount).toBe(80.0); // (35 + 5) * 2 = 80
      expect(localOrder.items.length).toBe(1);
      expect(localOrder.items[0].notes).toBe('Poco cocido, sin sal');
      expect(localOrder.items[0].modifiers?.length).toBe(1);
      expect(localOrder.items[0].modifiers?.[0].modifierName).toBe('Extra Queso');

      const pendingInDb = await service.db.pendingOrders.where('syncStatus').equals('PENDING').toArray();
      expect(pendingInDb.length).toBe(1);
      const pendingItem = pendingInDb[0].orderData.items[0];
      expect(pendingItem.notes).toBe('Poco cocido, sin sal');
      expect(pendingItem.unitPrice).toBe(35.0); // Base price sent to backend
      expect(pendingItem.selectedModifiers?.length).toBe(1);
      expect(pendingItem.selectedModifiers?.[0].modifierId).toBe('mod-1');
    });

    it('debe persistir orden con modalidad DELIVERY y costo de envío al hacer checkout (TASK-505)', async () => {
      service.isOnline.set(false);
      service.addToCart(mockDishes[0], 2); // 2 * 35.0 = 70.0

      const localOrder = await service.checkout(
        'CASH',
        'Llamar al llegar',
        'branch-uuid-100',
        'shift-uuid-1',
        'DELIVERY',
        'Juan Pérez',
        '+591 71234567',
        'Av. Ballivián 1234, Calacoto',
        15.5,
        'Timbre casa verde'
      );

      expect(localOrder.orderType).toBe('DELIVERY');
      expect(localOrder.customerName).toBe('Juan Pérez');
      expect(localOrder.customerPhone).toBe('+591 71234567');
      expect(localOrder.deliveryAddress).toBe('Av. Ballivián 1234, Calacoto');
      expect(localOrder.deliveryFee).toBe(15.5);
      expect(localOrder.deliveryNotes).toBe('Timbre casa verde');
      expect(localOrder.totalAmount).toBe(85.5); // 70.0 + 15.5

      const pendingInDb = await service.db.pendingOrders.where('syncStatus').equals('PENDING').toArray();
      expect(pendingInDb.length).toBe(1);
      const data = pendingInDb[0].orderData;
      expect(data.orderType).toBe('DELIVERY');
      expect(data.deliveryFee).toBe(15.5);
      expect(data.deliveryAddress).toBe('Av. Ballivián 1234, Calacoto');
      expect(data.customerPhone).toBe('+591 71234567');
      expect(pendingInDb[0].totalAmount).toBe(85.5);
    });

    it('debe persistir orden con modalidad SCHEDULED_PICKUP al hacer checkout (TASK-505)', async () => {
      service.isOnline.set(false);
      service.addToCart(mockDishes[0], 1);

      const localOrder = await service.checkout(
        'QR',
        undefined,
        'branch-uuid-100',
        null,
        'SCHEDULED_PICKUP',
        'María Gomez',
        '+591 77654321',
        undefined,
        0,
        'Recoge 13:30'
      );

      expect(localOrder.orderType).toBe('SCHEDULED_PICKUP');
      expect(localOrder.customerName).toBe('María Gomez');
      expect(localOrder.deliveryNotes).toBe('Recoge 13:30');
      expect(localOrder.totalAmount).toBe(35.0);
    });

    it('debe reconciliar órdenes pendientes con syncPendingOrders()', async () => {
      service.isOnline.set(true);

      await service.db.pendingOrders.add({
        clientTransactionId: 'tx-offline-1',
        syncStatus: 'PENDING',
        createdAt: '2026-10-01T00:00:00Z',
        orderData: {
          clientTransactionId: 'tx-offline-1',
          branchId: 'branch-uuid-100',
          cashShiftId: null,
          paymentMethod: 'CASH',
          items: [{ dishId: 'dish-1', quantity: 1, unitPrice: 35.0 }],
        },
      });

      await service.refreshPendingCount();
      expect(service.pendingCount()).toBe(1);

      const syncPromise = service.syncPendingOrders();
      await new Promise((r) => setTimeout(r, 0));

      const req = httpTesting.expectOne('/api/v1/pos/orders/sync');
      expect(req.request.method).toBe('POST');
      expect(req.request.body.orders.length).toBe(1);

      const syncResponse: SyncOrdersResponse = {
        totalReceived: 1,
        totalProcessed: 1,
        syncedOrders: [
          {
            id: 'synced-order-1',
            branchId: 'branch-uuid-100',
            ticketNumber: 'TKT-SYNCED-01',
            orderStatus: 'PAID',
            paymentMethod: 'CASH',
            totalAmount: 35.0,
            clientTransactionId: 'tx-offline-1',
            createdAt: '2026-10-01T00:00:00Z',
            items: [],
          },
        ],
      };

      req.flush(syncResponse);

      const result = await syncPromise;
      expect(result?.totalProcessed).toBe(1);

      const remainingPending = await service.db.pendingOrders.where('syncStatus').equals('PENDING').count();
      expect(remainingPending).toBe(0);
      expect(service.pendingCount()).toBe(0);
    });

    it('debe agregar un combo al carrito correctamente con addComboToCart()', () => {
      const mockCombo = {
        id: 'combo-123',
        categoryId: 'cat-1',
        code: 'COMBO-BURGER',
        name: 'Combo Hamburguesa Clásica',
        basePrice: 55.0,
        isActive: true,
        items: [
          {
            id: 'item-1',
            name: 'Hamburguesa',
            selectionMode: 'FIXED',
            isRequired: true,
            defaultDishId: 'dish-1',
            quantity: 1,
            sortOrder: 1,
            options: [],
          },
          {
            id: 'item-2',
            name: 'Papas',
            selectionMode: 'FIXED',
            isRequired: true,
            defaultDishId: 'dish-2',
            quantity: 1,
            sortOrder: 2,
            options: [],
          },
        ],
      };

      service.addComboToCart(mockCombo, 2, ['dish-1', 'dish-2']);

      expect(service.cartItems().length).toBe(1);
      const item = service.cartItems()[0];
      expect(item.name).toBe('Combo Hamburguesa Clásica');
      expect(item.quantity).toBe(2);
      expect(item.unitPrice).toBe(55.0);
      expect(item.subtotal).toBe(110.0);
      expect(item.comboId).toBe('combo-123');
      expect(item.isCombo).toBe(true);
      expect(item.componentDishIds).toEqual(['dish-1', 'dish-2']);
      expect(service.totalAmount()).toBe(110.0);
    });

    it('debe agrupar la cantidad del combo si ya existe en el carrito', () => {
      const mockCombo = {
        id: 'combo-123',
        categoryId: 'cat-1',
        code: 'COMBO-BURGER',
        name: 'Combo Hamburguesa Clásica',
        basePrice: 55.0,
        isActive: true,
        items: [],
      };

      service.addComboToCart(mockCombo, 1);
      service.addComboToCart(mockCombo, 2);

      expect(service.cartItems().length).toBe(1);
      expect(service.cartItems()[0].quantity).toBe(3);
      expect(service.cartItems()[0].subtotal).toBe(165.0);
    });

    it('debe calcular descuentos de promociones automáticas y reflejarlos en totalAmount', () => {
      service.addToCart({
        id: 'dish-1',
        code: 'D-01',
        name: 'Plato Test',
        salePrice: 50.0,
        categoryId: 'cat-1',
        isAvailable: true,
      }, 2); // Subtotal = 100.00

      expect(service.rawSubtotal()).toBe(100.0);
      expect(service.discountAmount()).toBe(0);
      expect(service.totalAmount()).toBe(100.0);

      // Simular promoción automática del 20%
      service.activePromotions.set([
        {
          id: 'promo-1',
          name: 'Happy Hour 20%',
          discountType: 'PERCENTAGE',
          discountValue: 20,
          scope: 'GLOBAL',
          applicationMode: 'AUTOMATIC',
          isActive: true,
        },
      ]);

      expect(service.discountAmount()).toBe(20.0);
      expect(service.totalAmount()).toBe(80.0);
    });

    it('debe respetar minOrderAmount en promociones', () => {
      service.addToCart({
        id: 'dish-1',
        code: 'D-01',
        name: 'Plato Test',
        salePrice: 20.0,
        categoryId: 'cat-1',
        isAvailable: true,
      }, 1); // Subtotal = 20.00

      // Promoción con pedido mínimo de 50 Bs
      service.activePromotions.set([
        {
          id: 'promo-min',
          name: 'Descuento Min 50',
          discountType: 'FIXED_AMOUNT',
          discountValue: 10,
          scope: 'GLOBAL',
          applicationMode: 'AUTOMATIC',
          minOrderAmount: 50,
          isActive: true,
        },
      ]);

      // No alcanza el mínimo -> 0 descuento
      expect(service.discountAmount()).toBe(0);
      expect(service.totalAmount()).toBe(20.0);

      // Aumentar cantidad para superar el mínimo (20 * 3 = 60 Bs)
      service.updateQuantity('dish-1', 2);
      expect(service.rawSubtotal()).toBe(60.0);
      expect(service.discountAmount()).toBe(10.0);
      expect(service.totalAmount()).toBe(50.0);
    });

    it('debe cargar promociones activas desde el backend con loadActivePromotions()', async () => {
      const mockPromos = [
        {
          id: 'promo-hh',
          name: 'Happy Hour',
          discountType: 'PERCENTAGE' as const,
          discountValue: 15,
          scope: 'GLOBAL' as const,
          applicationMode: 'AUTOMATIC' as const,
          isActive: true,
        },
      ];

      const promise = service.loadActivePromotions('branch-1');
      const req = httpTesting.expectOne('/api/v1/pos/promotions/active?branchId=branch-1');
      expect(req.request.method).toBe('GET');
      req.flush(mockPromos);

      const result = await promise;
      expect(result).toEqual(mockPromos);
      expect(service.activePromotions()).toEqual(mockPromos);
    });
  });

  describe('Caché Offline Dexie v3 para Combos y Menú del Turno (TASK-711)', () => {
    it('debe sincronizar combos con bloques CATEGORY y modifierGroups en Dexie v3 y recuperar offline aislados por tenant/branch', async () => {
      const sampleCombo: ComboDto = {
        id: 'combo-offline-1',
        tenantId: 'tenant-uuid-1',
        branchId: null,
        categoryId: 'cat-1',
        code: 'CMB-OFF-1',
        name: 'Combo Familiar',
        basePrice: 80,
        isActive: true,
        items: [
          {
            id: 'slot-cat-1',
            name: 'Bebidas',
            selectionMode: 'CHOICE',
            selectionSource: 'CATEGORY',
            categoryId: 'cat-2',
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
            name: 'Extras',
            minSelectable: 0,
            maxSelectable: 1,
            isRequired: false,
            modifiers: [{ id: 'm-1', name: 'Tocino', additionalPrice: 6, sortOrder: 1 }],
          },
        ],
      };

      // Pre-poblar registro de otro tenant para verificar no contaminación
      await service.localCatalogRepo.saveCombos(
        [{ ...sampleCombo, id: 'combo-other-tenant', name: 'Ajeno' }],
        'tenant-otro',
        'branch-uuid-100'
      );

      catalogServiceSpy.getCombos.mockReturnValue(of([sampleCombo]));
      service.isOnline.set(true);
      await service.loadCombos('branch-uuid-100');

      // Cambiar a offline y recargar
      service.combos.set([]);
      service.isOnline.set(false);
      const offlineCombos = await service.loadCombos('branch-uuid-100');

      expect(offlineCombos.length).toBe(1);
      expect(offlineCombos[0].id).toBe('combo-offline-1');
      expect(offlineCombos[0].items[0].selectionSource).toBe('CATEGORY');
      expect(offlineCombos[0].items[0].categoryId).toBe('cat-2');
      expect(offlineCombos[0].items[0].minSelections).toBe(1);
      expect(offlineCombos[0].items[0].maxSelections).toBe(2);
      expect(offlineCombos[0].modifierGroups?.[0].modifiers[0].name).toBe('Tocino');

      // Verificar que combos de otra sucursal/tenant sigan aislados
      const emptyForOtherBranch = await service.localCatalogRepo.getCombos('tenant-uuid-1', 'branch-otro');
      expect(emptyForOtherBranch).toEqual([]);
    });

    it('debe cachear ShiftMenu en Dexie v3 (overridePrice, cupos, combos habilitados), recuperarlo offline y descontar cupo al cobrar', async () => {
      const mockMenu: ShiftMenuDto = {
        id: 'sm-1',
        cashShiftId: 'shift-1',
        menuId: 'dm-1',
        menuName: 'Menú Especial Turno',
        items: [
          {
            id: 'smi-1',
            dishId: 'dish-1',
            dishName: 'Hamburguesa Doble',
            dishCode: 'HAMB-01',
            courseType: 'MAIN',
            initialQuota: 5,
            currentQuota: 3,
            soldCount: 2,
            effectivePrice: 29.0,
            isSoldOut: false,
            version: 1,
            allowIndividualSale: true,
            isUnlimited: false,
            overridePrice: 29.0,
          } as ShiftMenuDto['items'][number] & { overridePrice?: number },
        ],
        combos: [
          {
            id: 'combo-shift-1',
            categoryId: 'cat-1',
            code: 'CSH-1',
            name: 'Combo Turno',
            basePrice: 50,
            isActive: true,
            items: [],
          },
        ],
      };

      catalogServiceSpy.getShiftMenu.mockReturnValue(of(mockMenu));
      service.isOnline.set(true);
      await service.loadShiftMenu('shift-1', 'branch-uuid-100');

      // Fallo de red / modo offline recupera menú cacheado del turno
      service.activeShiftMenu.set(null);
      service.isOnline.set(false);
      const offlineMenu = await service.loadShiftMenu('shift-1', 'branch-uuid-100');

      expect(offlineMenu?.menuName).toBe('Menú Especial Turno');
      expect((offlineMenu?.items[0] as { overridePrice?: number }).overridePrice).toBe(29.0);
      expect(offlineMenu?.items[0].currentQuota).toBe(3);
      expect(offlineMenu?.combos?.length).toBe(1);

      // Cobrar 3 unidades offline agota el cupo en caché Dexie y en signal activeShiftMenu
      service.addToCart(mockDishes[0], 3);
      await service.checkout('CASH', 'Offline test', 'branch-uuid-100', 'shift-1');

      const cachedAfterCheckout = await service.localCatalogRepo.getShiftMenu(
        'tenant-uuid-1',
        'branch-uuid-100',
        'shift-1'
      );
      expect(cachedAfterCheckout?.items[0].currentQuota).toBe(0);
      expect(cachedAfterCheckout?.items[0].isSoldOut).toBe(true);
      expect(service.activeShiftMenu()?.items[0].currentQuota).toBe(0);
    });
  });

  describe('TASK-714 & TASK-715: Motor de Precios Condicionales y Descuentos Granulares en POS Service', () => {
    it('debe clasificar regla autoApply=true en autoAppliedRules y descontar de totalAmount', () => {
      service.clearCart();
      service.pricingRules.set([
        {
          id: 'rule-subtotal-auto',
          name: '10% por consumo mayor a Bs 50',
          ruleType: 'ORDER_SUBTOTAL_THRESHOLD',
          conditionsJson: JSON.stringify({ minSubtotal: 50 }),
          discountType: 'PERCENTAGE',
          discountValue: 10,
          targetScope: 'ORDER',
          autoApply: true,
          isActive: true,
        },
      ]);

      service.addToCart(mockDishes[0], 2); // 2 x 35 = 70 Bs (cumple >= 50)

      expect(service.autoAppliedRules().length).toBe(1);
      expect(service.autoAppliedRules()[0].ruleName).toBe('10% por consumo mayor a Bs 50');
      expect(service.orderDiscountAmount()).toBe(7); // 10% de 70
      expect(service.totalAmount()).toBe(63); // 70 - 7
    });

    it('debe clasificar regla autoApply=false en pendingRulesToConfirm y aplicarla tras confirmación', () => {
      service.clearCart();
      const ruleManual = {
        id: 'rule-subtotal-manual',
        name: 'Descuento 5 Bs en pedidos de más de 30 Bs',
        ruleType: 'ORDER_SUBTOTAL_THRESHOLD',
        conditionsJson: JSON.stringify({ minSubtotal: 30 }),
        discountType: 'FIXED',
        discountValue: 5,
        targetScope: 'ORDER',
        autoApply: false,
        isActive: true,
      };
      service.pricingRules.set([ruleManual]);

      service.addToCart(mockDishes[0], 1); // 1 x 35 = 35 Bs (cumple >= 30)

      expect(service.pendingRulesToConfirm().length).toBe(1);
      expect(service.pendingRulesToConfirm()[0].ruleId).toBe('rule-subtotal-manual');
      expect(service.orderDiscountAmount()).toBe(0); // Todavía no se aplica

      // El cajero confirma
      service.applyConditionalRule(service.pendingRulesToConfirm()[0]);

      expect(service.pendingRulesToConfirm().length).toBe(0);
      expect(service.orderDiscountAmount()).toBe(5);
      expect(service.totalAmount()).toBe(30); // 35 - 5

      // Si omite
      service.dismissConditionalRule('rule-subtotal-manual');
      expect(service.pendingRulesToConfirm().length).toBe(0);
      expect(service.orderDiscountAmount()).toBe(0);
    });

    it('debe aplicar descuento granular por ítem (PERCENTAGE y FIXED)', () => {
      service.clearCart();
      service.addToCart(mockDishes[0], 2); // 2 x 35 = 70

      // Descuento porcentual 10% en el ítem 0
      service.setItemDiscount(0, 'PERCENTAGE', 10);
      expect(service.itemDiscountsTotal()).toBe(7);
      expect(service.subtotalAfterItemDiscounts()).toBe(63);

      // Descuento fijo 15 Bs en el ítem 0
      service.setItemDiscount(0, 'FIXED', 15);
      expect(service.itemDiscountsTotal()).toBe(15);
      expect(service.subtotalAfterItemDiscounts()).toBe(55);
    });

    it('debe permitir sobreescritura libre de precio unitario y detectarlo con hasAnyPriceOverridden', () => {
      service.clearCart();
      service.addToCart(mockDishes[0], 1); // Precio original 35
      expect(service.hasAnyPriceOverridden()).toBe(false);

      service.overrideItemPrice(0, 28);
      expect(service.cartItems()[0].unitPrice).toBe(28);
      expect(service.cartItems()[0].priceOverridden).toBe(true);
      expect(service.hasAnyPriceOverridden()).toBe(true);
      expect(service.totalAmount()).toBe(28);

      // Restaurar precio original
      service.overrideItemPrice(0, null);
      expect(service.cartItems()[0].unitPrice).toBe(35);
      expect(service.cartItems()[0].priceOverridden).toBe(false);
      expect(service.hasAnyPriceOverridden()).toBe(false);
    });

    it('debe aplicar descuento a la orden y cuadrar el total al centavo', () => {
      service.clearCart();
      service.addToCart(mockDishes[0], 2); // 70 Bs

      service.setOrderDiscount('PERCENTAGE', 10); // 10% de 70 = 7
      expect(service.orderDiscountAmount()).toBe(7);
      expect(service.totalAmount()).toBe(63);

      service.setOrderDiscount('FIXED', 20); // 20 Bs
      expect(service.orderDiscountAmount()).toBe(20);
      expect(service.totalAmount()).toBe(50);
    });
  });

  describe('Pago Mixto Offline y Online (TASK-1002)', () => {
    it('envía paymentMethod MIXED y payments[] al backend y los persiste intactos en Dexie offline', async () => {
      service.clearCart();
      service.addToCart(mockDishes[0], 2); // 2 x 35 = 70
      vi.spyOn(service, 'isOnline').mockReturnValue(false);

      const splitPayments = [
        { paymentMethod: 'QR' as const, amount: 40 },
        { paymentMethod: 'CASH' as const, amount: 30 },
      ];

      const localOrder = await service.checkout(
        'MIXED',
        'Pago mixto offline',
        'branch-1',
        'shift-1',
        'DINE_IN',
        undefined,
        undefined,
        undefined,
        0,
        undefined,
        null,
        splitPayments
      );

      expect(localOrder.paymentMethod).toBe('MIXED');
      expect(localOrder.payments).toEqual(splitPayments);

      const pending = await service.db.pendingOrders.where('syncStatus').equals('PENDING').toArray();
      expect(pending.length).toBe(1);
      expect(pending[0].orderData.paymentMethod).toBe('MIXED');
      expect(pending[0].orderData.payments).toEqual(splitPayments);
    });
  });

  describe('Manejo estricto de errores HTTP vs Offline en checkout (BUG-1009/BUG-1010)', () => {
    it('rechaza HTTP 500 del servidor sin dejar orden fantasma en Dexie y preserva el carrito', async () => {
      service.isOnline.set(true);
      service.clearCart();
      service.addToCart(mockDishes[0], 1);

      const checkoutPromise = service.checkout('MIXED', 'Pago mixto rechazado', 'branch-1', 'shift-1');
      await new Promise((r) => setTimeout(r, 0));

      const req = httpTesting.expectOne('/api/v1/pos/orders');
      req.flush(
        { message: 'Error de integridad en servidor' },
        { status: 500, statusText: 'Internal Server Error' }
      );

      await expect(checkoutPromise).rejects.toBeTruthy();
      expect(service.cartItems().length).toBe(1);
      expect(service.pendingCount()).toBe(0);
      const pending = await service.db.pendingOrders.where('syncStatus').equals('PENDING').toArray();
      expect(pending.length).toBe(0);
    });

    it('cae a cola offline PENDING y limpia carrito solo ante fallo real de conectividad (status 0)', async () => {
      service.isOnline.set(true);
      service.clearCart();
      service.addToCart(mockDishes[0], 1);

      const checkoutPromise = service.checkout('CASH', 'Corte de red al cobrar');
      await new Promise((r) => setTimeout(r, 0));

      const req = httpTesting.expectOne('/api/v1/pos/orders');
      req.error(new ProgressEvent('error'), { status: 0, statusText: 'Unknown Error' });

      const result = await checkoutPromise;
      expect(result.ticketNumber).toMatch(/^LOCAL-/);
      expect(service.cartItems().length).toBe(0);
      expect(service.pendingCount()).toBe(1);
    });
  });

  describe('Validación estricta de cupos parametrizados en la misma venta (BUG-1013)', () => {
    it('impide agregar o incrementar por encima del cupo parametrizado y bloquea checkout offline excedido', async () => {
      service.clearCart();
      service.activeShiftMenu.set({
        id: 'sm-quota-1',
        cashShiftId: 'shift-1',
        menuId: 'dm-1',
        menuName: 'Menú con Cupo',
        items: [
          {
            id: 'smi-q1',
            dishId: 'dish-1',
            dishName: 'Hamburguesa Doble',
            dishCode: 'HAMB-01',
            courseType: 'MAIN',
            initialQuota: 5,
            currentQuota: 2,
            soldCount: 3,
            effectivePrice: 35,
            isSoldOut: false,
            version: 1,
            allowIndividualSale: true,
            isUnlimited: false,
          },
        ],
        combos: [],
      });

      expect(service.addToCart(mockDishes[0], 1)).toBe(true);
      expect(service.addToCart(mockDishes[0], 1)).toBe(true);
      // 3ra unidad supera cupo = 2
      expect(service.addToCart(mockDishes[0], 1)).toBe(false);
      expect(service.cartItems()[0].quantity).toBe(2);

      // Incrementar desde carrito tampoco puede superar cupo = 2
      expect(service.updateQuantity('dish-1', 1, 0)).toBe(false);
      expect(service.cartItems()[0].quantity).toBe(2);

      // Decrementar sí está permitido
      expect(service.updateQuantity('dish-1', -1, 0)).toBe(true);
      expect(service.cartItems()[0].quantity).toBe(1);

      // Si se fuerza una cantidad excedida manualmente en señal, checkout offline debe rechazar sin guardar orden
      service.cartItems.set([
        {
          dishId: 'dish-1',
          code: 'HAMB-01',
          name: 'Hamburguesa Doble',
          unitPrice: 35,
          quantity: 3,
          subtotal: 105,
        },
      ]);
      service.isOnline.set(false);
      await expect(service.checkout('CASH', 'Excedido', 'branch-1', 'shift-1')).rejects.toThrow(/Cupo/i);
      const pending = await service.db.pendingOrders.toArray();
      expect(pending.length).toBe(0);
    });
  });
});
