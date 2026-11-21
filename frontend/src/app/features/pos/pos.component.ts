import { Component, OnInit, inject, signal, computed, effect } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { PosService } from '../../core/services/pos.service';
import { AuthService } from '../../core/services/auth.service';
import { CatalogService } from '../../core/services/catalog.service';
import { BranchContextService } from '../../core/services/branch-context.service';
import { FinanceService } from '../../core/services/finance.service';
import { ConfigurationService } from '../../core/services/configuration.service';
import { NotificationService } from '../../core/services/notification.service';
import { PlatformBrandingService } from '../../core/services/platform-branding.service';
import { ReportPrintService, FALLBACK_POS_RECEIPT_TEMPLATE } from '../../core/reporting/report-print.service';
import { ReportingService } from '../../core/reporting/reporting.service';
import { ReportTemplate } from '../../core/reporting/reporting.models';
import { resolveMediaUrl } from '../../core/config/runtime-env';
import {
  CachedProduct,
  CartItem,
  PaymentMethod,
  OrderDto,
  OrderItemSelectionRequest,
  SelectedModifierRequest,
  OrderType,
  PricingRuleDto,
  CreatePricingRuleRequest,
} from '../../core/models/pos.models';
import {
  BranchServiceSessionDto,
  ComboDto,
  ComboItemDto,
  CourseType,
  CreateDailyMenuRequest,
  DailyMenuDto,
  DailyMenuItemDto,
  ModifierDto,
  ModifierGroupDto,
  ShiftMenuDto,
  ShiftMenuItemDto,
  SuggestedMenuResponse,
} from '../../core/models/catalog.models';
import { BottomSheetComponent } from '../../shared/components/bottom-sheet/bottom-sheet.component';

@Component({
  selector: 'app-pos',
  standalone: true,
  imports: [CommonModule, FormsModule, BottomSheetComponent],
  templateUrl: './pos.component.html',
})
export class PosComponent implements OnInit {
  readonly posService = inject(PosService);
  readonly authService = inject(AuthService);
  readonly catalogService = inject(CatalogService);
  readonly branchContextService = inject(BranchContextService);
  readonly financeService = inject(FinanceService);
  readonly configurationService = inject(ConfigurationService);
  readonly notificationService = inject(NotificationService, { optional: true });
  readonly reportPrintService = inject(ReportPrintService);
  readonly reportingService = inject(ReportingService, { optional: true });
  readonly platformBrandingService = inject(PlatformBrandingService, { optional: true });
  private readonly route = inject(ActivatedRoute, { optional: true });
  private readonly router = inject(Router, { optional: true });
  readonly resolveMediaUrl = resolveMediaUrl;

  getProductImageUrl(prod: { imageUrl?: string | null }): string | null {
    return resolveMediaUrl(prod.imageUrl);
  }

  // Plantillas de Impresión de Comprobantes (PB-075 / TASK-716)
  readonly availableReceiptTemplates = signal<ReportTemplate[]>([]);
  readonly selectedReceiptTemplateId = signal<string>('');
  readonly isPrintingReceipt = signal<boolean>(false);

  // Filtros y Búsqueda
  readonly searchQuery = signal<string>('');
  readonly selectedCategoryId = signal<string>('all');
  readonly combos = signal<ComboDto[]>([]);

  // Adaptabilidad Móvil y Selector Triple de Vista (TASK-506 / ADR-0021 / PB-036)
  readonly catalogViewMode = signal<'grid' | 'compact' | 'list'>('grid');
  readonly failedImageIds = signal<Set<string>>(new Set());
  readonly isMobileCartOpen = signal<boolean>(false);
  readonly isMobileMenuOpen = signal<boolean>(false);

  // Estados de Modales
  readonly showCheckoutModal = signal<boolean>(false);
  readonly showTicketModal = signal<boolean>(false);
  readonly ticketReceivedAmount = signal<number>(0);
  readonly ticketChangeAmount = signal<number>(0);
  readonly fallbackTicketDate = signal<string>('');
  readonly showComboModal = signal<boolean>(false);
  readonly selectedCombo = signal<ComboDto | null>(null);
  readonly comboSelections = signal<Record<string, string>>({});
  readonly comboSelectionCounts = signal<Record<string, Record<string, number>>>({});
  readonly selectedComboModifiers = signal<SelectedModifierRequest[]>([]);
  readonly comboValidationError = signal<string | null>(null);
  readonly showModifierModal = signal<boolean>(false);
  readonly selectedDishForModifiers = signal<CachedProduct | null>(null);
  readonly selectedModifiers = signal<SelectedModifierRequest[]>([]);
  readonly itemKitchenNotes = signal<string>('');

  // Formulario de Cobro
  readonly selectedPaymentMethod = signal<PaymentMethod>('CASH');
  readonly receivedAmount = signal<number>(0);
  readonly orderNotes = signal<string>('');
  readonly selectedOrderType = signal<OrderType>('DINE_IN');
  readonly customerName = signal<string>('');
  readonly customerPhone = signal<string>('');
  readonly deliveryAddress = signal<string>('');
  readonly deliveryFee = signal<number>(0);
  readonly deliveryNotes = signal<string>('');
  readonly isSubmitting = signal<boolean>(false);

  // Parámetros operativos POS (TASK-711 / Configuración por Sucursal)
  readonly allowScheduledPickup = signal<boolean>(true);
  readonly deliveryFeeEnabled = signal<boolean>(false);
  readonly deliveryFeeDefault = signal<number>(0);
  private hasManuallySelectedOrderType = false;
  private hasManuallyEditedDeliveryFee = false;
  private lastParamBranchId: string | null | undefined = undefined;

  // Computeds para modalidades de servicio (ADR-0020 / TASK-505)
  readonly isDelivery = computed(() => this.selectedOrderType() === 'DELIVERY');
  readonly isScheduledPickup = computed(() => this.selectedOrderType() === 'SCHEDULED_PICKUP');
  readonly isTakeout = computed(() => this.selectedOrderType() === 'TAKEOUT');
  readonly isDineIn = computed(() => this.selectedOrderType() === 'DINE_IN');

  // Total de la orden incluyendo costo de envío si aplica
  readonly cartTotalWithDeliveryFee = computed(() => {
    const fee = this.isDelivery() ? (this.deliveryFee() || 0) : 0;
    return Number((this.posService.totalAmount() + fee).toFixed(2));
  });

  // Control de Turno de Caja (TASK-403 / PB-041 / ADR-0013)
  readonly showOpenShiftModal = signal<boolean>(false);
  readonly initialCashInput = signal<number>(200);
  readonly isOpeningShift = signal<boolean>(false);
  readonly hasNoCatalogDishes = computed(() => this.posService.products().length === 0);
  readonly awaitingEmptyCatalogConfirm = signal<boolean>(false);

  // Menú del Día de Turno Activo y Jornada de Sucursal (ADR-0015 / TASK-634)
  readonly shiftMenu = signal<ShiftMenuDto | null>(null);
  readonly activeBranchSession = signal<BranchServiceSessionDto | null>(null);
  readonly isDailyMenuOnly = signal<boolean>(false);
  readonly selectedCourseFilter = signal<string>('ALL');

  // Plantillas de Menú para el Modal de Apertura de Turno (PB-050 / PB-079)
  readonly dailyMenuTemplates = signal<DailyMenuDto[]>([]);
  readonly selectableCustomMenus = computed(() =>
    this.dailyMenuTemplates().filter((t) => !t.isFullCatalog)
  );
  readonly suggestedMenuResponse = signal<SuggestedMenuResponse | null>(null);
  readonly suggestedMenuId = computed(() => this.suggestedMenuResponse()?.suggestedMenu?.id ?? null);
  readonly selectedMenuTemplateId = signal<string>('');
  readonly customQuotasMap = signal<Record<string, number>>({});
  readonly selectedTemplateItems = signal<DailyMenuItemDto[]>([]);

  // Creación rápida inline de Menú desde Apertura de Turno (PB-050)
  readonly showQuickCreateMenu = signal<boolean>(false);
  readonly isSavingQuickMenu = signal<boolean>(false);
  readonly quickMenuError = signal<string | null>(null);
  readonly quickMenuName = signal<string>('');
  readonly quickMenuDefaultDay = signal<string>('');
  readonly quickMenuSearch = signal<string>('');
  readonly quickMenuSelectedDishes = signal<
    {
      dishId: string;
      dishName: string;
      dishCode: string;
      basePrice: number;
      suggestedQuota: number;
      isUnlimited: boolean;
      overridePrice: number | null;
    }[]
  >([]);
  readonly quickMenuFilteredCatalog = computed(() => {
    const q = this.quickMenuSearch().toLowerCase().trim();
    const selectedIds = new Set(this.quickMenuSelectedDishes().map((d) => d.dishId));
    return this.posService
      .products()
      .filter((p) => !selectedIds.has(p.id) && (!q || p.name.toLowerCase().includes(q) || p.code.toLowerCase().includes(q)))
      .slice(0, 12);
  });
  readonly quickMenuDayOptions: { value: string; label: string }[] = [
    { value: '', label: 'Ninguno' },
    { value: 'MONDAY', label: 'Lunes' },
    { value: 'TUESDAY', label: 'Martes' },
    { value: 'WEDNESDAY', label: 'Miércoles' },
    { value: 'THURSDAY', label: 'Jueves' },
    { value: 'FRIDAY', label: 'Viernes' },
    { value: 'SATURDAY', label: 'Sábado' },
    { value: 'SUNDAY', label: 'Domingo' },
  ];

  // Parámetro y Permisos de Descuentos Granulares y Precio Libre (TASK-714 / TASK-715)
  readonly allowManualPriceOverrideParam = signal<boolean>(true);

  canManualPriceOverride(): boolean {
    if (!this.allowManualPriceOverrideParam()) return false;
    const user = this.authService.currentUser();
    if (!user) return false;
    if (user.role === 'ADMIN_TENANT' || user.role === 'SUPERADMIN') return true;
    return this.authService.hasPrivilege('pos:price_override');
  }

  canApplyDiscounts(): boolean {
    const user = this.authService.currentUser();
    if (!user) return false;
    if (user.role === 'ADMIN_TENANT' || user.role === 'SUPERADMIN') return true;
    return this.authService.hasPrivilege('pos:discount_apply');
  }

  canManagePricingRules(): boolean {
    const user = this.authService.currentUser();
    if (!user) return false;
    if (user.role === 'ADMIN_TENANT' || user.role === 'SUPERADMIN') return true;
    return this.authService.hasPrivilege(['catalog:write', 'settings:write']);
  }

  // Estados para Modales de Descuento Granular y Precio Libre
  readonly showItemDiscountModal = signal<boolean>(false);
  readonly selectedItemIndexForDiscount = signal<number | null>(null);
  readonly itemDiscountType = signal<'NONE' | 'FIXED' | 'PERCENTAGE'>('PERCENTAGE');
  readonly itemDiscountValue = signal<number>(0);

  readonly showItemPriceOverrideModal = signal<boolean>(false);
  readonly selectedItemIndexForOverride = signal<number | null>(null);
  readonly overridePriceInput = signal<number>(0);

  readonly showOrderDiscountModal = signal<boolean>(false);
  readonly orderDiscountTypeInput = signal<'NONE' | 'FIXED' | 'PERCENTAGE'>('PERCENTAGE');
  readonly orderDiscountValueInput = signal<number>(0);

  // Estados para Drawer / Modal de Gestión de Reglas de Precios (TASK-714)
  readonly showPricingRulesModal = signal<boolean>(false);
  readonly showCreateRuleForm = signal<boolean>(false);
  readonly isSavingRule = signal<boolean>(false);
  readonly newRuleName = signal<string>('');
  readonly newRuleDescription = signal<string>('');
  readonly newRuleType = signal<'PRODUCT_COMBINATION' | 'QUANTITY_THRESHOLD' | 'ORDER_SUBTOTAL_THRESHOLD'>('ORDER_SUBTOTAL_THRESHOLD');
  readonly newRuleDiscountType = signal<'FIXED' | 'PERCENTAGE' | 'SPECIAL_PRICE'>('PERCENTAGE');
  readonly newRuleDiscountValue = signal<number>(10);
  readonly newRuleTargetScope = signal<'ORDER' | 'MATCHED_ITEMS'>('ORDER');
  readonly newRuleAutoApply = signal<boolean>(false);
  readonly newRuleMinSubtotal = signal<number>(100);
  readonly newRuleMinQuantity = signal<number>(2);
  readonly newRuleSelectedDishIds = signal<string[]>([]);
  readonly newRuleStartDate = signal<string>('');
  readonly newRuleEndDate = signal<string>('');
  readonly newRuleStartTime = signal<string>('');
  readonly newRuleEndTime = signal<string>('');

  // Computeds defensivos para Reglas de Precios y Descuentos en UI (TASK-714 / TASK-715)
  readonly autoAppliedRules = computed(() =>
    typeof this.posService.autoAppliedRules === 'function' ? this.posService.autoAppliedRules() : []
  );
  readonly pendingRulesToConfirm = computed(() =>
    typeof this.posService.pendingRulesToConfirm === 'function' ? this.posService.pendingRulesToConfirm() : []
  );
  readonly itemDiscountsTotal = computed(() =>
    typeof this.posService.itemDiscountsTotal === 'function' ? this.posService.itemDiscountsTotal() : 0
  );
  readonly orderDiscountAmount = computed(() =>
    typeof this.posService.orderDiscountAmount === 'function' ? this.posService.orderDiscountAmount() : 0
  );
  readonly pricingRulesList = computed(() =>
    typeof this.posService.pricingRules === 'function' ? this.posService.pricingRules() : []
  );

  // Permiso para abrir turno de caja (ADMIN, SUPERADMIN o con permisos explícitos)
  readonly canOpenShift = computed(() => {
    const user = this.authService.currentUser();
    if (!user) return false;
    if (user.role === 'ADMIN_TENANT' || user.role === 'SUPERADMIN') return true;
    return this.authService.hasPrivilege(['finance:shifts', 'finance:shifts_supervisor']);
  });

  // Visibilidad del menú contextual [•••] (TASK-702 / PB-081)
  readonly hasContextMenuOptions = computed(
    () =>
      (!this.financeService.hasOpenShift() && this.canOpenShift()) ||
      !!this.shiftMenu() ||
      this.posService.pendingCount() > 0 ||
      this.canManagePricingRules()
  );

  // Nombre del cajero en sesión activa para visualización en ticket
  readonly cashierName = computed(() => {
    const user = this.authService.currentUser();
    return user?.fullName || user?.username || 'Cajero';
  });

  // Último pedido cobrado para el ticket
  readonly lastOrder = signal<OrderDto | null>(null);

  // Notificaciones de feedback temporal
  readonly notification = signal<{ type: 'success' | 'error' | 'warning' | 'info'; message: string } | null>(null);

  // Productos con cupos y overridePrice de menú del día mapeados reactivamente
  readonly effectiveProducts = computed<CachedProduct[]>(() => {
    const rawProducts = this.posService.products();
    const serviceShiftMenu =
      typeof (this.posService as { activeShiftMenu?: () => ShiftMenuDto | null }).activeShiftMenu === 'function'
        ? (this.posService as { activeShiftMenu: () => ShiftMenuDto | null }).activeShiftMenu()
        : null;
    const currentShiftMenu = this.shiftMenu() ?? serviceShiftMenu;
    if (!currentShiftMenu || !currentShiftMenu.items || currentShiftMenu.items.length === 0) {
      return rawProducts;
    }

    const itemMap = new Map<string, ShiftMenuItemDto>();
    for (const item of currentShiftMenu.items) {
      itemMap.set(item.dishId, item);
    }

    return rawProducts.map((p) => {
      const shiftItem = itemMap.get(p.id);
      if (shiftItem) {
        const isUnlimited = Boolean(shiftItem.isUnlimited);
        const soldOut = !isUnlimited && (shiftItem.isSoldOut || shiftItem.currentQuota <= 0);
        const overridePrice = (shiftItem as { overridePrice?: number | null }).overridePrice;
        const resolvedPrice =
          overridePrice !== undefined && overridePrice !== null
            ? overridePrice
            : (shiftItem.effectivePrice ?? p.salePrice);
        return {
          ...p,
          salePrice: resolvedPrice,
          quota: isUnlimited ? null : shiftItem.currentQuota,
          isUnlimited,
          allowIndividualSale: shiftItem.allowIndividualSale !== false,
          isSoldOut: soldOut,
          courseType: shiftItem.courseType,
          isAvailable: p.isAvailable && !soldOut,
        };
      }
      return p;
    });
  });

  // Productos filtrados reactivamente
  readonly filteredProducts = computed(() => {
    const query = this.searchQuery().toLowerCase().trim();
    const catId = this.selectedCategoryId();
    if (catId === 'combos') {
      return [];
    }
    const products = this.effectiveProducts();
    const dailyOnly = this.isDailyMenuOnly();
    const shift = this.shiftMenu();
    const courseFilter = this.selectedCourseFilter();

    return products.filter((prod) => {
      if (prod.allowIndividualSale === false) {
        return false;
      }

      if (dailyOnly) {
        const inMenu = shift?.items?.some((i) => i.dishId === prod.id && i.allowIndividualSale !== false);
        if (!inMenu) return false;
      }

      if (courseFilter !== 'ALL' && prod.courseType !== courseFilter) {
        return false;
      }

      const matchesCategory = catId === 'all' || prod.categoryId === catId;
      const matchesQuery =
        !query ||
        prod.name.toLowerCase().includes(query) ||
        prod.code.toLowerCase().includes(query);
      return matchesCategory && matchesQuery;
    });
  });

  // Combos filtrados reactivamente
  readonly filteredCombos = computed(() => {
    const shift = this.shiftMenu();
    const sourceCombos = this.isDailyMenuOnly()
      ? (shift?.combos || [])
      : this.combos();
    const catId = this.selectedCategoryId();
    if (!this.isDailyMenuOnly() && catId !== 'all' && catId !== 'combos') {
      return [];
    }
    const query = this.searchQuery().toLowerCase().trim();
    return sourceCombos.filter(
      (c) => !query || c.name.toLowerCase().includes(query) || c.code.toLowerCase().includes(query)
    );
  });

  // Mapeo seguro de iconos de categoría a emojis gastronómicos
  private mapCategoryIcon(rawIcon?: string | null): string {
    if (!rawIcon) return '🍽️';
    const iconKey = rawIcon.trim().toLowerCase();
    const iconMap: Record<string, string> = {
      burger: '🍔',
      hamburguesa: '🍔',
      hamburguesas: '🍔',
      fries: '🍟',
      papas: '🍟',
      cup: '🥤',
      drink: '🥤',
      bebida: '🥤',
      bebidas: '🥤',
      beer: '🍺',
      cerveza: '🍺',
      pizza: '🍕',
      salad: '🥗',
      ensalada: '🥗',
      dessert: '🍰',
      postre: '🍰',
      postres: '🍰',
      icecream: '🍨',
      helado: '🍨',
      coffee: '☕',
      cafe: '☕',
      chicken: '🍗',
      pollo: '🍗',
      meat: '🥩',
      carne: '🥩',
      taco: '🌮',
      sandwich: '🥪',
      soup: '🍲',
      sopa: '🍲',
      package: '🎁',
      gift: '🎁',
      combos: '🎁',
      utensils: '🍴',
      dish: '🍽️',
    };
    return iconMap[iconKey] || (rawIcon.length <= 4 ? rawIcon : '🍽️');
  }

  // Lista de categorías con conteo de platos y combos (filtra categorías vacías)
  readonly categoriesWithCount = computed(() => {
    const cats = this.posService.categories();
    const products = this.posService.products();
    const combosCount = this.combos().length;

    const allCount = products.length + combosCount;
    const list = [
      { id: 'all', name: 'Todas', icon: '🍽️', count: allCount },
      ...(combosCount > 0 ? [{ id: 'combos', name: 'Combos / Packs', icon: '🎁', count: combosCount }] : []),
      ...cats
        .map((c) => ({
          id: c.id,
          name: c.name,
          icon: this.mapCategoryIcon(c.icon),
          count: products.filter((p) => p.categoryId === c.id).length,
        }))
        .filter((c) => c.count > 0),
    ];
    return list;
  });

  // Calcula la cantidad de un plato existente en la comanda
  getDishQuantityInCart(dishId: string): number {
    return this.posService
      .cartItems()
      .filter((item) => item.dishId === dishId)
      .reduce((sum, item) => sum + item.quantity, 0);
  }

  // Reduce en 1 la cantidad de un plato o lo retira de la comanda
  decrementDishInCart(prod: CachedProduct): void {
    this.posService.updateQuantity(prod.id, -1);
  }

  // Cálculo de cambio / vuelto para pago en efectivo
  readonly changeAmount = computed(() => {
    const total = this.cartTotalWithDeliveryFee();
    const received = this.receivedAmount();
    return Number((received - total).toFixed(2));
  });

  // Validador de pago
  readonly isPaymentValid = computed(() => {
    const total = this.cartTotalWithDeliveryFee();
    if (total <= 0) return false;
    if (this.selectedPaymentMethod() === 'CASH') {
      return this.receivedAmount() >= total;
    }
    return true;
  });

  // Total de recargo por extras/modificadores seleccionados
  readonly modifierExtraTotal = computed(() => {
    return Number(
      this.selectedModifiers().reduce((acc, m) => acc + (m.additionalPrice || 0), 0).toFixed(2)
    );
  });

  constructor() {
    effect(() => {
      const branchId = this.branchContextService.activeBranchId() || this.authService.currentUser()?.branchId;
      if (branchId) {
        this.financeService.loadCurrentShift(branchId).subscribe();
        if (this.lastParamBranchId !== undefined && this.lastParamBranchId !== branchId) {
          this.loadPosParameters(branchId);
        }
      }
    });

    effect(() => {
      const shift = this.financeService.currentShift();
      if (shift && shift.status === 'OPEN') {
        this.loadShiftMenu(shift.id);
      } else {
        this.shiftMenu.set(null);
      }
    });
  }

  ngOnInit(): void {
    const branchId = this.branchContextService.activeBranchId() || this.authService.currentUser()?.branchId;
    this.financeService.loadCurrentShift(branchId || undefined).subscribe();
    this.initCatalogViewMode();
    this.loadCatalog();
    this.loadReceiptTemplates();

    const shouldOpenShift = this.route?.snapshot?.queryParamMap?.get('openShift') === '1';
    const returnMenuId = this.route?.snapshot?.queryParamMap?.get('menuId') || undefined;
    if (shouldOpenShift && !this.financeService.hasOpenShift() && this.canOpenShift()) {
      this.openOpenShiftModal(returnMenuId);
      if (this.router) {
        void this.router.navigate([], {
          queryParams: { openShift: null, menuId: null },
          queryParamsHandling: 'merge',
          replaceUrl: true,
        });
      }
    }
  }

  initCatalogViewMode(): void {
    const branchId = this.branchContextService.activeBranchId() || this.authService.currentUser()?.branchId || 'default';
    const storageKey = `pos_catalog_view_mode_${branchId}`;
    let hasSavedMode = false;
    try {
      const savedMode = localStorage.getItem(storageKey) as 'grid' | 'compact' | 'list' | null;
      if (savedMode && (savedMode === 'grid' || savedMode === 'compact' || savedMode === 'list')) {
        this.catalogViewMode.set(savedMode);
        hasSavedMode = true;
      }
    } catch {
      // ignore
    }

    this.loadPosParameters(branchId === 'default' ? null : branchId, hasSavedMode);
  }

  loadPosParameters(branchId?: string | null, keepSavedViewMode = false): void {
    const effectiveBranchId =
      branchId !== undefined
        ? branchId
        : this.branchContextService.activeBranchId() || this.authService.currentUser()?.branchId || null;
    this.lastParamBranchId = effectiveBranchId;

    this.configurationService
      .loadParameters('BRANCH', 'POS', effectiveBranchId || null)
      .subscribe({
        next: (params) => {
          const list = params || [];
          const findParam = (key: string) => list.find((p) => p.key === key);

          if (!keepSavedViewMode) {
            const viewParam = findParam('pos.display_dish_images');
            if (viewParam) {
              const isEnabled =
                (viewParam.effectiveValue ?? viewParam.defaultValue) === 'true';
              this.catalogViewMode.set(isEnabled ? 'grid' : 'compact');
            }
          }

          const pickupParam = findParam('pos.allow_scheduled_pickup');
          const pickupAllowed = pickupParam
            ? (pickupParam.effectiveValue ?? pickupParam.defaultValue ?? 'true').toLowerCase() !== 'false'
            : true;
          this.allowScheduledPickup.set(pickupAllowed);
          if (!pickupAllowed && this.selectedOrderType() === 'SCHEDULED_PICKUP') {
            this.selectedOrderType.set('DINE_IN');
            this.deliveryFee.set(0);
          }

          const feeEnabledParam = findParam('pos.delivery_fee_enabled');
          const feeEnabled = feeEnabledParam
            ? (feeEnabledParam.effectiveValue ?? feeEnabledParam.defaultValue ?? 'false').toLowerCase() === 'true'
            : false;
          this.deliveryFeeEnabled.set(feeEnabled);

          const feeDefaultParam = findParam('pos.delivery_fee_default');
          const rawFeeDefault = Number(
            feeDefaultParam?.effectiveValue ?? feeDefaultParam?.defaultValue ?? '0'
          );
          const resolvedDefaultFee =
            Number.isFinite(rawFeeDefault) && rawFeeDefault >= 0 ? rawFeeDefault : 0;
          this.deliveryFeeDefault.set(resolvedDefaultFee);

          const defaultModeParam = findParam('pos.default_order_mode');
          const defaultMode = (
            defaultModeParam?.effectiveValue ?? defaultModeParam?.defaultValue
          ) as OrderType | undefined;
          if (
            !this.hasManuallySelectedOrderType &&
            defaultMode &&
            (['DINE_IN', 'TAKEOUT', 'DELIVERY', 'SCHEDULED_PICKUP'] as OrderType[]).includes(defaultMode) &&
            (defaultMode !== 'SCHEDULED_PICKUP' || pickupAllowed)
          ) {
            this.selectedOrderType.set(defaultMode);
          }

          if (this.selectedOrderType() === 'DELIVERY' && !this.hasManuallyEditedDeliveryFee) {
            this.deliveryFee.set(feeEnabled ? resolvedDefaultFee : 0);
          }

          const allowOverrideParam = findParam('pos.allow_manual_price_override');
          const allowOverride = allowOverrideParam
            ? (allowOverrideParam.effectiveValue ?? allowOverrideParam.defaultValue ?? 'true').toLowerCase() === 'true'
            : true;
          this.allowManualPriceOverrideParam.set(allowOverride);
          if ((this.canManualPriceOverride() || this.canManagePricingRules()) && typeof this.posService.loadCatalogBaseCosts === 'function') {
            void this.posService.loadCatalogBaseCosts(effectiveBranchId || undefined).catch(() => undefined);
          }
        },
        error: () => {
          if (!keepSavedViewMode) {
            this.catalogViewMode.set('grid');
          }
        },
      });
  }

  loadShiftMenu(shiftId: string): void {
    const branchId = this.branchContextService.activeBranchId() || this.authService.currentUser()?.branchId;
    if (typeof this.posService.loadShiftMenu === 'function') {
      void this.posService
        .loadShiftMenu(shiftId, branchId || undefined)
        .then((menu) => {
          this.shiftMenu.set(menu);
          if (menu?.combos && menu.combos.length > 0 && this.combos().length === 0) {
            this.combos.set(menu.combos);
          }
        })
        .catch(() => {
          this.shiftMenu.set(null);
        });
    } else {
      this.catalogService.getShiftMenu(shiftId).subscribe({
        next: (menu) => {
          this.shiftMenu.set(menu);
        },
        error: () => {
          this.shiftMenu.set(null);
        },
      });
    }
    this.catalogService.getCurrentServiceSession?.(branchId || null).subscribe({
      next: (session) => this.activeBranchSession.set(session),
      error: () => this.activeBranchSession.set(null),
    });
  }

  toggleDailyMenuMode(): void {
    this.isDailyMenuOnly.update((v) => !v);
  }

  toggleMobileMenu(): void {
    this.isMobileMenuOpen.update((v) => !v);
  }

  closeMobileMenu(): void {
    this.isMobileMenuOpen.set(false);
  }

  setCourseFilter(course: string): void {
    this.selectedCourseFilter.set(course);
  }

  openOpenShiftModal(preselectedMenuId?: string): void {
    if (!this.canOpenShift()) {
      this.showNotification('warning', 'No tienes permisos para abrir turnos de caja');
      return;
    }
    this.initialCashInput.set(200);
    this.selectedMenuTemplateId.set(preselectedMenuId || '');
    this.customQuotasMap.set({});
    this.selectedTemplateItems.set([]);
    this.awaitingEmptyCatalogConfirm.set(false);
    this.suggestedMenuResponse.set(null);
    this.showQuickCreateMenu.set(false);
    this.quickMenuError.set(null);

    const branchId = this.branchContextService.activeBranchId() || this.authService.currentUser()?.branchId;
    this.catalogService.getCurrentServiceSession?.(branchId || null).subscribe({
      next: (session) => this.activeBranchSession.set(session),
      error: () => this.activeBranchSession.set(null),
    });

    this.catalogService.getDailyMenus(branchId || undefined, true).subscribe({
      next: (templates) => {
        const list = templates || [];
        this.dailyMenuTemplates.set(list);
        if (preselectedMenuId) {
          this.onMenuTemplateChange(preselectedMenuId);
        } else if (this.selectedMenuTemplateId()) {
          this.onMenuTemplateChange(this.selectedMenuTemplateId());
        } else {
          const defaultToday = list.find((t) => t.isDefaultForToday && !t.isFullCatalog);
          if (defaultToday) {
            this.onMenuTemplateChange(defaultToday.id);
          }
        }
      },
      error: () => {
        this.dailyMenuTemplates.set([]);
      },
    });

    this.catalogService.getSuggestedMenu?.(branchId || null).subscribe({
      next: (suggested) => {
        this.suggestedMenuResponse.set(suggested);
        if (!preselectedMenuId && suggested?.hasDefaultForToday && suggested.suggestedMenu?.id) {
          const suggestedMenu = suggested.suggestedMenu;
          this.dailyMenuTemplates.update((curr) =>
            curr.some((t) => t.id === suggestedMenu.id) ? curr : [suggestedMenu, ...curr]
          );
          this.onMenuTemplateChange(suggestedMenu.id);
        }
      },
      error: () => {
        this.suggestedMenuResponse.set(null);
      },
    });

    this.showOpenShiftModal.set(true);
  }

  onMenuTemplateChange(templateId: string): void {
    this.selectedMenuTemplateId.set(templateId);
    if (!templateId) {
      this.selectedTemplateItems.set([]);
      this.customQuotasMap.set({});
      return;
    }

    const tpl = this.dailyMenuTemplates().find((t) => t.id === templateId);
    if (tpl && tpl.items) {
      this.selectedTemplateItems.set(tpl.items);
      const quotas: Record<string, number> = {};
      for (const item of tpl.items) {
        if (!item.isUnlimited) {
          quotas[item.dishId] = item.suggestedQuota || 20;
        }
      }
      this.customQuotasMap.set(quotas);
    } else {
      this.selectedTemplateItems.set([]);
      this.customQuotasMap.set({});
    }
  }

  useSuggestedMenu(): void {
    const id = this.suggestedMenuId();
    if (id) {
      this.onMenuTemplateChange(id);
    }
  }

  getDayLabel(day?: string | null): string {
    if (!day) return '';
    return this.quickMenuDayOptions.find((d) => d.value === day)?.label || day;
  }

  toggleQuickCreateMenu(): void {
    const next = !this.showQuickCreateMenu();
    this.showQuickCreateMenu.set(next);
    this.quickMenuError.set(null);
    if (next) {
      this.quickMenuName.set('');
      this.quickMenuDefaultDay.set('');
      this.quickMenuSearch.set('');
      this.quickMenuSelectedDishes.set([]);
    }
  }

  addDishToQuickMenu(prod: CachedProduct): void {
    if (this.quickMenuSelectedDishes().some((d) => d.dishId === prod.id)) return;
    this.quickMenuError.set(null);
    this.quickMenuSelectedDishes.update((list) => [
      ...list,
      {
        dishId: prod.id,
        dishName: prod.name,
        dishCode: prod.code,
        basePrice: prod.salePrice,
        suggestedQuota: 20,
        isUnlimited: false,
        overridePrice: null,
      },
    ]);
  }

  removeDishFromQuickMenu(dishId: string): void {
    this.quickMenuSelectedDishes.update((list) => list.filter((d) => d.dishId !== dishId));
  }

  updateQuickMenuDish(
    dishId: string,
    patch: Partial<{ suggestedQuota: number; isUnlimited: boolean; overridePrice: number | null }>
  ): void {
    this.quickMenuSelectedDishes.update((list) =>
      list.map((d) => (d.dishId === dishId ? { ...d, ...patch } : d))
    );
  }

  saveQuickMenu(): void {
    const name = this.quickMenuName().trim();
    const dishes = this.quickMenuSelectedDishes();
    if (!name) {
      this.quickMenuError.set('Ingresa un nombre para el menú.');
      return;
    }
    if (dishes.length === 0) {
      this.quickMenuError.set('Agrega al menos un plato del catálogo.');
      return;
    }

    const branchId = this.branchContextService.activeBranchId() || this.authService.currentUser()?.branchId || null;
    const req: CreateDailyMenuRequest = {
      branchId,
      name,
      description: 'Creado rápidamente desde Apertura de Turno POS',
      defaultDayOfWeek: this.quickMenuDefaultDay() || null,
      priceMode: 'INDIVIDUAL_ITEMS',
      isTemplate: true,
      items: dishes.map((d, idx) => ({
        dishId: d.dishId,
        suggestedQuota: d.isUnlimited ? 0 : Math.max(0, Number(d.suggestedQuota) || 0),
        isUnlimited: d.isUnlimited,
        overridePrice:
          d.overridePrice !== null && d.overridePrice !== undefined && !isNaN(Number(d.overridePrice))
            ? Number(d.overridePrice)
            : null,
        sortOrder: idx + 1,
        allowIndividualSale: true,
      })),
    };

    this.isSavingQuickMenu.set(true);
    this.quickMenuError.set(null);
    this.catalogService.createDailyMenu?.(req).subscribe({
      next: (created) => {
        this.isSavingQuickMenu.set(false);
        this.dailyMenuTemplates.update((curr) => [created, ...curr.filter((c) => c.id !== created.id)]);
        this.onMenuTemplateChange(created.id);
        this.showQuickCreateMenu.set(false);
        this.showNotification('success', `Menú "${created.name}" creado y seleccionado`);
      },
      error: (err) => {
        this.isSavingQuickMenu.set(false);
        const msg = err?.error?.detail || err?.error?.message || 'No se pudo crear el menú rápido';
        this.quickMenuError.set(msg);
      },
    });
  }

  goToCatalogMenusFromOpenShift(): void {
    if (!this.router) return;
    this.showOpenShiftModal.set(false);
    void this.router.navigate(['/catalog'], {
      queryParams: { tab: 'menus', returnTo: '/pos' },
    });
  }

  updateCustomQuota(dishId: string, quota: number): void {
    const val = isNaN(quota) ? 0 : Math.max(0, quota);
    this.customQuotasMap.update((prev) => ({
      ...prev,
      [dishId]: val,
    }));
  }

  closeOpenShiftModal(): void {
    this.showOpenShiftModal.set(false);
  }

  confirmOpenShift(): void {
    const branchId = this.branchContextService.activeBranchId() || this.authService.currentUser()?.branchId;
    if (!branchId) {
      this.showNotification('error', 'No hay una sucursal activa seleccionada');
      return;
    }
    const amount = this.initialCashInput();
    if (amount < 0) {
      this.showNotification('error', 'El fondo inicial no puede ser negativo');
      return;
    }

    if (this.hasNoCatalogDishes() && !this.awaitingEmptyCatalogConfirm()) {
      this.awaitingEmptyCatalogConfirm.set(true);
      return;
    }

    const existingSession = this.activeBranchSession();
    const templateId = existingSession ? null : (this.selectedMenuTemplateId() || null);
    const customQuotas = templateId ? this.customQuotasMap() : null;

    this.isOpeningShift.set(true);
    this.financeService.openShift({
      branchId,
      initialCash: amount,
      menuTemplateId: templateId,
      customQuotas: customQuotas,
    }).subscribe({
      next: (shift) => {
        this.isOpeningShift.set(false);
        this.showOpenShiftModal.set(false);
        this.showNotification('success', `Turno de caja abierto exitosamente (Turno #${shift.id.substring(0, 8)})`);
        this.loadShiftMenu(shift.id);
      },
      error: (err) => {
        this.isOpeningShift.set(false);
        const msg = err.error?.detail || err.error?.message || 'Error al abrir el turno de caja';
        this.showNotification('error', msg, Boolean(err?.problemDetail));
      },
    });
  }

  async loadCatalog(): Promise<void> {
    const branchId = this.branchContextService.activeBranchId() || this.authService.currentUser()?.branchId;
    try {
      await this.posService.loadCatalog(branchId || undefined);
    } catch {
      this.showNotification('warning', 'Catálogo cargado en modo sin conexión');
    }

    if (typeof this.posService.loadCombos === 'function') {
      try {
        const cachedOrRemoteCombos = await this.posService.loadCombos(branchId || undefined);
        this.combos.set(cachedOrRemoteCombos || []);
      } catch {
        this.showNotification('info', 'No se pudieron sincronizar combos');
      }
    } else {
      this.catalogService.getCombos(branchId).subscribe({
        next: (c) => this.combos.set(c || []),
        error: () => {
          this.showNotification('info', 'No se pudieron sincronizar combos remotos');
        },
      });
    }

    this.posService.loadActivePromotions(branchId || undefined).catch(() => {
      // Ignorar si falla la carga offline de promociones
    });

    if (typeof this.posService.loadPricingRules === 'function') {
      this.posService.loadPricingRules(branchId || undefined).catch(() => {
        // Ignorar si falla carga offline
      });
    }
    if ((this.canManualPriceOverride() || this.canManagePricingRules()) && typeof this.posService.loadCatalogBaseCosts === 'function') {
      this.posService.loadCatalogBaseCosts(branchId || undefined).catch(() => {
        // Ignorar si no tiene permisos o falla
      });
    }
  }

  getSlotKey(item: ComboItemDto): string {
    return item.id || item.name;
  }

  getComboItemMin(item: ComboItemDto): number {
    if (typeof item.minSelections === 'number' && !isNaN(item.minSelections)) {
      return Math.max(0, item.minSelections);
    }
    return item.isRequired === false ? 0 : 1;
  }

  getComboItemMax(item: ComboItemDto): number {
    const min = this.getComboItemMin(item);
    if (typeof item.maxSelections === 'number' && !isNaN(item.maxSelections) && item.maxSelections > 0) {
      return Math.max(min, item.maxSelections);
    }
    return Math.max(min, 1);
  }

  isComboItemSelectable(item: ComboItemDto): boolean {
    return (
      item.selectionSource === 'CATEGORY' ||
      item.selectionSource === 'MENU_COURSE' ||
      item.selectionSource === 'SPECIFIC_OPTIONS' ||
      item.selectionMode === 'CHOICE'
    );
  }

  getComboItemChoices(
    item: ComboItemDto
  ): {
    dishId: string;
    dishName: string;
    priceAdjustment: number;
    remainingQuota: number | null;
    isUnlimited: boolean;
    isSoldOut: boolean;
  }[] {
    const shiftItems = this.shiftMenu()?.items || [];
    const shiftByDish = new Map(shiftItems.map((si) => [si.dishId, si]));

    if (item.selectionSource === 'CATEGORY' && item.categoryId) {
      const isDailyRestricted =
        (this.isDailyMenuOnly() || this.activeBranchSession()?.menuMode === 'DAILY_MENU') &&
        shiftItems.length > 0;

      return this.effectiveProducts()
        .filter((p) => {
          if (p.categoryId !== item.categoryId) return false;
          if (!p.isAvailable && !p.isSoldOut) return false;
          if (isDailyRestricted && !shiftByDish.has(p.id)) return false;
          return true;
        })
        .map((p) => {
          const si = shiftByDish.get(p.id);
          const isUnlimited = si ? Boolean(si.isUnlimited) : (p.isUnlimited ?? true);
          const remainingQuota = si ? (isUnlimited ? null : si.currentQuota) : (p.quota ?? null);
          const isSoldOut = si
            ? !isUnlimited && (si.isSoldOut || si.currentQuota <= 0)
            : Boolean(p.isSoldOut);
          return {
            dishId: p.id,
            dishName: p.name,
            priceAdjustment: 0,
            remainingQuota,
            isUnlimited,
            isSoldOut,
          };
        });
    }

    if (item.selectionSource === 'MENU_COURSE' && item.courseType) {
      return shiftItems
        .filter((si) => si.courseType === item.courseType)
        .map((si) => ({
          dishId: si.dishId,
          dishName: si.dishName,
          priceAdjustment: 0,
          remainingQuota: si.isUnlimited ? null : si.currentQuota,
          isUnlimited: si.isUnlimited,
          isSoldOut: !si.isUnlimited && (si.isSoldOut || si.currentQuota <= 0),
        }));
    }

    return (item.options || []).map((opt) => {
      const si = shiftByDish.get(opt.dishId);
      const isUnlimited = si ? Boolean(si.isUnlimited) : true;
      const isSoldOut = si ? !isUnlimited && (si.isSoldOut || si.currentQuota <= 0) : false;
      return {
        dishId: opt.dishId,
        dishName: opt.dishName,
        priceAdjustment: opt.priceAdjustment ?? 0,
        remainingQuota: si ? (isUnlimited ? null : si.currentQuota) : null,
        isUnlimited,
        isSoldOut,
      };
    });
  }

  getCourseLabel(course?: CourseType | string | null): string {
    switch (course) {
      case 'STARTER':
        return 'Entrada / Sopa';
      case 'MAIN':
        return 'Segundo / Plato Fuerte';
      case 'DESSERT':
        return 'Postre';
      case 'BEVERAGE':
        return 'Bebida';
      case 'GENERAL':
        return 'General';
      default:
        return course || '';
    }
  }

  getSlotTotalSelected(item: ComboItemDto): number {
    const key = this.getSlotKey(item);
    const counts = this.comboSelectionCounts()[key];
    if (counts) {
      return Object.values(counts).reduce((sum, qty) => sum + (qty || 0), 0);
    }
    return this.comboSelections()[key] ? 1 : 0;
  }

  getDishSelectionCount(item: ComboItemDto, dishId: string): number {
    const key = this.getSlotKey(item);
    const counts = this.comboSelectionCounts()[key];
    if (counts) {
      return counts[dishId] || 0;
    }
    return this.comboSelections()[key] === dishId ? 1 : 0;
  }

  getSlotCardinalityLabel(item: ComboItemDto): string {
    const min = this.getComboItemMin(item);
    const max = this.getComboItemMax(item);
    const total = this.getSlotTotalSelected(item);
    if (min === 0 && max === 1) {
      return `Opcional (${total}/1)`;
    }
    if (min === 0) {
      return `Opcional (${total}/${max})`;
    }
    if (min === max) {
      return `Elige ${min} (${total}/${max})`;
    }
    return `Elige ${min}–${max} (${total}/${max})`;
  }

  getSlotStatusHint(item: ComboItemDto): { text: string; tone: 'warning' | 'success' | 'neutral' } {
    const min = this.getComboItemMin(item);
    const max = this.getComboItemMax(item);
    const total = this.getSlotTotalSelected(item);

    if (min > 0 && total < min) {
      const missing = min - total;
      return {
        text: missing === 1 ? 'Falta 1 selección obligatoria' : `Faltan ${missing} selecciones obligatorias`,
        tone: 'warning',
      };
    }
    if (max > 1 && total < max) {
      const remaining = max - total;
      return {
        text: `Seleccionados ${total} de ${max} (puedes elegir ${remaining} más)`,
        tone: 'neutral',
      };
    }
    if (min === 0 && total === 0) {
      return {
        text: 'Opcional — sin selección',
        tone: 'neutral',
      };
    }
    return {
      text: 'Selección completa ✓',
      tone: 'success',
    };
  }

  onComboClicked(combo: ComboDto): void {
    if (!this.financeService.hasOpenShift()) {
      this.showNotification('warning', '🔴 Caja Cerrada — Debes abrir un turno para comenzar a vender');
      return;
    }

    const hasChoices =
      (combo.modifierGroups?.length ?? 0) > 0 ||
      combo.items.some(
        (i) =>
          i.selectionSource === 'CATEGORY' ||
          i.selectionSource === 'MENU_COURSE' ||
          (i.selectionSource === 'SPECIFIC_OPTIONS' && (i.options?.length ?? 0) > 0) ||
          (i.selectionMode === 'CHOICE' && (i.options?.length ?? 0) > 1)
      );
    if (!hasChoices) {
      this.posService.addComboToCart(combo);
      this.showNotification('success', `Combo "${combo.name}" agregado`);
      return;
    }

    const initialSelections: Record<string, string> = {};
    const initialCounts: Record<string, Record<string, number>> = {};

    for (const item of combo.items) {
      const key = this.getSlotKey(item);
      const min = this.getComboItemMin(item);

      if (item.selectionSource === 'CATEGORY') {
        const choices = this.getComboItemChoices(item);
        const available = choices.filter((c) => !c.isSoldOut);
        if (min > 0 && available.length > 0) {
          const slotMap: Record<string, number> = {};
          let remaining = min;
          for (const choice of available) {
            if (remaining <= 0) break;
            slotMap[choice.dishId] = (slotMap[choice.dishId] || 0) + 1;
            remaining--;
          }
          if (remaining > 0) {
            slotMap[available[0].dishId] = (slotMap[available[0].dishId] || 0) + remaining;
          }
          initialCounts[key] = slotMap;
          const firstKey = Object.keys(slotMap)[0];
          if (firstKey) initialSelections[key] = firstKey;
        } else {
          initialCounts[key] = {};
        }
      } else if (item.selectionSource === 'MENU_COURSE') {
        const choices = this.getComboItemChoices(item);
        const firstAvailable = choices.find((c) => !c.isSoldOut) || choices[0];
        if (firstAvailable) {
          initialSelections[key] = firstAvailable.dishId;
          initialCounts[key] = { [firstAvailable.dishId]: 1 };
        }
      } else if (item.options.length > 0 && (item.selectionMode === 'CHOICE' || item.selectionSource === 'SPECIFIC_OPTIONS')) {
        if (min > 0) {
          const defaultOpt = item.options.find((o) => o.isDefault) || item.options[0];
          initialSelections[key] = defaultOpt.dishId;
          initialCounts[key] = { [defaultOpt.dishId]: 1 };
        } else {
          initialCounts[key] = {};
        }
      }
    }

    this.comboValidationError.set(null);
    this.comboSelections.set(initialSelections);
    this.comboSelectionCounts.set(initialCounts);
    this.selectedComboModifiers.set([]);
    this.selectedCombo.set(combo);
    this.showComboModal.set(true);
  }

  setComboOption(itemId: string, dishId: string): void {
    this.comboValidationError.set(null);
    this.comboSelections.update((prev) => ({
      ...prev,
      [itemId]: dishId,
    }));
    this.comboSelectionCounts.update((prev) => ({
      ...prev,
      [itemId]: dishId ? { [dishId]: 1 } : {},
    }));
  }

  toggleComboDishSelection(item: ComboItemDto, dishId: string): void {
    const key = this.getSlotKey(item);
    const min = this.getComboItemMin(item);
    const max = this.getComboItemMax(item);
    const choice = this.getComboItemChoices(item).find((c) => c.dishId === dishId);
    if (choice?.isSoldOut) return;

    this.comboValidationError.set(null);

    if (max === 1) {
      const currentCount = this.getDishSelectionCount(item, dishId);
      if (currentCount > 0 && min === 0) {
        this.comboSelectionCounts.update((prev) => ({ ...prev, [key]: {} }));
        this.comboSelections.update((prev) => {
          const next = { ...prev };
          delete next[key];
          return next;
        });
      } else {
        this.setComboOption(key, dishId);
      }
      return;
    }

    const currentCounts = { ...(this.comboSelectionCounts()[key] || {}) };
    if ((currentCounts[dishId] || 0) > 0) {
      delete currentCounts[dishId];
    } else {
      const currentTotal = Object.values(currentCounts).reduce((sum, n) => sum + (n || 0), 0);
      if (currentTotal >= max) {
        this.comboValidationError.set(`Máximo ${max} selección(es) permitidas en "${item.name}".`);
        return;
      }
      currentCounts[dishId] = 1;
    }

    this.comboSelectionCounts.update((prev) => ({ ...prev, [key]: currentCounts }));
    const firstDish = Object.keys(currentCounts)[0];
    this.comboSelections.update((prev) => {
      const next = { ...prev };
      if (firstDish) next[key] = firstDish;
      else delete next[key];
      return next;
    });
  }

  incrementComboDishCount(item: ComboItemDto, dishId: string): void {
    const key = this.getSlotKey(item);
    const max = this.getComboItemMax(item);
    const choice = this.getComboItemChoices(item).find((c) => c.dishId === dishId);
    if (choice?.isSoldOut) return;

    const currentCounts = { ...(this.comboSelectionCounts()[key] || {}) };
    const currentTotal = Object.values(currentCounts).reduce((sum, n) => sum + (n || 0), 0);
    if (currentTotal >= max) {
      this.comboValidationError.set(`Máximo ${max} selección(es) permitidas en "${item.name}".`);
      return;
    }

    this.comboValidationError.set(null);
    currentCounts[dishId] = (currentCounts[dishId] || 0) + 1;
    this.comboSelectionCounts.update((prev) => ({ ...prev, [key]: currentCounts }));
    if (!this.comboSelections()[key]) {
      this.comboSelections.update((prev) => ({ ...prev, [key]: dishId }));
    }
  }

  decrementComboDishCount(item: ComboItemDto, dishId: string): void {
    const key = this.getSlotKey(item);
    const currentCounts = { ...(this.comboSelectionCounts()[key] || {}) };
    const currentQty = currentCounts[dishId] || 0;
    if (currentQty <= 0) return;

    this.comboValidationError.set(null);
    if (currentQty <= 1) {
      delete currentCounts[dishId];
    } else {
      currentCounts[dishId] = currentQty - 1;
    }
    this.comboSelectionCounts.update((prev) => ({ ...prev, [key]: currentCounts }));
    const firstDish = Object.keys(currentCounts)[0];
    this.comboSelections.update((prev) => {
      const next = { ...prev };
      if (firstDish) next[key] = firstDish;
      else delete next[key];
      return next;
    });
  }

  toggleComboModifier(group: ModifierGroupDto, mod: ModifierDto): void {
    this.comboValidationError.set(null);
    this.selectedComboModifiers.update((current) => {
      const exists = current.some((m) => m.modifierId === mod.id);
      if (exists) {
        return current.filter((m) => m.modifierId !== mod.id);
      }

      const groupModIds = new Set((group.modifiers || []).map((gm) => gm.id));
      const inGroup = current.filter((m) => groupModIds.has(m.modifierId));
      const max = group.maxSelectable ?? 0;

      if (max === 1) {
        const withoutGroup = current.filter((m) => !groupModIds.has(m.modifierId));
        return [
          ...withoutGroup,
          {
            modifierId: mod.id,
            modifierName: mod.name,
            name: mod.name,
            additionalPrice: mod.additionalPrice,
            unitPrice: mod.additionalPrice,
            ingredientId: mod.ingredientId,
            quantityConsumed: mod.quantityConsumed,
          },
        ];
      }

      if (max > 1 && inGroup.length >= max) {
        const msg = `Puedes seleccionar como máximo ${max} opción(es) en "${group.name}"`;
        this.comboValidationError.set(msg);
        this.showNotification('warning', msg);
        return current;
      }

      return [
        ...current,
        {
          modifierId: mod.id,
          modifierName: mod.name,
          name: mod.name,
          additionalPrice: mod.additionalPrice,
          unitPrice: mod.additionalPrice,
          ingredientId: mod.ingredientId,
          quantityConsumed: mod.quantityConsumed,
        },
      ];
    });
  }

  isComboModifierSelected(modId: string): boolean {
    return this.selectedComboModifiers().some((m) => m.modifierId === modId);
  }

  readonly comboModifierExtraTotal = computed(() =>
    Number(
      this.selectedComboModifiers()
        .reduce((acc, m) => acc + (m.additionalPrice || 0), 0)
        .toFixed(2)
    )
  );

  readonly selectedComboExtraPrice = computed(() => {
    const combo = this.selectedCombo();
    const selections = this.comboSelections();
    const countsMap = this.comboSelectionCounts();
    if (!combo) return 0;

    let extra = 0;
    for (const item of combo.items) {
      const key = this.getSlotKey(item);
      const choices = this.getComboItemChoices(item);
      const slotCounts = countsMap[key];

      if (slotCounts && Object.keys(slotCounts).length > 0) {
        for (const [dishId, count] of Object.entries(slotCounts)) {
          if (count > 0) {
            const choice = choices.find((c) => c.dishId === dishId);
            if (choice?.priceAdjustment) {
              extra += choice.priceAdjustment * count;
            }
          }
        }
      } else {
        const dishId = selections[key];
        const choice = choices.find((c) => c.dishId === dishId);
        if (choice?.priceAdjustment) {
          extra += choice.priceAdjustment;
        }
      }
    }
    extra += this.comboModifierExtraTotal();
    return Number(extra.toFixed(2));
  });

  confirmComboSelection(): void {
    const combo = this.selectedCombo();
    if (!combo) return;

    const selectionsMap = this.comboSelections();
    const countsMap = this.comboSelectionCounts();
    const componentIds: string[] = [];
    const orderSelections: OrderItemSelectionRequest[] = [];
    const noteParts: string[] = [];

    for (const item of combo.items) {
      const key = this.getSlotKey(item);
      const choices = this.getComboItemChoices(item);
      const selectable =
        item.selectionSource === 'CATEGORY' ||
        item.selectionSource === 'MENU_COURSE' ||
        (item.selectionSource === 'SPECIFIC_OPTIONS' && choices.length > 0) ||
        (item.selectionMode === 'CHOICE' && choices.length > 0);

      if (selectable) {
        const min = this.getComboItemMin(item);
        const max = this.getComboItemMax(item);
        const slotCounts: Record<string, number> =
          countsMap[key] && Object.keys(countsMap[key]).length > 0
            ? countsMap[key]
            : selectionsMap[key]
              ? { [selectionsMap[key]]: 1 }
              : {};

        const validEntries: { dishId: string; count: number; choice: (typeof choices)[number] }[] = [];
        let totalSelected = 0;

        for (const [dishId, count] of Object.entries(slotCounts)) {
          if (count <= 0) continue;
          const chosen = choices.find((c) => c.dishId === dishId);
          if (!chosen) continue;
          if (chosen.isSoldOut) {
            const msg = `La opción "${chosen.dishName}" está agotada`;
            this.comboValidationError.set(msg);
            this.showNotification('error', msg);
            return;
          }
          totalSelected += count;
          validEntries.push({ dishId, count, choice: chosen });
        }

        if (totalSelected < min) {
          const msg =
            min === 1
              ? `Debes seleccionar una opción para "${item.name}"`
              : `Debes seleccionar al menos ${min} opciones para "${item.name}"`;
          this.comboValidationError.set(msg);
          this.showNotification('warning', msg);
          return;
        }

        if (totalSelected > max) {
          const msg = `Puedes seleccionar como máximo ${max} opciones para "${item.name}"`;
          this.comboValidationError.set(msg);
          this.showNotification('warning', msg);
          return;
        }

        const countMultiplier = item.selectionSource === 'CATEGORY' ? 1 : Math.max(1, item.quantity || 1);
        const slotChosenLabels: string[] = [];

        for (const entry of validEntries) {
          const effectiveQty = entry.count * countMultiplier;
          for (let q = 0; q < effectiveQty; q++) {
            componentIds.push(entry.dishId);
          }
          orderSelections.push({
            slotLabel: item.name,
            selectedDishId: entry.dishId,
            selectedDishName: entry.choice.dishName,
            quantity: effectiveQty,
            priceAdjustment: (entry.choice.priceAdjustment || 0) * entry.count,
          });
          slotChosenLabels.push(entry.count > 1 ? `${entry.count}x ${entry.choice.dishName}` : entry.choice.dishName);
        }

        if (slotChosenLabels.length > 0) {
          noteParts.push(`${item.name}: ${slotChosenLabels.join(', ')}`);
        }
      } else {
        const fixedDishId = item.defaultDishId || item.options?.[0]?.dishId;
        const fixedDishName = item.defaultDishName || item.options?.[0]?.dishName;
        if (fixedDishId) {
          const qty = Math.max(1, item.quantity || 1);
          for (let q = 0; q < qty; q++) {
            componentIds.push(fixedDishId);
          }
          orderSelections.push({
            slotLabel: item.name,
            selectedDishId: fixedDishId,
            selectedDishName: fixedDishName,
            quantity: qty,
            priceAdjustment: 0,
          });
          if (fixedDishName) {
            noteParts.push(fixedDishName);
          }
        }
      }
    }

    const comboModifiers = this.selectedComboModifiers();
    if (combo.modifierGroups && combo.modifierGroups.length > 0) {
      for (const group of combo.modifierGroups) {
        const countInGroup = comboModifiers.filter((m) =>
          (group.modifiers || []).some((gm) => gm.id === m.modifierId)
        ).length;
        if (group.isRequired && countInGroup < (group.minSelectable || 1)) {
          const msg = `Debes seleccionar al menos ${group.minSelectable || 1} opción(es) en "${group.name}"`;
          this.comboValidationError.set(msg);
          this.showNotification('error', msg);
          return;
        }
        if (group.maxSelectable && countInGroup > group.maxSelectable) {
          const msg = `Puedes seleccionar como máximo ${group.maxSelectable} opción(es) en "${group.name}"`;
          this.comboValidationError.set(msg);
          this.showNotification('error', msg);
          return;
        }
      }
    }

    if (comboModifiers.length > 0) {
      noteParts.push(`Extras: ${comboModifiers.map((m) => m.modifierName).join(', ')}`);
    }

    const summaryNotes = noteParts.length > 0 ? noteParts.join(' · ') : undefined;
    const dailyMenuId = this.shiftMenu()?.menuId ?? null;

    if (comboModifiers.length === 0) {
      this.posService.addComboToCart(combo, 1, componentIds, summaryNotes, orderSelections, dailyMenuId);
    } else {
      this.addComboWithModifiersToCart(combo, componentIds, summaryNotes, orderSelections, dailyMenuId, comboModifiers);
    }

    this.comboValidationError.set(null);
    this.showComboModal.set(false);
    this.selectedCombo.set(null);
    this.selectedComboModifiers.set([]);
    this.showNotification('success', `Combo "${combo.name}" personalizado agregado`);
  }

  private addComboWithModifiersToCart(
    combo: ComboDto,
    componentIds: string[],
    summaryNotes: string | undefined,
    selections: OrderItemSelectionRequest[],
    dailyMenuId: string | null,
    modifiers: SelectedModifierRequest[]
  ): void {
    const defaultDishId =
      combo.items.find((i) => i.defaultDishId)?.defaultDishId ||
      combo.items[0]?.options?.[0]?.dishId ||
      combo.id;
    const extraSelectionPrice = selections.reduce((sum, s) => sum + (s.priceAdjustment ?? 0), 0);
    const modPrice = modifiers.reduce((sum, m) => sum + (m.additionalPrice ?? m.unitPrice ?? 0), 0);
    const unitPrice = Number((combo.basePrice + extraSelectionPrice + modPrice).toFixed(2));
    const effectiveNotes = summaryNotes || `Pack: ${combo.name}`;
    const cleanSelections = selections.length > 0 ? selections : undefined;

    const comboItem: CartItem = {
      dishId: defaultDishId,
      code: combo.code,
      name: combo.name,
      unitPrice,
      quantity: 1,
      subtotal: unitPrice,
      notes: effectiveNotes,
      comboId: combo.id,
      dailyMenuId,
      componentDishIds: componentIds,
      selections: cleanSelections,
      isCombo: true,
      selectedModifiers: modifiers,
    };

    const selKey = cleanSelections
      ? cleanSelections.map((s) => `${s.slotLabel}:${s.selectedDishId}:${s.quantity}`).join('|')
      : '';
    const modKey = modifiers.map((m) => m.modifierId).sort().join('|');

    this.posService.cartItems.update((items) => {
      const idx = items.findIndex((i) => {
        const iSelKey = i.selections
          ? i.selections.map((s) => `${s.slotLabel}:${s.selectedDishId}:${s.quantity}`).join('|')
          : '';
        const iModKey = (i.selectedModifiers || []).map((m) => m.modifierId).sort().join('|');
        return i.comboId === combo.id && i.notes === effectiveNotes && iSelKey === selKey && iModKey === modKey;
      });
      if (idx >= 0) {
        const existing = items[idx];
        const qty = existing.quantity + 1;
        const copy = [...items];
        copy[idx] = { ...existing, quantity: qty, subtotal: Number((qty * existing.unitPrice).toFixed(2)) };
        return copy;
      }
      return [...items, comboItem];
    });
  }

  closeComboModal(): void {
    this.comboValidationError.set(null);
    this.selectedComboModifiers.set([]);
    this.showComboModal.set(false);
    this.selectedCombo.set(null);
  }

  selectCategory(catId: string): void {
    this.selectedCategoryId.set(catId);
  }

  setCatalogViewMode(mode: 'grid' | 'compact' | 'list'): void {
    this.catalogViewMode.set(mode);
    const branchId = this.branchContextService.activeBranchId() || this.authService.currentUser()?.branchId || 'default';
    try {
      localStorage.setItem(`pos_catalog_view_mode_${branchId}`, mode);
    } catch {
      // ignore
    }
  }

  onImgError(prod: CachedProduct): void {
    this.failedImageIds.update((set) => {
      const next = new Set(set);
      next.add(prod.id);
      return next;
    });
  }

  hasImageError(prod: CachedProduct): boolean {
    return this.failedImageIds().has(prod.id);
  }

  getDishThematicIcon(prod: CachedProduct): string {
    const cat = this.posService.categories().find((c) => c.id === prod.categoryId);
    return this.mapCategoryIcon(cat?.icon);
  }

  openMobileCart(): void {
    this.isMobileCartOpen.set(true);
  }

  closeMobileCart(): void {
    this.isMobileCartOpen.set(false);
  }

  openCheckout(): void {
    this.isMobileCartOpen.set(false);
    this.openCheckoutModal();
  }

  addToCart(prod: CachedProduct): void {
    if (!this.financeService.hasOpenShift()) {
      this.showNotification('warning', '🔴 Caja Cerrada — Debes abrir un turno para comenzar a vender');
      return;
    }
    if (prod.isSoldOut || (prod.quota !== undefined && prod.quota !== null && prod.quota <= 0)) {
      this.showNotification('error', `El plato "${prod.name}" está AGOTADO en este turno`);
      return;
    }
    if (!prod.isAvailable) {
      this.showNotification('warning', `El plato "${prod.name}" no está disponible`);
      return;
    }
    if (prod.modifierGroups && prod.modifierGroups.length > 0) {
      this.selectedDishForModifiers.set(prod);
      this.selectedModifiers.set([]);
      this.itemKitchenNotes.set('');
      this.showModifierModal.set(true);
      return;
    }
    this.posService.addToCart(prod);
  }

  toggleModifier(mod: ModifierDto): void {
    this.selectedModifiers.update((current) => {
      const exists = current.some((m) => m.modifierId === mod.id);
      if (exists) {
        return current.filter((m) => m.modifierId !== mod.id);
      } else {
        return [
          ...current,
          {
            modifierId: mod.id,
            modifierName: mod.name,
            name: mod.name,
            additionalPrice: mod.additionalPrice,
            unitPrice: mod.additionalPrice,
            ingredientId: mod.ingredientId,
            quantityConsumed: mod.quantityConsumed,
          },
        ];
      }
    });
  }

  isModifierSelected(modId: string): boolean {
    return this.selectedModifiers().some((m) => m.modifierId === modId);
  }

  confirmModifierSelection(): void {
    const dish = this.selectedDishForModifiers();
    if (!dish) return;

    if (dish.modifierGroups) {
      for (const group of dish.modifierGroups) {
        const countInGroup = this.selectedModifiers().filter((m) =>
          group.modifiers.some((gm) => gm.id === m.modifierId)
        ).length;
        if (group.isRequired && countInGroup < (group.minSelectable || 1)) {
          this.showNotification(
            'error',
            `Debes seleccionar al menos ${group.minSelectable || 1} opción(es) en "${group.name}"`
          );
          return;
        }
        if (group.maxSelectable && countInGroup > group.maxSelectable) {
          this.showNotification(
            'error',
            `Puedes seleccionar como máximo ${group.maxSelectable} opción(es) en "${group.name}"`
          );
          return;
        }
      }
    }

    const kitchenNote = this.itemKitchenNotes()?.trim() || undefined;
    this.posService.addToCart(dish, 1, kitchenNote, this.selectedModifiers());
    this.closeModifierModal();
    this.showNotification('success', `"${dish.name}" con extras agregado al pedido`);
  }

  closeModifierModal(): void {
    this.showModifierModal.set(false);
    this.selectedDishForModifiers.set(null);
    this.selectedModifiers.set([]);
    this.itemKitchenNotes.set('');
  }

  updateQuantity(dishId: string, delta: number, index?: number): void {
    if (!this.financeService.hasOpenShift()) return;
    this.posService.updateQuantity(dishId, delta, index);
  }

  removeFromCart(dishId: string, index?: number): void {
    if (!this.financeService.hasOpenShift()) return;
    this.posService.removeFromCart(dishId, index);
  }

  clearCart(): void {
    if (!this.financeService.hasOpenShift()) return;
    this.posService.clearCart();
  }

  setOrderType(type: OrderType): void {
    if (type === 'SCHEDULED_PICKUP' && !this.allowScheduledPickup()) {
      this.showNotification('warning', 'Recogida programada deshabilitada por configuración de la sucursal.');
      return;
    }

    this.hasManuallySelectedOrderType = true;
    this.selectedOrderType.set(type);

    if (type === 'DELIVERY') {
      this.hasManuallyEditedDeliveryFee = false;
      this.deliveryFee.set(this.deliveryFeeEnabled() ? this.deliveryFeeDefault() : 0);
    } else {
      this.hasManuallyEditedDeliveryFee = false;
      this.deliveryFee.set(0);
    }

    if (this.showCheckoutModal() && this.selectedPaymentMethod() === 'CASH') {
      this.setExactAmount();
    }
  }

  onDeliveryFeeChange(fee: number | null): void {
    this.hasManuallyEditedDeliveryFee = true;
    const validFee = fee == null || isNaN(fee) || fee < 0 ? 0 : Number(fee);
    this.deliveryFee.set(validFee);
    if (this.selectedPaymentMethod() === 'CASH') {
      this.setExactAmount();
    }
  }

  openCheckoutModal(): void {
    if (!this.financeService.hasOpenShift()) {
      this.showNotification('warning', '🔴 Caja Cerrada — Debes abrir un turno para comenzar a vender');
      return;
    }
    if (this.posService.cartItems().length === 0) return;
    this.isMobileCartOpen.set(false);
    this.selectedPaymentMethod.set('CASH');
    this.receivedAmount.set(this.cartTotalWithDeliveryFee());
    this.orderNotes.set('');
    this.showCheckoutModal.set(true);
  }

  closeCheckoutModal(): void {
    this.showCheckoutModal.set(false);
  }

  setExactAmount(): void {
    this.receivedAmount.set(this.cartTotalWithDeliveryFee());
  }

  addQuickCash(amount: number): void {
    const current = this.receivedAmount() || 0;
    this.receivedAmount.set(Number((current + amount).toFixed(2)));
  }

  async confirmCheckout(): Promise<void> {
    if (!this.financeService.hasOpenShift()) {
      this.showNotification('error', 'Caja cerrada: No se pueden registrar ventas sin un turno activo');
      return;
    }
    if (this.selectedOrderType() === 'DELIVERY' && !this.deliveryAddress().trim()) {
      this.showNotification('warning', '⚠️ La dirección de entrega es obligatoria para pedidos de Delivery');
      return;
    }
    if (!this.isPaymentValid() || this.isSubmitting()) {
      return;
    }

    this.isSubmitting.set(true);
    const paidBeforeCheckout = this.receivedAmount();
    const expectedTotalBeforeCheckout = this.cartTotalWithDeliveryFee();
    try {
      const branchId = this.branchContextService.activeBranchId() || this.authService.currentUser()?.branchId || undefined;
      const cashShiftId = this.financeService.currentShift()?.id || null;

      const order = await this.posService.checkout(
        this.selectedPaymentMethod(),
        this.orderNotes(),
        branchId,
        cashShiftId,
        this.selectedOrderType(),
        this.customerName(),
        this.customerPhone(),
        this.deliveryAddress(),
        this.deliveryFee(),
        this.deliveryNotes()
      );

      const finalTotal = order.totalAmount ?? expectedTotalBeforeCheckout;
      this.ticketReceivedAmount.set(paidBeforeCheckout);
      this.ticketChangeAmount.set(Math.max(0, Number((paidBeforeCheckout - finalTotal).toFixed(2))));
      this.fallbackTicketDate.set(order.createdAt || new Date().toISOString());
      this.lastOrder.set(order);
      this.showCheckoutModal.set(false);
      this.showTicketModal.set(true);

      if (order.ticketNumber.startsWith('LOCAL-')) {
        this.showNotification('warning', `Pedido guardado localmente (${order.ticketNumber}). Se sincronizará al volver la conexión.`);
        if (typeof this.posService.activeShiftMenu === 'function') {
          const updatedLocalMenu = this.posService.activeShiftMenu();
          if (updatedLocalMenu) {
            this.shiftMenu.set(updatedLocalMenu);
          }
        }
      } else {
        this.showNotification('success', `Pedido ${order.ticketNumber} registrado y pagado con éxito.`);
        if (cashShiftId && this.shiftMenu()) {
          this.loadShiftMenu(cashShiftId);
        }
      }
    } catch (err: unknown) {
      const errorMsg = err instanceof Error ? err.message : 'Error al procesar el cobro';
      this.showNotification('error', errorMsg);
      const shiftId = this.financeService.currentShift()?.id;
      if (shiftId) {
        this.loadShiftMenu(shiftId);
      }
    } finally {
      this.isSubmitting.set(false);
    }
  }

  closeTicketModal(): void {
    this.showTicketModal.set(false);
    this.lastOrder.set(null);
  }

  loadReceiptTemplates(): void {
    if (!this.reportingService) return;
    const branchId = this.branchContextService.activeBranchId() || this.authService.currentUser()?.branchId;
    this.reportingService.getTemplates('POS', 'SALES_RECEIPT').subscribe({
      next: (templates) => {
        const activeTemplates = (templates || []).filter((t) => t.isActive);
        this.availableReceiptTemplates.set(activeTemplates);
        this.reportingService?.resolveTemplate('POS', 'SALES_RECEIPT', branchId || undefined).subscribe({
          next: (defaultTpl) => {
            if (defaultTpl) {
              this.selectedReceiptTemplateId.set(defaultTpl.id);
            } else if (activeTemplates.length > 0) {
              this.selectedReceiptTemplateId.set(activeTemplates[0].id);
            }
          },
          error: () => {
            if (activeTemplates.length > 0) {
              this.selectedReceiptTemplateId.set(activeTemplates[0].id);
            }
          },
        });
      },
      error: () => {
        this.reportingService?.resolveTemplate('POS', 'SALES_RECEIPT', branchId || undefined).subscribe({
          next: (tpl) => {
            if (tpl) {
              this.availableReceiptTemplates.set([tpl]);
              this.selectedReceiptTemplateId.set(tpl.id);
            }
          },
        });
      },
    });
  }

  async printTicket(): Promise<void> {
    const order = this.lastOrder();
    if (!order) {
      this.showNotification('warning', 'No hay comprobante disponible para imprimir.');
      return;
    }

    try {
      this.isPrintingReceipt.set(true);

      let template: ReportTemplate | undefined;
      const selectedId = this.selectedReceiptTemplateId();
      if (selectedId) {
        template = this.availableReceiptTemplates().find((t) => t.id === selectedId);
      }

      if (!template && this.reportingService) {
        const branchId = this.branchContextService.activeBranchId() || this.authService.currentUser()?.branchId || undefined;
        try {
          template = await firstValueFrom(
            this.reportingService.resolveTemplate('POS', 'SALES_RECEIPT', branchId)
          );
        } catch {
          template = FALLBACK_POS_RECEIPT_TEMPLATE;
        }
      }

      if (!template) {
        template = FALLBACK_POS_RECEIPT_TEMPLATE;
      }

      const brandName = this.platformBrandingService?.brandName() || 'Tecton';
      const companyName = this.authService.currentUser()?.tenantSlug || undefined;
      const branchName = this.branchContextService.activeBranch()?.name;
      const cashierName = this.authService.currentUser()?.fullName || this.authService.currentUser()?.username || order.cashierName;

      const printData = this.reportPrintService.buildSalesReceiptData(order, {
        brandName,
        companyName,
        branchName,
        cashierName,
      });

      await this.reportPrintService.printReceipt(template, printData);
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : 'Error al imprimir comprobante.';
      this.showNotification('error', msg);
    } finally {
      this.isPrintingReceipt.set(false);
    }
  }

  async syncNow(): Promise<void> {
    if (this.posService.isSyncing() || !this.posService.isOnline()) {
      return;
    }

    try {
      const res = await this.posService.syncPendingOrders();
      if (res && res.totalProcessed > 0) {
        this.showNotification('success', `Se sincronizaron ${res.totalProcessed} órdenes pendientes con el servidor.`);
      } else {
        this.showNotification('info', 'No hay pedidos pendientes de sincronización.');
      }
    } catch {
      this.showNotification('error', 'Fallo al sincronizar con el servidor central.');
    }
  }

  async clearOfflineOrdersQueue(): Promise<void> {
    try {
      await this.posService.clearOfflineOrdersQueue();
      this.showNotification('info', 'Cola de órdenes locales limpiada');
    } catch {
      this.showNotification('error', 'No se pudo limpiar la cola local');
    }
  }

  // =========================================================================
  // GESTIÓN DE DESCUENTOS GRANULARES Y PRECIO LIBRE (TASK-714 / TASK-715)
  // =========================================================================

  getItemBaseCost(dishId: string): number | null {
    if (typeof this.posService.catalogBaseCosts !== 'function') return null;
    const costs = this.posService.catalogBaseCosts();
    return costs ? (costs[dishId] ?? null) : null;
  }

  isOverrideBelowCost(dishId: string, price: number): boolean {
    const baseCost = this.getItemBaseCost(dishId);
    return baseCost !== null && price < baseCost;
  }

  openItemDiscountModal(index: number): void {
    const item = this.posService.cartItems()[index];
    if (!item) return;
    this.selectedItemIndexForDiscount.set(index);
    this.itemDiscountType.set(item.discountType === 'FIXED' ? 'FIXED' : 'PERCENTAGE');
    this.itemDiscountValue.set(item.discountValue || 0);
    this.showItemDiscountModal.set(true);
  }

  confirmItemDiscount(): void {
    const idx = this.selectedItemIndexForDiscount();
    if (idx !== null && idx >= 0) {
      const type = this.itemDiscountType();
      const val = Math.max(0, this.itemDiscountValue());
      this.posService.setItemDiscount(idx, type, val);
    }
    this.closeItemDiscountModal();
  }

  removeItemDiscount(index?: number): void {
    const idx = index !== undefined ? index : this.selectedItemIndexForDiscount();
    if (idx !== null && idx >= 0) {
      this.posService.setItemDiscount(idx, 'NONE', 0);
    }
    this.closeItemDiscountModal();
  }

  closeItemDiscountModal(): void {
    this.showItemDiscountModal.set(false);
    this.selectedItemIndexForDiscount.set(null);
  }

  openItemPriceOverrideModal(index: number): void {
    const item = this.posService.cartItems()[index];
    if (!item) return;
    this.selectedItemIndexForOverride.set(index);
    this.overridePriceInput.set(item.unitPrice);
    this.showItemPriceOverrideModal.set(true);
  }

  confirmItemPriceOverride(): void {
    const idx = this.selectedItemIndexForOverride();
    if (idx !== null && idx >= 0) {
      const price = Math.max(0, this.overridePriceInput());
      this.posService.overrideItemPrice(idx, price);
    }
    this.closeItemPriceOverrideModal();
  }

  resetItemPriceOverride(index?: number): void {
    const idx = index !== undefined ? index : this.selectedItemIndexForOverride();
    if (idx !== null && idx >= 0) {
      this.posService.overrideItemPrice(idx, null);
    }
    this.closeItemPriceOverrideModal();
  }

  closeItemPriceOverrideModal(): void {
    this.showItemPriceOverrideModal.set(false);
    this.selectedItemIndexForOverride.set(null);
  }

  openOrderDiscountModal(): void {
    const currentType = this.posService.orderDiscountType();
    this.orderDiscountTypeInput.set(currentType === 'FIXED' ? 'FIXED' : 'PERCENTAGE');
    this.orderDiscountValueInput.set(this.posService.orderDiscountValue() || 0);
    this.showOrderDiscountModal.set(true);
  }

  confirmOrderDiscount(): void {
    const type = this.orderDiscountTypeInput();
    const val = Math.max(0, this.orderDiscountValueInput());
    this.posService.setOrderDiscount(type, val);
    this.closeOrderDiscountModal();
  }

  removeOrderDiscount(): void {
    this.posService.setOrderDiscount('NONE', 0);
    this.closeOrderDiscountModal();
  }

  closeOrderDiscountModal(): void {
    this.showOrderDiscountModal.set(false);
  }

  openPricingRulesModal(): void {
    const branchId = this.branchContextService.activeBranchId() || this.authService.currentUser()?.branchId;
    void this.posService.loadPricingRules(branchId || undefined);
    this.showCreateRuleForm.set(false);
    this.showPricingRulesModal.set(true);
  }

  closePricingRulesModal(): void {
    this.showPricingRulesModal.set(false);
    this.showCreateRuleForm.set(false);
  }

  togglePricingRule(rule: PricingRuleDto): void {
    this.posService.togglePricingRule(rule.id).subscribe({
      next: (updated) => {
        const branchId = this.branchContextService.activeBranchId() || this.authService.currentUser()?.branchId;
        void this.posService.loadPricingRules(branchId || undefined);
        this.showNotification('success', `Regla "${updated.name}" ${updated.isActive ? 'activada' : 'desactivada'}`);
      },
      error: () => {
        this.showNotification('error', 'Error al alternar estado de la regla');
      },
    });
  }

  deletePricingRule(ruleId: string): void {
    if (!confirm('¿Estás seguro de eliminar esta regla de precios?')) return;
    this.posService.deletePricingRule(ruleId).subscribe({
      next: () => {
        const branchId = this.branchContextService.activeBranchId() || this.authService.currentUser()?.branchId;
        void this.posService.loadPricingRules(branchId || undefined);
        this.showNotification('success', 'Regla de precios eliminada');
      },
      error: () => {
        this.showNotification('error', 'Error al eliminar la regla');
      },
    });
  }

  savePricingRuleSubmit(): void {
    const name = this.newRuleName().trim();
    if (!name) {
      this.showNotification('warning', 'El nombre de la regla es obligatorio');
      return;
    }
    const val = this.newRuleDiscountValue();
    if (val <= 0) {
      this.showNotification('warning', 'El valor del descuento debe ser mayor a 0');
      return;
    }

    const branchId = this.branchContextService.activeBranchId() || this.authService.currentUser()?.branchId || null;
    const ruleType = this.newRuleType();
    const conditions: Record<string, unknown> = {};

    if (ruleType === 'ORDER_SUBTOTAL_THRESHOLD') {
      conditions['minSubtotal'] = this.newRuleMinSubtotal();
    } else if (ruleType === 'QUANTITY_THRESHOLD') {
      conditions['minQuantity'] = this.newRuleMinQuantity();
      if (this.newRuleSelectedDishIds().length > 0) {
        conditions['productIds'] = this.newRuleSelectedDishIds();
      }
    } else if (ruleType === 'PRODUCT_COMBINATION') {
      if (this.newRuleSelectedDishIds().length === 0) {
        this.showNotification('warning', 'Selecciona al menos un producto para la combinación');
        return;
      }
      conditions['productIds'] = this.newRuleSelectedDishIds();
    }

    const request: CreatePricingRuleRequest = {
      branchId,
      name,
      description: this.newRuleDescription().trim() || null,
      ruleType,
      conditionsJson: JSON.stringify(conditions),
      discountType: this.newRuleDiscountType(),
      discountValue: val,
      targetScope: this.newRuleTargetScope(),
      autoApply: this.newRuleAutoApply(),
      startDate: this.newRuleStartDate() || null,
      endDate: this.newRuleEndDate() || null,
      startTime: this.newRuleStartTime() ? `${this.newRuleStartTime()}:00` : null,
      endTime: this.newRuleEndTime() ? `${this.newRuleEndTime()}:00` : null,
      isActive: true,
    };

    this.isSavingRule.set(true);
    this.posService.createPricingRule(request).subscribe({
      next: (created) => {
        this.isSavingRule.set(false);
        this.showCreateRuleForm.set(false);
        this.newRuleName.set('');
        this.newRuleDescription.set('');
        this.newRuleSelectedDishIds.set([]);
        void this.posService.loadPricingRules(branchId || undefined);
        this.showNotification('success', `Regla "${created.name}" creada exitosamente`);
      },
      error: (err) => {
        this.isSavingRule.set(false);
        this.showNotification('error', err.error?.detail || err.error?.message || 'Error al guardar la regla');
      },
    });
  }

  private showNotification(
    type: 'success' | 'error' | 'warning' | 'info',
    message: string,
    skipPortalToast = false
  ): void {
    this.notification.set({ type, message });
    if (!skipPortalToast) {
      this.notificationService?.[type](message);
    }
    setTimeout(() => {
      this.notification.set(null);
    }, 4500);
  }
}
