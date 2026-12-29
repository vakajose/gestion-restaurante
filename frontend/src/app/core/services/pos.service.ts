import { Injectable, inject, signal, computed, PLATFORM_ID } from '@angular/core';
import { isPlatformBrowser } from '@angular/common';
import { HttpClient, HttpHeaders, HttpParams } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { RestaurantPosDb } from '../db/app.database';
import { LocalOrderRepository } from '../repositories/local-order.repository';
import { LocalCatalogRepository } from '../repositories/local-catalog.repository';
import { LifecycleAction, LifecycleImpactDto } from '../models/lifecycle.models';
import { LocalShiftRepository } from '../repositories/local-shift.repository';
import {
  CartItem,
  CreateOrderRequest,
  OrderDto,
  OrderPaymentDto,
  PaymentMethod,
  PendingOrderEntity,
  SyncOrdersRequest,
  SyncOrdersResponse,
  CachedCategory,
  CachedProduct,
  PromotionDto,
  CreatePromotionRequest,
  SelectedModifierRequest,
  OrderItemSelectionRequest,
  CancelOrderRequest,
  OrderType,
  PricingRuleDto,
  CreatePricingRuleRequest,
  UpdatePricingRuleRequest,
  ApplicableRuleDto,
} from '../models/pos.models';
import { CatalogService } from './catalog.service';
import { AuthService } from './auth.service';
import { DishPriceDto, ComboDto, ShiftMenuDto } from '../models/catalog.models';
import { Observable } from 'rxjs';
import {
  buildComboDishDemand,
  computeCartDishDemand,
  computeLineDishDemand,
  validateCartTotalQuotas,
  validateDishQuotaAddition,
} from './pos-quota.utils';

function areModifiersIdentical(
  a?: SelectedModifierRequest[],
  b?: SelectedModifierRequest[]
): boolean {
  const listA = a || [];
  const listB = b || [];
  if (listA.length !== listB.length) return false;
  if (listA.length === 0 && listB.length === 0) return true;
  const idsA = listA.map((m) => m.modifierId).sort();
  const idsB = listB.map((m) => m.modifierId).sort();
  return idsA.every((id, idx) => id === idsB[idx]);
}

@Injectable({
  providedIn: 'root',
})
export class PosService {
  private readonly http = inject(HttpClient);
  private readonly catalogService = inject(CatalogService);
  private readonly authService = inject(AuthService);
  private readonly platformId = inject(PLATFORM_ID);
  readonly localOrderRepo = inject(LocalOrderRepository);
  readonly localCatalogRepo = inject(LocalCatalogRepository);
  readonly localShiftRepo = inject(LocalShiftRepository);

  /**
   * Getter/setter para compatibilidad con suites de pruebas unitarias existentes.
   */
  get db(): RestaurantPosDb {
    return (this.localOrderRepo as unknown as { db: RestaurantPosDb }).db;
  }
  set db(mock: RestaurantPosDb) {
    (this.localOrderRepo as unknown as { db: RestaurantPosDb }).db = mock;
    (this.localCatalogRepo as unknown as { db: RestaurantPosDb }).db = mock;
    if (this.localShiftRepo as unknown as { db: RestaurantPosDb }) {
      (this.localShiftRepo as unknown as { db: RestaurantPosDb }).db = mock;
    }
  }

  // Estados Reactivos con Signals
  readonly isOnline = signal<boolean>(
    typeof navigator !== 'undefined' ? navigator.onLine : true
  );
  readonly pendingCount = signal<number>(0);
  readonly pendingOrders = signal<PendingOrderEntity[]>([]);
  readonly cartItems = signal<CartItem[]>([]);
  readonly isSyncing = signal<boolean>(false);
  readonly isLoading = signal<boolean>(false);
  readonly categories = signal<CachedCategory[]>([]);
  readonly products = signal<CachedProduct[]>([]);
  readonly combos = signal<ComboDto[]>([]);
  readonly activeShiftMenu = signal<ShiftMenuDto | null>(null);
  readonly activePromotions = signal<PromotionDto[]>([]);
  readonly selectedPromotion = signal<PromotionDto | null>(null);

  // PB-073 / PB-074: Reglas de Precios Condicionales, Descuentos Granulares y Precio Libre
  readonly pricingRules = signal<PricingRuleDto[]>([]);
  readonly applicablePricingRules = signal<ApplicableRuleDto[]>([]);
  readonly orderDiscountType = signal<'NONE' | 'FIXED' | 'PERCENTAGE'>('NONE');
  readonly orderDiscountValue = signal<number>(0);
  readonly catalogBaseCosts = signal<Record<string, number>>({});
  readonly dismissedRuleIds = signal<Set<string>>(new Set());
  readonly appliedRuleIds = signal<Set<string>>(new Set());

  // Reglas automáticas aplicadas en este momento
  readonly autoAppliedRules = computed(() =>
    this.applicablePricingRules().filter((r) => r.autoApply)
  );

  // Reglas opcionales pendientes de confirmación (no omitidas y no aplicadas)
  readonly pendingRulesToConfirm = computed(() => {
    const dismissed = this.dismissedRuleIds();
    const applied = this.appliedRuleIds();
    return this.applicablePricingRules().filter(
      (r) => !r.autoApply && !dismissed.has(r.ruleId) && !applied.has(r.ruleId)
    );
  });

  private resolveScope(branchId?: string | null): { tenantId?: string; branchId?: string } {
    const user = this.authService.currentUser();
    return {
      tenantId: user?.tenantId || undefined,
      branchId: branchId || user?.branchId || undefined,
    };
  }

  // Promoción efectiva: la seleccionada manualmente o la primera automática activa
  readonly effectivePromotion = computed<PromotionDto | null>(() => {
    const selected = this.selectedPromotion();
    if (selected) return selected;
    const autos = this.activePromotions().filter((p) => p.applicationMode === 'AUTOMATIC');
    return autos.length > 0 ? autos[0] : null;
  });

  // Subtotal bruto sin descuentos
  readonly rawSubtotal = computed(() =>
    Number(this.cartItems().reduce((sum, item) => sum + item.subtotal, 0).toFixed(2))
  );

  // Descuento total acumulado en ítems
  readonly itemDiscountsTotal = computed(() =>
    Number(
      this.cartItems()
        .reduce((sum, item) => sum + (item.discountAmount || 0), 0)
        .toFixed(2)
    )
  );

  // Subtotal tras descuentos en ítems
  readonly subtotalAfterItemDiscounts = computed(() =>
    Number(Math.max(0, this.rawSubtotal() - this.itemDiscountsTotal()).toFixed(2))
  );

  // Descuento global a nivel de orden (en Bs)
  readonly orderDiscountAmount = computed(() => {
    const base = this.subtotalAfterItemDiscounts();
    const type = this.orderDiscountType();
    const val = this.orderDiscountValue();
    if (base <= 0 || val <= 0) return 0;
    if (type === 'PERCENTAGE') {
      return Number((base * (val / 100)).toFixed(2));
    } else if (type === 'FIXED') {
      return Number(Math.min(val, base).toFixed(2));
    }
    return 0;
  });

  // Descuento calculado según la promoción vigente tradicional
  readonly promoDiscountAmount = computed(() => {
    const promo = this.effectivePromotion();
    const base = Math.max(0, this.subtotalAfterItemDiscounts() - this.orderDiscountAmount());
    const items = this.cartItems();
    if (!promo || items.length === 0 || base <= 0) return 0;
    if (promo.minOrderAmount && this.rawSubtotal() < promo.minOrderAmount) return 0;

    if (promo.scope === 'GLOBAL') {
      if (promo.discountType === 'PERCENTAGE') {
        return Number((base * (promo.discountValue / 100)).toFixed(2));
      } else if (promo.discountType === 'FIXED_AMOUNT') {
        return Math.min(promo.discountValue, base);
      }
    } else if (promo.scope === 'DISH') {
      let dishDiscount = 0;
      for (const item of items) {
        if (item.dishId === promo.targetDishId) {
          const itemBase = Math.max(0, item.subtotal - (item.discountAmount || 0));
          if (promo.discountType === 'PERCENTAGE') {
            dishDiscount += Number((itemBase * (promo.discountValue / 100)).toFixed(2));
          } else if (promo.discountType === 'FIXED_AMOUNT') {
            dishDiscount += Math.min(promo.discountValue, itemBase);
          }
        }
      }
      return Number(Math.min(dishDiscount, base).toFixed(2));
    }
    return 0;
  });

  // Total acumulado de descuentos para compatibilidad
  readonly discountAmount = computed(() =>
    Number((this.itemDiscountsTotal() + this.orderDiscountAmount() + this.promoDiscountAmount()).toFixed(2))
  );

  // Total neto a cobrar descontando descuentos de ítem, orden y promociones
  readonly totalAmount = computed(() => {
    const total = this.rawSubtotal() - this.discountAmount();
    return Number(Math.max(0, total).toFixed(2));
  });

  readonly totalItemsCount = computed(() =>
    this.cartItems().reduce((sum, item) => sum + item.quantity, 0)
  );

  constructor() {
    this.initNetworkListeners();
  }

  private initNetworkListeners(): void {
    if (isPlatformBrowser(this.platformId) && typeof window !== 'undefined') {
      window.addEventListener('online', () => {
        this.isOnline.set(true);
        this.syncPendingOrders().catch(() => {
          // Fallo silencioso en reconexión automática; el usuario puede reintentar manualmente
        });
      });

      window.addEventListener('offline', () => {
        this.isOnline.set(false);
      });
    }
  }

  /**
   * Carga el catálogo de categorías y platos (y combos si el endpoint está disponible) desde el backend
   * y los guarda en Dexie aislados por tenantId/branchId. Si la red falla o está offline, recupera desde Dexie.js.
   */
  async loadCatalog(branchId?: string): Promise<{ categories: CachedCategory[]; products: CachedProduct[] }> {
    this.isLoading.set(true);
    const { tenantId, branchId: effectiveBranchId } = this.resolveScope(branchId);

    if (this.isOnline()) {
      try {
        const combosPromise =
          typeof this.catalogService.getCombos === 'function'
            ? firstValueFrom(this.catalogService.getCombos(effectiveBranchId)).catch(() => undefined)
            : Promise.resolve(undefined);

        const [cats, dishes, remoteCombos] = await Promise.all([
          firstValueFrom(this.catalogService.getCategories()),
          firstValueFrom(this.catalogService.getDishes(effectiveBranchId)),
          combosPromise,
        ]);

        const cachedCats: CachedCategory[] = (cats || []).map((c) => ({
          id: c.id,
          name: c.name,
          icon: c.icon,
          sortOrder: c.sortOrder ?? 0,
        }));

        const cachedProds: CachedProduct[] = (dishes || []).map((d) => ({
          id: d.dishId,
          categoryId: d.categoryId,
          code: d.code,
          name: d.name,
          description: d.description,
          salePrice: d.effectivePrice ?? d.basePrice,
          isAvailable: d.isAvailable,
          categoryName: d.categoryName,
          modifierGroups: d.modifierGroups,
          imageUrl: d.imageUrl,
          itemType: d.itemType ?? 'PHYSICAL_PRODUCT',
          sortOrder: d.sortOrder ?? 100,
        }));

        try {
          await this.localCatalogRepo.syncCatalog(cachedCats, cachedProds, {
            tenantId,
            branchId: effectiveBranchId,
            ...(remoteCombos !== undefined ? { combos: remoteCombos || [] } : {}),
          });
        } catch {
          // Si el storage no está disponible, continuar con los datos en memoria
        }

        this.categories.set(cachedCats);
        this.products.set(cachedProds);
        if (remoteCombos !== undefined) {
          this.combos.set(remoteCombos || []);
        }
        await this.refreshPendingCount();
        this.isLoading.set(false);
        return { categories: cachedCats, products: cachedProds };
      } catch {
        // Fallback a Dexie si la petición de red falló
      }
    }

    // Modo Offline o fallo de red: cargar desde Dexie
    const localData = await this.loadCatalogFromDexie(effectiveBranchId);
    await this.refreshPendingCount();
    this.isLoading.set(false);
    return localData;
  }

  /**
   * Lee categorías, productos y combos almacenados en Dexie.js aislados por tenantId y branchId.
   */
  async loadCatalogFromDexie(
    branchId?: string
  ): Promise<{ categories: CachedCategory[]; products: CachedProduct[] }> {
    const { tenantId, branchId: effectiveBranchId } = this.resolveScope(branchId);
    try {
      const [cats, prods, cachedCombos] = await Promise.all([
        this.localCatalogRepo.getCategories(tenantId, effectiveBranchId),
        this.localCatalogRepo.getProducts(tenantId, effectiveBranchId),
        this.localCatalogRepo.getCombos(tenantId, effectiveBranchId).catch(() => []),
      ]);
      cats.sort((a, b) => a.sortOrder - b.sortOrder);

      this.categories.set(cats);
      this.products.set(prods);
      if (cachedCombos.length > 0) {
        this.combos.set(cachedCombos);
      }
      return { categories: cats, products: prods };
    } catch {
      this.categories.set([]);
      this.products.set([]);
      return { categories: [], products: [] };
    }
  }

  /**
   * Carga los combos desde backend y los persiste en Dexie v3 (incluyendo bloques CATEGORY y modifierGroups).
   * En modo offline o fallo de red, recupera los combos cacheados en Dexie para el tenant y sucursal activos.
   */
  async loadCombos(branchId?: string): Promise<ComboDto[]> {
    const { tenantId, branchId: effectiveBranchId } = this.resolveScope(branchId);

    if (this.isOnline() && typeof this.catalogService.getCombos === 'function') {
      try {
        const remoteCombos = (await firstValueFrom(this.catalogService.getCombos(effectiveBranchId))) || [];
        try {
          await this.localCatalogRepo.saveCombos(remoteCombos, tenantId, effectiveBranchId);
        } catch {
          // Storage opcional
        }
        this.combos.set(remoteCombos);
        return remoteCombos;
      } catch {
        // Fallback offline a Dexie
      }
    }

    return await this.loadCombosFromDexie(effectiveBranchId);
  }

  /**
   * Lee los combos cacheados en Dexie.js para el tenantId y branchId activos.
   */
  async loadCombosFromDexie(branchId?: string): Promise<ComboDto[]> {
    const { tenantId, branchId: effectiveBranchId } = this.resolveScope(branchId);
    try {
      const cached = await this.localCatalogRepo.getCombos(tenantId, effectiveBranchId);
      this.combos.set(cached);
      return cached;
    } catch {
      this.combos.set([]);
      return [];
    }
  }

  /**
   * Carga el menú activo del turno desde backend y lo persiste offline en Dexie v3
   * (overridePrice, cupos y combos habilitados). En offline o fallo de red recupera desde Dexie.
   */
  async loadShiftMenu(shiftId?: string | null, branchId?: string): Promise<ShiftMenuDto | null> {
    const { tenantId, branchId: effectiveBranchId } = this.resolveScope(branchId);

    if (this.isOnline()) {
      try {
        let menu: ShiftMenuDto | null = null;
        if (shiftId && typeof this.catalogService.getShiftMenu === 'function') {
          menu = await firstValueFrom(this.catalogService.getShiftMenu(shiftId, true));
        } else if (typeof this.catalogService.getCurrentServiceSession === 'function') {
          const session = await firstValueFrom(
            this.catalogService.getCurrentServiceSession(effectiveBranchId || null, true)
          );
          menu = session?.shiftMenu ?? null;
        }

        try {
          await this.localCatalogRepo.saveShiftMenu(menu, tenantId, effectiveBranchId);
        } catch {
          // Storage opcional
        }

        this.activeShiftMenu.set(menu);
        return menu;
      } catch (err: unknown) {
        const status = (err as { status?: number })?.status;
        if (status === 404) {
          try {
            await this.localCatalogRepo.clearShiftMenu(tenantId, effectiveBranchId);
          } catch {
            // Storage opcional
          }
          this.activeShiftMenu.set(null);
          return null;
        }
        // Error de red / timeout / 5xx: recuperar desde Dexie
      }
    }

    return await this.loadShiftMenuFromDexie(effectiveBranchId, shiftId);
  }

  /**
   * Lee el menú activo del turno desde Dexie.js aislado por tenantId y branchId.
   */
  async loadShiftMenuFromDexie(
    branchId?: string,
    cashShiftId?: string | null
  ): Promise<ShiftMenuDto | null> {
    const { tenantId, branchId: effectiveBranchId } = this.resolveScope(branchId);
    try {
      const cached = await this.localCatalogRepo.getShiftMenu(tenantId, effectiveBranchId, cashShiftId);
      this.activeShiftMenu.set(cached);
      return cached;
    } catch {
      this.activeShiftMenu.set(null);
      return null;
    }
  }

  /**
   * Agrega un plato o producto al carrito reactivo con soporte opcional para modificadores/extras.
   * Valida contra cupo parametrizado cuando aplica y retorna false si se supera el límite.
   */
  addToCart(
    dish: DishPriceDto | CachedProduct,
    quantity = 1,
    notes?: string,
    selectedModifiers?: SelectedModifierRequest[]
  ): boolean {
    const dishId = 'dishId' in dish ? dish.dishId : dish.id;
    const quotaCheck = validateDishQuotaAddition(
      this.cartItems(),
      new Map([[dishId, quantity]]),
      this.activeShiftMenu(),
      this.products()
    );
    if (!quotaCheck.ok) {
      return false;
    }

    const baseUnitPrice = 'effectivePrice' in dish ? dish.effectivePrice : dish.salePrice;
    const extraPrice = (selectedModifiers || []).reduce((sum, m) => sum + (m.additionalPrice ?? m.unitPrice ?? 0), 0);
    const unitPrice = Number((baseUnitPrice + extraPrice).toFixed(2));
    const normalizedNotes = notes?.trim() || undefined;
    const cleanModifiers = selectedModifiers && selectedModifiers.length > 0 ? selectedModifiers : undefined;

    this.cartItems.update((items) => {
      // Ítems iguales con distintas notas o modificadores se agregan como líneas separadas
      const existingIndex = items.findIndex((i) => {
        if (i.dishId !== dishId || i.isCombo) return false;
        const sameNotes = (i.notes?.trim() || '') === (normalizedNotes || '');
        const sameModifiers = areModifiersIdentical(i.selectedModifiers, cleanModifiers);
        return sameNotes && sameModifiers;
      });

      if (existingIndex >= 0) {
        const existing = items[existingIndex];
        const updatedQty = existing.quantity + quantity;
        const updatedSubtotal = Number((updatedQty * existing.unitPrice).toFixed(2));
        const updatedItems = [...items];
        updatedItems[existingIndex] = {
          ...existing,
          quantity: updatedQty,
          subtotal: updatedSubtotal,
        };
        return updatedItems;
      }

      const newItem: CartItem = {
        dishId,
        code: dish.code,
        name: dish.name,
        unitPrice,
        quantity,
        subtotal: Number((quantity * unitPrice).toFixed(2)),
        notes: normalizedNotes,
        selectedModifiers: cleanModifiers,
        itemType: dish.itemType ?? 'PHYSICAL_PRODUCT',
      };
      return [...items, newItem];
    });
    this.evaluatePricingRulesLocal();
    return true;
  }

  /**
   * Agrega un combo gastronómico al carrito reactivo respetando cupos de sus componentes.
   */
  addComboToCart(
    combo: ComboDto,
    quantity = 1,
    selectedDishIds?: string[],
    notes?: string,
    selections?: OrderItemSelectionRequest[],
    dailyMenuId?: string | null
  ): boolean {
    const defaultDishId =
      combo.items.find((i) => i.defaultDishId)?.defaultDishId ||
      combo.items[0]?.options[0]?.dishId ||
      combo.id;

    const components =
      selectedDishIds && selectedDishIds.length > 0
        ? selectedDishIds
        : combo.items.map((i) => i.defaultDishId).filter((id): id is string => !!id);

    const cleanSelections = selections && selections.length > 0 ? selections : undefined;
    const comboDemand = buildComboDishDemand(defaultDishId, quantity, cleanSelections, components);
    const quotaCheck = validateDishQuotaAddition(
      this.cartItems(),
      comboDemand,
      this.activeShiftMenu(),
      this.products()
    );
    if (!quotaCheck.ok) {
      return false;
    }

    const extraSelectionPrice = (selections || []).reduce(
      (sum, s) => sum + (s.priceAdjustment ?? 0),
      0
    );
    const effectiveUnitPrice = Number((combo.basePrice + extraSelectionPrice).toFixed(2));
    const effectiveNotes = notes || `Pack: ${combo.name}`;

    const comboCartItem: CartItem = {
      dishId: defaultDishId,
      code: combo.code,
      name: combo.name,
      unitPrice: effectiveUnitPrice,
      quantity,
      subtotal: Number((quantity * effectiveUnitPrice).toFixed(2)),
      notes: effectiveNotes,
      comboId: combo.id,
      dailyMenuId: dailyMenuId ?? null,
      componentDishIds: components,
      selections: cleanSelections,
      isCombo: true,
    };

    const selectionsKey = cleanSelections
      ? cleanSelections.map((s) => `${s.slotLabel}:${s.selectedDishId}:${s.quantity}`).join('|')
      : '';

    this.cartItems.update((items) => {
      const existingIndex = items.findIndex((i) => {
        const iKey = i.selections
          ? i.selections.map((s) => `${s.slotLabel}:${s.selectedDishId}:${s.quantity}`).join('|')
          : '';
        return i.comboId === combo.id && i.notes === effectiveNotes && iKey === selectionsKey;
      });
      if (existingIndex >= 0) {
        const existing = items[existingIndex];
        const updatedQty = existing.quantity + quantity;
        const updatedSubtotal = Number((updatedQty * existing.unitPrice).toFixed(2));
        const updatedItems = [...items];
        updatedItems[existingIndex] = {
          ...existing,
          quantity: updatedQty,
          subtotal: updatedSubtotal,
        };
        return updatedItems;
      }
      return [...items, comboCartItem];
    });
    this.evaluatePricingRulesLocal();
    return true;
  }

  /**
   * Actualiza la cantidad de un ítem en el carrito (+1 o -1).
   * Si delta > 0, valida cupos parametrizados antes de incrementar.
   * Si la cantidad resulta <= 0, elimina el ítem automáticamente.
   */
  updateQuantity(dishId: string, delta: number, index?: number): boolean {
    const itemsSnapshot = this.cartItems();
    const targetIndex =
      index !== undefined && index >= 0 && index < itemsSnapshot.length
        ? index
        : itemsSnapshot.findIndex((i) => i.dishId === dishId);
    if (targetIndex < 0) {
      return false;
    }

    if (delta > 0) {
      const targetItem = itemsSnapshot[targetIndex];
      const deltaDemand = computeLineDishDemand(targetItem, delta);
      const quotaCheck = validateDishQuotaAddition(
        itemsSnapshot,
        deltaDemand,
        this.activeShiftMenu(),
        this.products()
      );
      if (!quotaCheck.ok) {
        return false;
      }
    }

    this.cartItems.update((items) => {
      if (targetIndex >= items.length) {
        return items;
      }
      const item = items[targetIndex];
      const newQty = item.quantity + delta;
      if (newQty <= 0) {
        return items.filter((_, idx) => idx !== targetIndex);
      }
      const updated = [...items];
      updated[targetIndex] = {
        ...item,
        quantity: newQty,
        subtotal: Number((newQty * item.unitPrice).toFixed(2)),
      };
      return updated;
    });
    this.evaluatePricingRulesLocal();
    return true;
  }

  /**
   * Elimina un ítem específico del carrito por su dishId o índice de línea
   */
  removeFromCart(dishId: string, index?: number): void {
    this.cartItems.update((items) => {
      if (index !== undefined && index >= 0 && index < items.length) {
        return items.filter((_, idx) => idx !== index);
      }
      return items.filter((i) => i.dishId !== dishId);
    });
    this.evaluatePricingRulesLocal();
  }

  /**
   * Vacía todos los ítems del carrito de venta
   */
  clearCart(): void {
    this.cartItems.set([]);
    this.selectedPromotion.set(null);
    this.orderDiscountType.set('NONE');
    this.orderDiscountValue.set(0);
    this.applicablePricingRules.set([]);
    this.dismissedRuleIds.set(new Set());
    this.appliedRuleIds.set(new Set());
  }

  /**
   * Procesa el cobro de la orden:
   * 1. Genera clientTransactionId (UUID idempotente).
   * 2. Persiste de inmediato en Dexie.js con syncStatus = 'PENDING'.
   * 3. Si está en línea, envía a POST /api/v1/pos/orders con cabecera X-Client-Transaction-Id.
   *    Al recibir 201/200, marca el registro en Dexie como 'SYNCED'.
   * 4. Si está offline o la red falla, mantiene en 'PENDING' y emite ticket local.
   */
  async checkout(
    paymentMethod: PaymentMethod | 'MIXED',
    notes?: string,
    branchId?: string,
    cashShiftId?: string | null,
    orderType?: OrderType,
    customerName?: string,
    customerPhone?: string,
    deliveryAddress?: string,
    deliveryFee?: number,
    deliveryNotes?: string,
    customerId?: string | null,
    payments?: OrderPaymentDto[]
  ): Promise<OrderDto> {
    const currentCart = this.cartItems();
    if (currentCart.length === 0) {
      throw new Error('El carrito de venta está vacío');
    }

    const quotaValidation = validateCartTotalQuotas(
      currentCart,
      this.activeShiftMenu(),
      this.products()
    );
    if (!quotaValidation.ok) {
      throw new Error(quotaValidation.message);
    }

    const effectiveBranchId =
      branchId || this.authService.currentUser()?.branchId || '00000000-0000-0000-0000-000000000000';
    const clientTxId =
      typeof crypto !== 'undefined' && crypto.randomUUID
        ? crypto.randomUUID()
        : `tx-${Date.now()}-${Math.random().toString(36).substring(2, 9)}`;

    const fee = (orderType === 'DELIVERY' && deliveryFee != null && deliveryFee > 0) ? deliveryFee : 0;
    const currentTotal = Number((this.totalAmount() + fee).toFixed(2));
    const nowIso = new Date().toISOString();
    const localTicketNumber = `LOCAL-${clientTxId.substring(0, 8).toUpperCase()}`;

    let effectiveCashShiftId = cashShiftId || null;
    if (!effectiveCashShiftId) {
      try {
        const cached = await this.localShiftRepo.getActiveShift();
        if (cached && cached.status === 'OPEN') {
          effectiveCashShiftId = cached.id;
        }
      } catch {
        // Dexie offline fallback
      }
    }

    const normalizedPayments = payments && payments.length > 0 ? payments : undefined;
    const summaryPaymentMethod = normalizedPayments && normalizedPayments.length > 1 ? 'MIXED' : paymentMethod;

    const promo = this.effectivePromotion();
    const orderRequest: CreateOrderRequest = {
      clientTransactionId: clientTxId,
      branchId: effectiveBranchId,
      cashShiftId: effectiveCashShiftId,
      paymentMethod: summaryPaymentMethod,
      payments: normalizedPayments,
      notes: notes?.trim() || undefined,
      items: currentCart.map((i) => {
        const extraModifiersPrice = (i.selectedModifiers || []).reduce(
          (sum, m) => sum + (m.additionalPrice ?? m.unitPrice ?? 0),
          0
        );
        const extraSelectionsPrice = (i.selections || []).reduce(
          (sum, s) => sum + (s.priceAdjustment ?? 0),
          0
        );
        const basePrice = Number((i.unitPrice - extraModifiersPrice - extraSelectionsPrice).toFixed(2));
        return {
          dishId: i.isCombo ? null : i.dishId,
          quantity: i.quantity,
          unitPrice: basePrice >= 0 ? basePrice : i.unitPrice,
          notes: i.notes,
          comboId: i.comboId,
          dailyMenuId: i.dailyMenuId ?? null,
          componentDishIds: i.componentDishIds,
          selections: i.selections,
          discountAmount: i.discountAmount,
          originalUnitPrice: i.originalUnitPrice ?? (basePrice >= 0 ? basePrice : i.unitPrice),
          discountType: i.discountType || 'NONE',
          discountValue: i.discountValue || 0,
          priceOverridden: i.priceOverridden || false,
          appliedRuleId: i.appliedRuleId || null,
          selectedModifiers: i.selectedModifiers?.map((m) => ({
            ...m,
            modifierId: m.modifierId,
            modifierName: m.modifierName || m.name || '',
            name: m.name || m.modifierName || '',
            additionalPrice: m.additionalPrice ?? m.unitPrice ?? 0,
            unitPrice: m.unitPrice ?? m.additionalPrice ?? 0,
            inventoryItemId: m.inventoryItemId ?? null,
            quantityConsumed: m.quantityConsumed ?? 0,
          })),
        };
      }),
      appliedPromotionId: promo?.id ?? null,
      orderType: orderType || 'DINE_IN',
      customerName: customerName?.trim() || undefined,
      customerPhone: customerPhone?.trim() || undefined,
      deliveryAddress: deliveryAddress?.trim() || undefined,
      deliveryFee: fee,
      deliveryNotes: deliveryNotes?.trim() || undefined,
      subtotalBeforeDiscounts: this.rawSubtotal(),
      itemDiscountsTotal: this.itemDiscountsTotal(),
      orderDiscountType: this.orderDiscountType(),
      orderDiscountValue: this.orderDiscountValue(),
      orderDiscountAmount: this.orderDiscountAmount(),
      appliedRuleIds: this.autoAppliedRules().map((r) => r.ruleId).join(',') || undefined,
      priceOverridden: this.hasAnyPriceOverridden(),
      customerId: customerId ?? null,
    };

    let localId: number | undefined;
    const currentTenantId = this.authService.currentUser()?.tenantId;
    try {
      const pendingEntity: PendingOrderEntity = {
        clientTransactionId: clientTxId,
        tenantId: currentTenantId,
        branchId: effectiveBranchId,
        syncStatus: 'PENDING',
        createdAt: nowIso,
        orderData: orderRequest,
        ticketNumber: localTicketNumber,
        totalAmount: currentTotal,
      };
      localId = await this.localOrderRepo.addPendingOrder(pendingEntity);
    } catch {
      // Continuar si IndexedDB no responde
    }

    await this.refreshPendingCount();
    const soldItemsForQuota = Array.from(computeCartDishDemand(currentCart).entries()).map(
      ([dishId, quantity]) => ({ dishId, quantity })
    );

    // Intento en línea
    if (this.isOnline()) {
      try {
        const headers = new HttpHeaders({
          'X-Client-Transaction-Id': clientTxId,
        });

        const serverOrder = await firstValueFrom(
          this.http.post<OrderDto>('/api/v1/pos/orders', orderRequest, { headers })
        );

        if (localId != null) {
          try {
            await this.localOrderRepo.updateSyncStatus(localId, 'SYNCED');
          } catch {
            // No bloqueante
          }
        }
        try {
          const updatedShiftMenu = await this.localCatalogRepo.decrementShiftMenuQuotas(
            soldItemsForQuota,
            currentTenantId,
            effectiveBranchId,
            effectiveCashShiftId
          );
          if (updatedShiftMenu) {
            this.activeShiftMenu.set(updatedShiftMenu);
          }
        } catch {
          // No bloqueante si no hay menú del turno en caché
        }

        this.clearCart();
        await this.refreshPendingCount();
        return serverOrder;
      } catch (err: unknown) {
        const status = (err as { status?: number })?.status;
        const browserOffline = typeof navigator !== 'undefined' && navigator.onLine === false;
        const isConnectivityFailure =
          status === 0 || status === 502 || status === 503 || status === 504 || browserOffline;
        if (!isConnectivityFailure) {
          if (localId != null) {
            try {
              await this.localOrderRepo.deleteOrder(localId);
            } catch {
              // Ignorar error de limpieza
            }
          }
          await this.refreshPendingCount();
          throw err;
        }
        // Fallback a ticket local offline solo si falló la conectividad
      }
    }

    try {
      const updatedShiftMenu = await this.localCatalogRepo.decrementShiftMenuQuotas(
        soldItemsForQuota,
        currentTenantId,
        effectiveBranchId,
        effectiveCashShiftId
      );
      if (updatedShiftMenu) {
        this.activeShiftMenu.set(updatedShiftMenu);
      }
    } catch {
      // No bloqueante si no hay menú del turno en caché
    }
    this.clearCart();
    await this.refreshPendingCount();

    // Emisión de comprobante local offline
    const localOrder: OrderDto = {
      id: clientTxId,
      branchId: effectiveBranchId,
      cashShiftId: effectiveCashShiftId,
      cashierId: this.authService.currentUser()?.id || null,
      ticketNumber: localTicketNumber,
      orderStatus: 'PAID',
      paymentMethod: summaryPaymentMethod,
      payments: normalizedPayments,
      totalAmount: currentTotal,
      clientTransactionId: clientTxId,
      notes: notes?.trim(),
      orderType: orderType || 'DINE_IN',
      customerName: customerName?.trim() || undefined,
      customerPhone: customerPhone?.trim() || undefined,
      deliveryAddress: deliveryAddress?.trim() || undefined,
      deliveryFee: fee,
      deliveryNotes: deliveryNotes?.trim() || undefined,
      subtotalBeforeDiscounts: this.rawSubtotal(),
      itemDiscountsTotal: this.itemDiscountsTotal(),
      orderDiscountType: this.orderDiscountType(),
      orderDiscountValue: this.orderDiscountValue(),
      orderDiscountAmount: this.orderDiscountAmount(),
      appliedRuleIds: this.autoAppliedRules().map((r) => r.ruleId).join(',') || undefined,
      priceOverridden: this.hasAnyPriceOverridden(),
      customerId: customerId ?? null,
      createdAt: nowIso,
      items: currentCart.map((i, idx) => ({
        id: `local-item-${idx + 1}`,
        dishId: i.dishId,
        dishName: i.name,
        quantity: i.quantity,
        unitPrice: i.unitPrice,
        subtotal: i.subtotal,
        notes: i.notes,
        modifiers: i.selectedModifiers,
      })),
    };

    return localOrder;
  }

  /**
   * Lee todas las órdenes 'PENDING' de Dexie.js e invoca POST /api/v1/pos/orders/sync.
   * Marca las órdenes procesadas como 'SYNCED' y actualiza el contador.
   */
  async syncPendingOrders(): Promise<SyncOrdersResponse | null> {
    if (this.isSyncing() || !this.isOnline()) {
      return null;
    }

    const currentTenantId = this.authService.currentUser()?.tenantId;
    if (!currentTenantId) {
      return null;
    }

    this.isSyncing.set(true);
    try {
      const pending = await this.localOrderRepo.getPendingOrders(currentTenantId);
      if (!pending || pending.length === 0) {
        await this.refreshPendingCount();
        return null;
      }

      const syncRequest: SyncOrdersRequest = {
        orders: pending.map((p) => ({
          ...p.orderData,
          items: p.orderData.items.map((it) => ({
            ...it,
            selectedModifiers: it.selectedModifiers?.map((m) => ({
              ...m,
              name: m.name || m.modifierName,
              unitPrice: m.unitPrice ?? m.additionalPrice ?? 0,
            })),
          })),
        })),
      };

      const response = await firstValueFrom(
        this.http.post<SyncOrdersResponse>('/api/v1/pos/orders/sync', syncRequest)
      );

      for (const p of pending) {
        if (p.localId != null) {
          try {
            await this.localOrderRepo.updateSyncStatus(p.localId, 'SYNCED');
          } catch {
            // Ignorar fallas individuales al actualizar Dexie
          }
        }
      }

      await this.refreshPendingCount();
      return response;
    } catch (err: unknown) {
      const status = (err as { status?: number })?.status;
      if (status != null && status !== 0 && status < 502) {
        const current = await this.localOrderRepo.getPendingOrders(currentTenantId);
        for (const p of current) {
          if (p.localId != null) {
            try {
              await this.localOrderRepo.updateSyncStatus(p.localId, 'FAILED');
            } catch {
              // Ignorar
            }
          }
        }
        await this.refreshPendingCount();
      }
      throw err;
    } finally {
      this.isSyncing.set(false);
    }
  }

  /**
   * Actualiza los signals pendingOrders y pendingCount consultando IndexedDB para el tenant actual
   */
  async refreshPendingCount(): Promise<number> {
    try {
      const currentTenantId = this.authService.currentUser()?.tenantId;
      if (!currentTenantId) {
        this.pendingOrders.set([]);
        this.pendingCount.set(0);
        return 0;
      }
      const list =
        typeof this.localOrderRepo.getUnreconciledOrders === 'function'
          ? await this.localOrderRepo.getUnreconciledOrders(currentTenantId)
          : await this.localOrderRepo.getPendingOrders(currentTenantId);
      this.pendingOrders.set(list);
      this.pendingCount.set(list.length);
      return list.length;
    } catch {
      return 0;
    }
  }

  async deleteLocalOrder(localId: number): Promise<void> {
    try {
      await this.localOrderRepo.deleteOrder(localId);
      await this.refreshPendingCount();
    } catch {
      // Ignorar falla puntual de borrado local
    }
  }

  /**
   * Limpia toda la cola de órdenes offline de IndexedDB para el tenant actual.
   */
  async clearOfflineOrdersQueue(): Promise<void> {
    try {
      const currentTenantId = this.authService.currentUser()?.tenantId;
      await this.localOrderRepo.clear(currentTenantId);
      this.pendingCount.set(0);
    } catch {
      // Ignorar fallas al limpiar Dexie
    }
  }

  /**
   * Obtiene promociones activas para la sucursal desde el servidor
   */
  getActivePromotions(branchId?: string): Observable<PromotionDto[]> {
    const params = branchId ? `?branchId=${branchId}` : '';
    return this.http.get<PromotionDto[]>(`/api/v1/pos/promotions/active${params}`);
  }

  /**
   * Carga promociones activas para la sucursal y actualiza el signal reactivo
   */
  async loadActivePromotions(branchId?: string): Promise<PromotionDto[]> {
    if (!this.isOnline()) {
      return this.activePromotions();
    }
    try {
      const promos = await firstValueFrom(this.getActivePromotions(branchId));
      this.activePromotions.set(promos || []);
      return promos || [];
    } catch {
      return this.activePromotions();
    }
  }

  /**
   * Crea una nueva promoción temporal parametrizable
   */
  createPromotion(request: CreatePromotionRequest): Observable<PromotionDto> {
    return this.http.post<PromotionDto>('/api/v1/pos/promotions', request);
  }

  /**
   * Cancela una orden pagada registrando motivo, política de merma y reintegro.
   */
  cancelOrder(orderId: string, request: CancelOrderRequest): Observable<OrderDto> {
    return this.http.post<OrderDto>(`/api/v1/pos/orders/${orderId}/cancel`, request);
  }

  /**
   * Registra una impresión/reimpresión física o digital del comprobante para auditoría y seguridad.
   */
  recordOrderPrint(orderId: string): Observable<OrderDto> {
    return this.http.post<OrderDto>(`/api/v1/pos/orders/${orderId}/prints`, {});
  }

  // --------------------------------------------------------------------------
  // PB-073 (TASK-714) y PB-074 (TASK-715): Precios Condicionales y Precio Libre
  // --------------------------------------------------------------------------

  hasAnyPriceOverridden(): boolean {
    return this.cartItems().some((i) => i.priceOverridden);
  }

  /**
   * Carga las reglas de precios condicionales desde backend o recupera desde Dexie v4 si offline
   */
  async loadPricingRules(branchId?: string): Promise<PricingRuleDto[]> {
    const { tenantId, branchId: effectiveBranchId } = this.resolveScope(branchId);
    if (this.isOnline()) {
      try {
        const params = effectiveBranchId ? `?branchId=${effectiveBranchId}` : '';
        const rules = await firstValueFrom(this.http.get<PricingRuleDto[]>(`/api/v1/pos/pricing-rules${params}`));
        if (rules) {
          this.pricingRules.set(rules);
          try {
            await this.db.cachedPricingRules.clear();
            await this.db.cachedPricingRules.bulkPut(
              rules.map((r) => ({ ...r, tenantId, branchId: effectiveBranchId }))
            );
          } catch {
            // Storage opcional
          }
          this.evaluatePricingRulesLocal();
          return rules;
        }
      } catch {
        // Fallback a Dexie
      }
    }

    try {
      const cached = await this.db.cachedPricingRules.toArray();
      this.pricingRules.set(cached);
      this.evaluatePricingRulesLocal();
      return cached;
    } catch {
      this.pricingRules.set([]);
      return [];
    }
  }

  /**
   * Carga los costos base de almacén de los platos vinculados si el usuario tiene permiso
   */
  async loadCatalogBaseCosts(branchId?: string): Promise<Record<string, number>> {
    const { branchId: effectiveBranchId } = this.resolveScope(branchId);
    if (!this.isOnline()) {
      return this.catalogBaseCosts();
    }
    try {
      const params = effectiveBranchId ? `?branchId=${effectiveBranchId}` : '';
      const costs = await firstValueFrom(
        this.http.get<Record<string, number>>(`/api/v1/pos/catalog-base-costs${params}`)
      );
      if (costs) {
        this.catalogBaseCosts.set(costs);
        return costs;
      }
      return {};
    } catch {
      return this.catalogBaseCosts();
    }
  }

  /**
   * Evalúa localmente las reglas activas contra el carrito actual
   */
  evaluatePricingRulesLocal(): void {
    const rules = this.pricingRules().filter((r) => r.isActive);
    const items = this.cartItems();
    if (items.length === 0 || rules.length === 0) {
      this.applicablePricingRules.set([]);
      return;
    }

    const subtotal = this.rawSubtotal();
    const applicable: ApplicableRuleDto[] = [];

    for (const rule of rules) {
      let conditions: { productIds?: string[]; categoryIds?: string[]; minQuantity?: number; minSubtotal?: number };
      try {
        conditions = JSON.parse(rule.conditionsJson);
      } catch {
        continue;
      }

      let matches = false;
      const matchedDishIds: string[] = [];
      let matchedItemsTotal = 0;

      if (rule.ruleType === 'PRODUCT_COMBINATION') {
        const reqProds = new Set(conditions.productIds || []);
        const foundProds = new Set<string>();

        for (const item of items) {
          if (item.dishId && reqProds.has(item.dishId)) {
            foundProds.add(item.dishId);
            matchedDishIds.push(item.dishId);
            matchedItemsTotal += item.subtotal;
          }
        }
        const prodsOk = reqProds.size === 0 || [...reqProds].every((id) => foundProds.has(id));
        matches = reqProds.size > 0 && prodsOk;
      } else if (rule.ruleType === 'QUANTITY_THRESHOLD') {
        const minQty = conditions.minQuantity ?? 1;
        const targetProds = new Set(conditions.productIds || []);
        let totalQty = 0;
        for (const item of items) {
          if (targetProds.size === 0 || (item.dishId && targetProds.has(item.dishId))) {
            totalQty += item.quantity;
            if (item.dishId) matchedDishIds.push(item.dishId);
            matchedItemsTotal += item.subtotal;
          }
        }
        matches = totalQty >= minQty;
      } else if (rule.ruleType === 'ORDER_SUBTOTAL_THRESHOLD') {
        const minSub = conditions.minSubtotal ?? 0;
        matches = subtotal >= minSub;
        matchedItemsTotal = subtotal;
      }

      if (matches) {
        const baseForDiscount = rule.targetScope === 'MATCHED_ITEMS' ? matchedItemsTotal : subtotal;
        let calculated = 0;
        if (rule.discountType === 'PERCENTAGE') {
          calculated = Number((baseForDiscount * (rule.discountValue / 100)).toFixed(2));
        } else if (rule.discountType === 'FIXED') {
          calculated = Number(Math.min(rule.discountValue, baseForDiscount).toFixed(2));
        } else if (rule.discountType === 'SPECIAL_PRICE') {
          if (baseForDiscount > rule.discountValue) {
            calculated = Number((baseForDiscount - rule.discountValue).toFixed(2));
          }
        }

        applicable.push({
          ruleId: rule.id,
          ruleName: rule.name,
          ruleType: rule.ruleType,
          targetScope: rule.targetScope,
          autoApply: rule.autoApply,
          discountType: rule.discountType,
          discountValue: rule.discountValue,
          calculatedDiscountAmount: calculated,
          message: `Regla '${rule.name}' aplicada (${rule.autoApply ? 'automática' : 'opcional'}): ahorro Bs ${calculated.toFixed(2)}`,
          matchedDishIds,
        });
      }
    }

    this.applicablePricingRules.set(applicable);

    // Si hay regla autoApply vigente y el cajero no puso descuento manual, aplicar la primera
    const autoRules = applicable.filter((r) => r.autoApply);
    if (autoRules.length > 0 && this.orderDiscountType() === 'NONE') {
      const topAuto = autoRules[0];
      if (topAuto.discountType === 'PERCENTAGE') {
        this.orderDiscountType.set('PERCENTAGE');
        this.orderDiscountValue.set(topAuto.discountValue);
      } else {
        this.orderDiscountType.set('FIXED');
        this.orderDiscountValue.set(topAuto.calculatedDiscountAmount);
      }
    }
  }

  /**
   * Aplica una regla condicional opcional a decisión del cajero
   */
  applyConditionalRule(rule: ApplicableRuleDto): void {
    this.appliedRuleIds.update((set) => {
      const next = new Set(set);
      next.add(rule.ruleId);
      return next;
    });
    if (rule.discountType === 'PERCENTAGE') {
      this.orderDiscountType.set('PERCENTAGE');
      this.orderDiscountValue.set(rule.discountValue);
    } else {
      this.orderDiscountType.set('FIXED');
      this.orderDiscountValue.set(rule.calculatedDiscountAmount);
    }
  }

  /**
   * Omite una regla opcional para no mostrarla reiteradamente en la comanda actual
   */
  dismissConditionalRule(ruleId: string): void {
    this.dismissedRuleIds.update((set) => {
      const next = new Set(set);
      next.add(ruleId);
      return next;
    });
    this.appliedRuleIds.update((set) => {
      const next = new Set(set);
      next.delete(ruleId);
      return next;
    });
    if (this.orderDiscountType() !== 'NONE') {
      this.orderDiscountType.set('NONE');
      this.orderDiscountValue.set(0);
    }
  }

  /**
   * Aplica un descuento granular (fijo en Bs o porcentaje) a un ítem individual
   */
  setItemDiscount(index: number, type: 'NONE' | 'FIXED' | 'PERCENTAGE', value: number): void {
    this.cartItems.update((items) => {
      if (index < 0 || index >= items.length) return items;
      const item = items[index];
      const baseSub = Number((item.quantity * item.unitPrice).toFixed(2));
      let discountAmount = 0;
      if (type === 'PERCENTAGE' && value > 0) {
        discountAmount = Number((baseSub * (value / 100)).toFixed(2));
      } else if (type === 'FIXED' && value > 0) {
        discountAmount = Number(Math.min(value, baseSub).toFixed(2));
      }
      const updated = [...items];
      updated[index] = {
        ...item,
        discountType: type,
        discountValue: value,
        discountAmount,
      };
      return updated;
    });
  }

  /**
   * Sobrescribe el precio unitario final de una línea (Precio Libre)
   */
  overrideItemPrice(index: number, newUnitPrice: number | null): void {
    this.cartItems.update((items) => {
      if (index < 0 || index >= items.length) return items;
      const item = items[index];
      const orig = item.originalUnitPrice ?? item.unitPrice;
      const isReset = newUnitPrice === null;
      const price = isReset ? orig : Math.max(0, Number(newUnitPrice.toFixed(2)));
      const baseSub = Number((item.quantity * price).toFixed(2));
      let discountAmount = 0;
      if (item.discountType === 'PERCENTAGE' && item.discountValue) {
        discountAmount = Number((baseSub * (item.discountValue / 100)).toFixed(2));
      } else if (item.discountType === 'FIXED' && item.discountValue) {
        discountAmount = Number(Math.min(item.discountValue, baseSub).toFixed(2));
      }
      const updated = [...items];
      updated[index] = {
        ...item,
        originalUnitPrice: orig,
        unitPrice: price,
        subtotal: baseSub,
        discountAmount,
        priceOverridden: !isReset && price !== orig,
      };
      return updated;
    });
    this.evaluatePricingRulesLocal();
  }

  /**
   * Aplica un descuento general a nivel de orden
   */
  setOrderDiscount(type: 'NONE' | 'FIXED' | 'PERCENTAGE', value: number): void {
    this.orderDiscountType.set(type);
    this.orderDiscountValue.set(Math.max(0, value));
  }

  /**
   * CRUD de Reglas de Precios
   */
  createPricingRule(request: CreatePricingRuleRequest): Observable<PricingRuleDto> {
    return this.http.post<PricingRuleDto>('/api/v1/pos/pricing-rules', request);
  }

  updatePricingRule(id: string, request: UpdatePricingRuleRequest): Observable<PricingRuleDto> {
    return this.http.put<PricingRuleDto>(`/api/v1/pos/pricing-rules/${id}`, request);
  }

  getPricingRuleLifecycleImpact(id: string, action: LifecycleAction): Observable<LifecycleImpactDto> {
    const params = new HttpParams().set('action', action);
    return this.http.get<LifecycleImpactDto>(`/api/v1/pos/pricing-rules/${id}/lifecycle-impact`, { params });
  }

  updatePricingRuleStatus(id: string, isActive: boolean): Observable<PricingRuleDto> {
    return this.http.patch<PricingRuleDto>(`/api/v1/pos/pricing-rules/${id}/status`, { isActive });
  }

  deletePricingRule(id: string): Observable<void> {
    return this.http.delete<void>(`/api/v1/pos/pricing-rules/${id}`);
  }

  togglePricingRule(id: string): Observable<PricingRuleDto> {
    return this.http.patch<PricingRuleDto>(`/api/v1/pos/pricing-rules/${id}/toggle-active`, {});
  }
}
