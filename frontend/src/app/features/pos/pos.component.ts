import { Component, OnInit, inject, signal, computed, effect, untracked } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { DomSanitizer, SafeHtml } from '@angular/platform-browser';
import { ActivatedRoute, Router } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { PosService } from '../../core/services/pos.service';
import {
  buildComboDishDemand,
  computeCartDishDemand,
  computeLineDishDemand,
  resolveParameterizedQuota,
  validateDishQuotaAddition,
} from '../../core/services/pos-quota.utils';
import { AuthService } from '../../core/services/auth.service';
import { CatalogService } from '../../core/services/catalog.service';
import { BranchContextService } from '../../core/services/branch-context.service';
import { FinanceService } from '../../core/services/finance.service';
import { ConfigurationService } from '../../core/services/configuration.service';
import { NotificationService } from '../../core/services/notification.service';
import { PlatformBrandingService } from '../../core/services/platform-branding.service';
import { CustomerService } from '../../core/services/customer.service';
import { CompanyService } from '../../core/services/company.service';
import { PosFavoritesService } from '../../core/services/pos-favorites.service';
import { HeldCartEntry, PosHeldCartsService } from '../../core/services/pos-held-carts.service';
import { CustomerDirectoryItemDto } from '../../core/models/gym.models';
import { ReportPrintService, FALLBACK_POS_RECEIPT_TEMPLATE } from '../../core/reporting/report-print.service';
import { ReportingService } from '../../core/reporting/reporting.service';
import { ReportTemplate } from '../../core/reporting/reporting.models';
import { resolveMediaUrl } from '../../core/config/runtime-env';
import {
  CachedProduct,
  CartItem,
  OrderModeVisibility,
  OrderPaymentDto,
  PaymentMethod,
  OrderDto,
  OrderItemSelectionRequest,
  SelectedModifierRequest,
  OrderType,
} from '../../core/models/pos.models';
import {
  BranchServiceSessionDto,
  ComboDto,
  ComboItemDto,
  CourseType,
  CreateDailyMenuRequest,
  DailyMenuDto,
  ModifierDto,
  ModifierGroupDto,
  ShiftMenuDto,
  ShiftMenuItemDto,
  SuggestedMenuResponse,
} from '../../core/models/catalog.models';
import { BottomSheetComponent } from '../../shared/components/bottom-sheet/bottom-sheet.component';
import { IconComponent } from '../../shared/components/ui';

export type PosCatalogEntry =
  | { kind: 'COMBO'; id: string; code: string; name: string; sortOrder: number; combo: ComboDto }
  | { kind: 'PRODUCT'; id: string; code: string; name: string; sortOrder: number; product: CachedProduct };

export type PosFavoriteEntry =
  | {
      kind: 'COMBO';
      id: string;
      code: string;
      name: string;
      salePrice: number;
      isAvailable: boolean;
      isSoldOut: boolean;
      combo: ComboDto;
    }
  | {
      kind: 'PRODUCT';
      id: string;
      code: string;
      name: string;
      salePrice: number;
      isAvailable: boolean;
      isSoldOut: boolean;
      product: CachedProduct;
    };

@Component({
  selector: 'app-pos',
  standalone: true,
  imports: [CommonModule, FormsModule, BottomSheetComponent, IconComponent],
  templateUrl: './pos.component.html',
  host: {
    '(document:keydown.escape)': 'onEscapeKey()',
  },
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
  readonly companyService = inject(CompanyService, { optional: true });
  readonly customerService = inject(CustomerService, { optional: true });
  readonly posFavoritesService = inject(PosFavoritesService);
  readonly posHeldCartsService = inject(PosHeldCartsService);
  private readonly route = inject(ActivatedRoute, { optional: true });
  private readonly router = inject(Router, { optional: true });
  private readonly sanitizer = inject(DomSanitizer);
  readonly resolveMediaUrl = resolveMediaUrl;

  getProductImageUrl(prod: { imageUrl?: string | null }): string | null {
    return resolveMediaUrl(prod.imageUrl);
  }

  // Plantillas de Impresión de Comprobantes (PB-075 / TASK-716 / TASK-1019)
  readonly availableReceiptTemplates = signal<ReportTemplate[]>([]);
  readonly selectedReceiptTemplateId = signal<string>('');
  readonly isPrintingReceipt = signal<boolean>(false);
  readonly showExpandedReceiptModal = signal<boolean>(false);
  readonly activeReceiptTemplate = computed<ReportTemplate>(() => {
    const templates = this.availableReceiptTemplates();
    const selectedId = this.selectedReceiptTemplateId();
    if (selectedId) {
      const match = templates.find((t) => t.id === selectedId);
      if (match) return match;
    }
    return templates[0] || FALLBACK_POS_RECEIPT_TEMPLATE;
  });
  readonly isLetterReceiptPreview = computed<boolean>(
    () => this.activeReceiptTemplate().paperFormat === 'LETTER'
  );
  readonly receiptPreviewRawHtml = computed<string>(() => {
    const order = this.lastOrder();
    if (!order) return '';
    const template = this.activeReceiptTemplate();
    const company = this.companyService?.currentCompany?.() ?? null;
    const branch =
      typeof this.branchContextService.activeBranch === 'function'
        ? this.branchContextService.activeBranch()
        : null;
    const brandName = company?.legalName || this.platformBrandingService?.brandName() || 'Tecton';
    const companyName = company?.legalName || this.authService.currentUser()?.tenantSlug || undefined;
    const branchName = branch?.name;
    const cashier =
      this.authService.currentUser()?.fullName ||
      this.authService.currentUser()?.username ||
      order.cashierName;

    const printData = this.reportPrintService.buildSalesReceiptData(order, {
      brandName,
      companyName,
      branchName,
      cashierName: cashier,
      company,
      branch,
      amountTendered: this.ticketReceivedAmount() || undefined,
      changeAmount: this.ticketChangeAmount() || undefined,
    });
    return this.reportPrintService.buildFullHtmlDocument(template, printData);
  });
  readonly receiptPreviewSafeHtml = computed<SafeHtml>(() =>
    this.sanitizer.bypassSecurityTrustHtml(this.receiptPreviewRawHtml())
  );

  // Filtros y Búsqueda
  readonly searchQuery = signal<string>('');
  readonly selectedCategoryId = signal<string>('all');
  readonly combos = signal<ComboDto[]>([]);

  // Adaptabilidad Móvil y Selector Triple de Vista (TASK-506 / ADR-0021 / PB-036)
  readonly catalogViewMode = signal<'grid' | 'compact' | 'list'>('grid');
  readonly failedImageIds = signal<Set<string>>(new Set());
  readonly isMobileCartOpen = signal<boolean>(false);
  readonly showHeldCartsDrawer = signal<boolean>(false);
  readonly showOfflineQueueDrawer = signal<boolean>(false);
  readonly localOfflineOrders = computed(() =>
    typeof this.posService.pendingOrders === 'function' ? this.posService.pendingOrders() : []
  );
  readonly pendingCartRestore = signal<{ mode: 'held' | 'immediate'; entry: HeldCartEntry } | null>(null);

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
  readonly isMixedPaymentMode = signal<boolean>(false);
  readonly mixedPaymentLines = signal<{ paymentMethod: PaymentMethod; amount: number }[]>([]);
  readonly checkoutError = signal<string | null>(null);
  readonly orderNotes = signal<string>('');
  readonly selectedOrderType = signal<OrderType>('DINE_IN');
  readonly customerId = signal<string | null>(null);
  readonly customerName = signal<string>('');
  readonly customerSearchQuery = signal<string>('');
  readonly directoryCustomers = signal<CustomerDirectoryItemDto[]>([]);
  readonly filteredDirectoryCustomers = computed<CustomerDirectoryItemDto[]>(() => {
    const q = this.customerSearchQuery().trim().toLowerCase();
    const list = this.directoryCustomers();
    if (!q) return list.slice(0, 6);
    return list
      .filter(
        (c) =>
          c.fullName.toLowerCase().includes(q) ||
          (c.documentNumber ?? '').toLowerCase().includes(q)
      )
      .slice(0, 8);
  });
  readonly customerPhone = signal<string>('');
  readonly deliveryAddress = signal<string>('');
  readonly deliveryFee = signal<number>(0);
  readonly deliveryNotes = signal<string>('');
  readonly isSubmitting = signal<boolean>(false);

  // Parámetros operativos POS (TASK-711 / Configuración por Sucursal / ADR-0038)
  readonly allowScheduledPickup = signal<boolean>(true);
  readonly deliveryFeeEnabled = signal<boolean>(false);
  readonly deliveryFeeDefault = signal<number>(0);
  readonly orderModeVisibility = signal<OrderModeVisibility>('ALWAYS');
  readonly enabledOrderModes = signal<OrderType[]>([
    'DINE_IN',
    'TAKEOUT',
    'SCHEDULED_PICKUP',
    'DELIVERY',
  ]);
  readonly enabledPaymentMethods = signal<PaymentMethod[]>(['CASH', 'QR', 'CARD', 'TRANSFER']);
  readonly mixedPaymentEnabled = signal<boolean>(true);
  readonly canUseMixedPayment = computed<boolean>(
    () => this.mixedPaymentEnabled() && this.enabledPaymentMethods().length >= 2
  );
  readonly canAddMixedPaymentLine = computed<boolean>(
    () => this.mixedPaymentLines().length < this.enabledPaymentMethods().length
  );
  readonly mixedTenderedTotal = computed<number>(() =>
    Number(
      this.mixedPaymentLines()
        .reduce((sum, l) => sum + (Number.isFinite(l.amount) && l.amount > 0 ? l.amount : 0), 0)
        .toFixed(2)
    )
  );
  readonly mixedRemainingAmount = computed<number>(() =>
    Number((this.cartTotalWithDeliveryFee() - this.mixedTenderedTotal()).toFixed(2))
  );
  readonly mixedCashTendered = computed<number>(() =>
    Number(
      this.mixedPaymentLines()
        .filter((l) => l.paymentMethod === 'CASH')
        .reduce((sum, l) => sum + (Number.isFinite(l.amount) && l.amount > 0 ? l.amount : 0), 0)
        .toFixed(2)
    )
  );
  readonly rightPanelView = computed<'cart' | 'payment' | 'confirmation'>(() => {
    if (this.showTicketModal()) return 'confirmation';
    if (this.showCheckoutModal()) return 'payment';
    return 'cart';
  });
  readonly hasPhysicalItemsInCart = computed<boolean>(() =>
    this.posService.cartItems().some((item) => item.isCombo || item.itemType !== 'SERVICE')
  );
  readonly showOrderModeBar = computed<boolean>(() => {
    const vis = this.orderModeVisibility();
    if (vis === 'HIDDEN') return false;
    if (vis === 'PHYSICAL_ITEMS_ONLY') return this.hasPhysicalItemsInCart();
    return true;
  });
  private hasManuallySelectedOrderType = false;
  private hasManuallyEditedDeliveryFee = false;
  private lastParamBranchId: string | null | undefined = undefined;

  isOrderModeEnabled(mode: OrderType): boolean {
    if (mode === 'SCHEDULED_PICKUP' && !this.allowScheduledPickup()) {
      return false;
    }
    return this.enabledOrderModes().includes(mode);
  }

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

  // Menú del Día de Turno Activo y Jornada de Sucursal (ADR-0015 / TASK-634 / TASK-811)
  readonly shiftMenu = signal<ShiftMenuDto | null>(null);
  readonly activeBranchSession = signal<BranchServiceSessionDto | null>(null);
  readonly isDailyMenuRestricted = computed(() => {
    const sess = this.activeBranchSession();
    const shift = this.shiftMenu();
    if (!shift) return false;
    if (sess?.menuMode === 'FULL_CATALOG') return false;
    if (sess?.menuMode === 'DAILY_MENU') return true;
    return (shift.menuName || '').trim().toLowerCase() !== 'carta completa';
  });

  // Plantillas de Menú para el Modal de Apertura de Turno (PB-050 / PB-079)
  readonly dailyMenuTemplates = signal<DailyMenuDto[]>([]);
  readonly selectableCustomMenus = computed(() =>
    this.dailyMenuTemplates().filter((t) => !t.isFullCatalog)
  );
  readonly suggestedMenuResponse = signal<SuggestedMenuResponse | null>(null);
  readonly suggestedMenuId = computed(() => this.suggestedMenuResponse()?.suggestedMenu?.id ?? null);
  readonly selectedMenuTemplateId = signal<string>('');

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

  // Permiso para abrir turno de caja (ADMIN, SUPERADMIN o con permisos explícitos)
  readonly canOpenShift = computed(() => {
    const user = this.authService.currentUser();
    if (!user) return false;
    if (user.role === 'ADMIN_TENANT' || user.role === 'SUPERADMIN') return true;
    return this.authService.hasPrivilege(['finance:shifts', 'finance:shifts_supervisor']);
  });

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
    const products = this.effectiveProducts();
    const dailyOnly = this.isDailyMenuRestricted();
    const shift = this.shiftMenu();

    return products.filter((prod) => {
      if (prod.allowIndividualSale === false) {
        return false;
      }

      if (dailyOnly) {
        const inMenu = shift?.items?.some((i) => i.dishId === prod.id && i.allowIndividualSale !== false);
        if (!inMenu) return false;
      }

      const matchesCategory = catId === 'all' || prod.categoryId === catId;
      const matchesQuery =
        !query ||
        prod.name.toLowerCase().includes(query) ||
        prod.code.toLowerCase().includes(query);
      return matchesCategory && matchesQuery;
    });
  });

  // Combos filtrados reactivamente dentro de su categoría real
  readonly filteredCombos = computed(() => {
    const shift = this.shiftMenu();
    const dailyOnly = this.isDailyMenuRestricted();
    const sourceCombos = dailyOnly
      ? (shift?.combos || [])
      : this.combos();
    const catId = this.selectedCategoryId();
    const query = this.searchQuery().toLowerCase().trim();
    return sourceCombos.filter((c) => {
      const matchesCategory = catId === 'all' || c.categoryId === catId;
      const matchesQuery =
        !query || c.name.toLowerCase().includes(query) || c.code.toLowerCase().includes(query);
      return matchesCategory && matchesQuery;
    });
  });

  // Catálogo unificado ordenado por factor de prioridad (sortOrder ASC, name ASC)
  readonly orderedPosItems = computed<PosCatalogEntry[]>(() => {
    const comboEntries: PosCatalogEntry[] = this.filteredCombos().map((combo) => ({
      kind: 'COMBO',
      id: combo.id,
      code: combo.code,
      name: combo.name,
      sortOrder: combo.sortOrder ?? 0,
      combo,
    }));
    const productEntries: PosCatalogEntry[] = this.filteredProducts().map((product) => ({
      kind: 'PRODUCT',
      id: product.id,
      code: product.code,
      name: product.name,
      sortOrder: product.sortOrder ?? 100,
      product,
    }));
    return [...comboEntries, ...productEntries].sort(
      (a, b) => a.sortOrder - b.sortOrder || a.name.localeCompare(b.name)
    );
  });

  // Favoritos fijables por cajero (productos y combos) filtrados por Lista de Ventas activa (TASK-1005 / TASK-1054)
  readonly favoriteEntries = computed<PosFavoriteEntry[]>(() => {
    const favIds = this.posFavoritesService.favoriteIds();
    if (favIds.length === 0) {
      return [];
    }
    const products = this.effectiveProducts();
    const dailyOnly = this.isDailyMenuRestricted();
    const shift = this.shiftMenu();
    const activeCombos = dailyOnly ? (shift?.combos ?? []) : this.combos();
    const byId = new Map<string, PosFavoriteEntry>();

    for (const combo of activeCombos) {
      byId.set(combo.id, {
        kind: 'COMBO',
        id: combo.id,
        code: combo.code,
        name: combo.name,
        salePrice: combo.basePrice,
        isAvailable: combo.isActive !== false,
        isSoldOut: false,
        combo,
      });
    }

    for (const prod of products) {
      if (prod.allowIndividualSale === false) {
        continue;
      }
      if (dailyOnly) {
        const inMenu = shift?.items?.some(
          (i) => i.dishId === prod.id && i.allowIndividualSale !== false
        );
        if (!inMenu) {
          continue;
        }
      }
      byId.set(prod.id, {
        kind: 'PRODUCT',
        id: prod.id,
        code: prod.code,
        name: prod.name,
        salePrice: prod.salePrice,
        isAvailable: prod.isAvailable,
        isSoldOut: Boolean(prod.isSoldOut),
        product: prod,
      });
    }

    return favIds
      .map((id) => byId.get(id))
      .filter((entry): entry is PosFavoriteEntry => Boolean(entry));
  });

  readonly favoriteProducts = computed<CachedProduct[]>(() =>
    this.favoriteEntries()
      .filter((entry): entry is Extract<PosFavoriteEntry, { kind: 'PRODUCT' }> => entry.kind === 'PRODUCT')
      .map((entry) => entry.product)
  );

  openFavoriteEntry(entry: PosFavoriteEntry): void {
    if (entry.kind === 'COMBO') {
      this.onComboClicked(entry.combo);
      return;
    }
    this.addToCart(entry.product);
  }

  isFavorite(productId: string): boolean {
    return this.posFavoritesService.isFavorite(productId);
  }

  toggleFavorite(productId: string): void {
    const result = this.posFavoritesService.toggleFavorite(productId);
    if (result === 'limit_reached') {
      this.showNotification('warning', 'Puedes fijar un máximo de 5 productos en Favoritos.');
    }
  }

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
    const dailyOnly = this.isDailyMenuRestricted();
    const shift = this.shiftMenu();
    const allowedDishIds = dailyOnly && shift?.items
      ? new Set(shift.items.filter((i) => i.allowIndividualSale !== false).map((i) => i.dishId))
      : null;

    const products = this.effectiveProducts().filter((p) => {
      if (p.allowIndividualSale === false) return false;
      return !allowedDishIds || allowedDishIds.has(p.id);
    });
    const activeCombos = dailyOnly ? (shift?.combos ?? []) : this.combos();

    const allCount = products.length + activeCombos.length;
    const list = [
      { id: 'all', name: 'Todas', icon: '🍽️', count: allCount },
      ...cats
        .map((c) => ({
          id: c.id,
          name: c.name,
          icon: this.mapCategoryIcon(c.icon),
          count:
            products.filter((p) => p.categoryId === c.id).length +
            activeCombos.filter((cb) => cb.categoryId === c.id).length,
        }))
        .filter((c) => c.count > 0),
    ];
    return list;
  });

  // Calcula la cantidad demandada de un plato en el pedido actual (incluyendo líneas con extras y combos)
  getDishQuantityInCart(dishId: string): number {
    return computeCartDishDemand(this.posService.cartItems()).get(dishId) ?? 0;
  }

  private activeShiftMenuForQuota(): ShiftMenuDto | null {
    const serviceMenu =
      typeof (this.posService as { activeShiftMenu?: () => ShiftMenuDto | null }).activeShiftMenu === 'function'
        ? (this.posService as { activeShiftMenu: () => ShiftMenuDto | null }).activeShiftMenu()
        : null;
    return this.shiftMenu() ?? serviceMenu;
  }

  isProductQuotaReached(prod: CachedProduct): boolean {
    if (prod.isSoldOut) return true;
    if (prod.isUnlimited || prod.quota === undefined || prod.quota === null) return false;
    return prod.quota <= 0 || this.getDishQuantityInCart(prod.id) >= prod.quota;
  }

  isCartItemQuotaReached(item: CartItem): boolean {
    const deltaDemand = computeLineDishDemand(item, 1);
    const check = validateDishQuotaAddition(
      this.posService.cartItems(),
      deltaDemand,
      this.activeShiftMenuForQuota(),
      this.effectiveProducts()
    );
    return !check.ok;
  }

  // Reduce en 1 la cantidad de un plato o lo retira de la comanda
  decrementDishInCart(prod: CachedProduct): void {
    this.posService.updateQuantity(prod.id, -1);
  }

  // Cálculo de cambio / vuelto para pago en efectivo (simple o parte en efectivo de pago mixto)
  readonly changeAmount = computed(() => {
    const total = this.cartTotalWithDeliveryFee();
    if (this.isMixedPaymentMode()) {
      return Number(Math.max(0, this.mixedTenderedTotal() - total).toFixed(2));
    }
    const received = this.receivedAmount();
    return Number((received - total).toFixed(2));
  });

  // Validador de pago
  readonly isPaymentValid = computed(() => {
    const total = this.cartTotalWithDeliveryFee();
    if (total <= 0) return false;
    const enabled = this.enabledPaymentMethods();
    if (this.isMixedPaymentMode()) {
      if (!this.canUseMixedPayment()) return false;
      const lines = this.mixedPaymentLines();
      if (lines.length < 2) return false;
      const distinctMethods = new Set<PaymentMethod>();
      for (const line of lines) {
        if (!enabled.includes(line.paymentMethod)) return false;
        if (!Number.isFinite(line.amount) || line.amount <= 0) return false;
        distinctMethods.add(line.paymentMethod);
      }
      if (distinctMethods.size < 2) return false;
      const tendered = this.mixedTenderedTotal();
      if (tendered < total) return false;
      const overpayment = Number((tendered - total).toFixed(2));
      if (overpayment > 0 && overpayment >= this.mixedCashTendered()) {
        return false;
      }
      return true;
    }
    if (!enabled.includes(this.selectedPaymentMethod())) {
      return false;
    }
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

    effect(() => {
      const user = this.authService.currentUser();
      const branchId = this.branchContextService.activeBranchId() || user?.branchId;
      untracked(() => {
        this.posFavoritesService.setContext(user?.tenantId, branchId, user?.id);
        this.posHeldCartsService.setContext(user?.tenantId, branchId, user?.id);
      });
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

          const visibilityParam = findParam('pos.order_mode_visibility');
          const rawVis = (
            visibilityParam?.effectiveValue ??
            visibilityParam?.defaultValue ??
            'ALWAYS'
          ).toUpperCase();
          const resolvedVis: OrderModeVisibility =
            rawVis === 'HIDDEN' || rawVis === 'PHYSICAL_ITEMS_ONLY' ? rawVis : 'ALWAYS';
          this.orderModeVisibility.set(resolvedVis);

          const enabledModesParam = findParam('pos.enabled_order_modes');
          const rawModes =
            enabledModesParam?.effectiveValue ??
            enabledModesParam?.defaultValue ??
            'DINE_IN,TAKEOUT,SCHEDULED_PICKUP,DELIVERY';
          const validAllModes: OrderType[] = ['DINE_IN', 'TAKEOUT', 'SCHEDULED_PICKUP', 'DELIVERY'];
          const parsedModes = rawModes
            .split(',')
            .map((m) => m.trim().toUpperCase() as OrderType)
            .filter((m) => validAllModes.includes(m));
          const finalModes = parsedModes.length > 0 ? parsedModes : validAllModes;
          this.enabledOrderModes.set(finalModes);
          if (!finalModes.includes(this.selectedOrderType())) {
            this.selectedOrderType.set(finalModes[0]);
            this.deliveryFee.set(0);
          }

          const enabledPayParam = findParam('pos.enabled_payment_methods');
          const rawPayMethods =
            enabledPayParam?.effectiveValue ??
            enabledPayParam?.defaultValue ??
            'CASH,QR,CARD,TRANSFER';
          const allPayMethods: PaymentMethod[] = ['CASH', 'QR', 'CARD', 'TRANSFER'];
          const parsedPay = Array.from(
            new Set(
              rawPayMethods
                .split(',')
                .map((m) => m.trim().toUpperCase() as PaymentMethod)
                .filter((m) => allPayMethods.includes(m))
            )
          );
          const finalPayMethods = parsedPay.length > 0 ? parsedPay : allPayMethods;
          this.enabledPaymentMethods.set(finalPayMethods);
          if (!finalPayMethods.includes(this.selectedPaymentMethod())) {
            this.selectedPaymentMethod.set(finalPayMethods[0]);
          }

          const mixedParam = findParam('pos.mixed_payment_enabled');
          const mixedAllowed = mixedParam
            ? (mixedParam.effectiveValue ?? mixedParam.defaultValue ?? 'true').toLowerCase() === 'true'
            : true;
          this.mixedPaymentEnabled.set(mixedAllowed);
          if ((!mixedAllowed || finalPayMethods.length < 2) && this.isMixedPaymentMode()) {
            this.isMixedPaymentMode.set(false);
            this.mixedPaymentLines.set([]);
          }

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

  openOpenShiftModal(preselectedMenuId?: string): void {
    if (!this.canOpenShift()) {
      this.showNotification('warning', 'No tienes permisos para abrir turnos de caja');
      return;
    }
    this.initialCashInput.set(200);
    this.selectedMenuTemplateId.set(preselectedMenuId || '');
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
      this.quickMenuError.set('Agrega al menos un ítem del catálogo.');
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

    this.isOpeningShift.set(true);
    this.financeService.openShift({
      branchId,
      initialCash: amount,
      menuTemplateId: templateId,
      customQuotas: null,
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

    this.checkPendingImmediateCheckout();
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
      const isDailyRestricted = this.isDailyMenuRestricted() && shiftItems.length > 0;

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
        return 'Principal';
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
      const defaultDishId =
        combo.items.find((i) => i.defaultDishId)?.defaultDishId ||
        combo.items[0]?.options?.[0]?.dishId ||
        combo.id;
      const fixedIds = combo.items
        .map((i) => i.defaultDishId || i.options?.[0]?.dishId)
        .filter((id): id is string => !!id);
      const demand = buildComboDishDemand(defaultDishId, 1, undefined, fixedIds);
      const quotaCheck = validateDishQuotaAddition(
        this.posService.cartItems(),
        demand,
        this.activeShiftMenuForQuota(),
        this.effectiveProducts()
      );
      if (!quotaCheck.ok) {
        this.showNotification('error', quotaCheck.message);
        return;
      }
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
    const defaultDishId =
      combo.items.find((i) => i.defaultDishId)?.defaultDishId ||
      combo.items[0]?.options?.[0]?.dishId ||
      combo.id;
    const comboDemand = buildComboDishDemand(defaultDishId, 1, orderSelections, componentIds);
    const quotaCheck = validateDishQuotaAddition(
      this.posService.cartItems(),
      comboDemand,
      this.activeShiftMenuForQuota(),
      this.effectiveProducts()
    );
    if (!quotaCheck.ok) {
      this.comboValidationError.set(quotaCheck.message);
      this.showNotification('error', quotaCheck.message);
      return;
    }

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
    const quotaCheck = validateDishQuotaAddition(
      this.posService.cartItems(),
      new Map([[prod.id, 1]]),
      this.activeShiftMenuForQuota(),
      this.effectiveProducts()
    );
    if (!quotaCheck.ok) {
      this.showNotification('error', quotaCheck.message);
      return;
    }
    if (prod.isSoldOut || (prod.quota !== undefined && prod.quota !== null && prod.quota <= 0)) {
      this.showNotification('error', `El ítem "${prod.name}" está AGOTADO en este turno`);
      return;
    }
    if (!prod.isAvailable) {
      this.showNotification('warning', `El ítem "${prod.name}" no está disponible`);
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

    const quotaCheck = validateDishQuotaAddition(
      this.posService.cartItems(),
      new Map([[dish.id, 1]]),
      this.activeShiftMenuForQuota(),
      this.effectiveProducts()
    );
    if (!quotaCheck.ok) {
      this.showNotification('error', quotaCheck.message);
      return;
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
    if (delta > 0) {
      const items = this.posService.cartItems();
      const targetItem =
        index !== undefined && index >= 0 && index < items.length
          ? items[index]
          : items.find((i) => i.dishId === dishId);
      const demand = targetItem
        ? computeLineDishDemand(targetItem, delta)
        : new Map([[dishId, delta]]);
      const quotaCheck = validateDishQuotaAddition(
        items,
        demand,
        this.activeShiftMenuForQuota(),
        this.effectiveProducts()
      );
      if (!quotaCheck.ok) {
        this.showNotification('error', quotaCheck.message);
        return;
      }
    }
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

  parkCurrentCart(): void {
    const items = this.posService.cartItems();
    if (items.length === 0) return;

    const custName = this.customerName().trim();
    const custId = this.customerId();
    const label = custName
      ? `${custName} · ${items.length} ítem(s)`
      : `${items[0].name}${items.length > 1 ? ` +${items.length - 1}` : ''}`;

    this.posHeldCartsService.parkCart({
      label,
      source: 'POS',
      customer:
        custId || custName
          ? {
              id: custId || '',
              fullName: custName || 'Cliente',
              phone: this.customerPhone().trim() || null,
            }
          : null,
      items: items.map((i) => ({
        dishId: i.dishId,
        code: i.code,
        name: i.name,
        unitPrice: i.unitPrice,
        quantity: i.quantity,
        isCombo: i.isCombo,
        comboId: i.comboId,
        notes: i.notes,
        itemType: i.itemType,
      })),
      notes: this.orderNotes().trim() || undefined,
      orderType: this.selectedOrderType(),
    });

    this.posService.clearCart();
    this.customerId.set(null);
    this.customerName.set('');
    this.customerPhone.set('');
    this.orderNotes.set('');
    this.showNotification('info', 'Venta guardada en espera');
  }

  requestResumeHeldCart(entry: HeldCartEntry): void {
    this.showHeldCartsDrawer.set(false);
    if (this.posService.cartItems().length > 0) {
      this.pendingCartRestore.set({ mode: 'held', entry });
      return;
    }
    this.applyRestoredCart(entry, true);
  }

  discardHeldCart(id: string): void {
    this.posHeldCartsService.removeCart(id);
  }

  confirmOverwriteWithSaveCurrent(): void {
    const pending = this.pendingCartRestore();
    if (!pending) return;
    this.parkCurrentCart();
    this.pendingCartRestore.set(null);
    this.applyRestoredCart(pending.entry, pending.mode === 'held');
  }

  confirmOverwriteDiscardCurrent(): void {
    const pending = this.pendingCartRestore();
    if (!pending) return;
    this.posService.clearCart();
    this.customerId.set(null);
    this.customerName.set('');
    this.customerPhone.set('');
    this.orderNotes.set('');
    this.pendingCartRestore.set(null);
    this.applyRestoredCart(pending.entry, pending.mode === 'held');
  }

  cancelOverwriteRestore(): void {
    const pending = this.pendingCartRestore();
    if (pending?.mode === 'immediate') {
      this.posHeldCartsService.parkCart(pending.entry);
      this.showNotification('info', 'Venta entrante guardada en En Espera para no perderla');
    }
    this.pendingCartRestore.set(null);
  }

  private checkPendingImmediateCheckout(): void {
    const staged = this.posHeldCartsService.consumeImmediateCheckout();
    if (!staged) return;
    if (this.posService.cartItems().length > 0) {
      this.pendingCartRestore.set({ mode: 'immediate', entry: staged });
      return;
    }
    this.applyRestoredCart(staged, false);
  }

  private applyRestoredCart(entry: HeldCartEntry, removeFromHeld: boolean): void {
    if (entry.customer) {
      this.customerId.set(entry.customer.id || null);
      this.customerName.set(entry.customer.fullName || '');
      if (entry.customer.phone) {
        this.customerPhone.set(entry.customer.phone);
      }
    } else {
      this.customerId.set(null);
      this.customerName.set('');
    }
    if (entry.orderType) {
      this.selectedOrderType.set(entry.orderType);
    }
    if (entry.notes !== undefined) {
      this.orderNotes.set(entry.notes);
    }

    const effective = this.effectiveProducts();
    const rawProds = this.posService.products();
    const combos = this.combos();
    const shiftMenu = this.activeShiftMenuForQuota();
    const runningDemand = computeCartDishDemand(this.posService.cartItems());
    let quotaAdjusted = false;

    for (const item of entry.items) {
      if (item.isCombo) {
        const foundCombo = combos.find((c) => c.id === (item.comboId || item.dishId));
        if (foundCombo) {
          const defaultDishId =
            foundCombo.items.find((i) => i.defaultDishId)?.defaultDishId ||
            foundCombo.items[0]?.options?.[0]?.dishId ||
            foundCombo.id;
          const fixedIds = foundCombo.items
            .map((i) => i.defaultDishId || i.options?.[0]?.dishId)
            .filter((id): id is string => !!id);
          const unitDemand = buildComboDishDemand(defaultDishId, 1, undefined, fixedIds);
          let allowedComboQty = item.quantity;
          for (const [dId, perUnit] of unitDemand.entries()) {
            const quotaInfo = resolveParameterizedQuota(dId, shiftMenu, effective);
            if (!quotaInfo) continue;
            const used = runningDemand.get(dId) ?? 0;
            const maxUnits = Math.floor(Math.max(0, quotaInfo.maxQuota - used) / Math.max(1, perUnit));
            allowedComboQty = Math.min(allowedComboQty, maxUnits);
          }
          if (allowedComboQty < item.quantity) {
            quotaAdjusted = true;
          }
          if (allowedComboQty > 0) {
            this.posService.addComboToCart(foundCombo, allowedComboQty, undefined, item.notes);
            for (const [dId, perUnit] of unitDemand.entries()) {
              runningDemand.set(dId, (runningDemand.get(dId) ?? 0) + perUnit * allowedComboQty);
            }
          }
          continue;
        }
      }
      const foundProd =
        effective.find((p) => p.id === item.dishId) ||
        rawProds.find((p) => p.id === item.dishId);
      const targetProd: CachedProduct = foundProd ?? {
        id: item.dishId,
        categoryId: '',
        code: item.code || 'ITEM',
        name: item.name,
        salePrice: item.unitPrice,
        isAvailable: true,
        isUnlimited: true,
        itemType: item.itemType ?? 'SERVICE',
      };

      const quotaInfo = resolveParameterizedQuota(targetProd.id, shiftMenu, effective, targetProd);
      const used = runningDemand.get(targetProd.id) ?? 0;
      const remaining = quotaInfo ? Math.max(0, quotaInfo.maxQuota - used) : item.quantity;
      const allowedQty = Math.min(item.quantity, remaining);
      if (allowedQty < item.quantity) {
        quotaAdjusted = true;
      }
      if (allowedQty > 0) {
        this.posService.addToCart(targetProd, allowedQty, item.notes);
        runningDemand.set(targetProd.id, used + allowedQty);
      }
    }

    if (removeFromHeld) {
      this.posHeldCartsService.removeCart(entry.id);
    }
    if (quotaAdjusted) {
      this.showNotification('warning', 'Algunos ítems fueron ajustados al cupo disponible actual del turno.');
    } else {
      this.showNotification('success', `Pedido retomado: ${entry.customer?.fullName || entry.label}`);
    }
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
    const enabled = this.enabledPaymentMethods();
    const defaultMethod: PaymentMethod = enabled.includes('CASH') ? 'CASH' : (enabled[0] || 'CASH');
    this.isMixedPaymentMode.set(false);
    this.mixedPaymentLines.set([]);
    this.checkoutError.set(null);
    this.selectedPaymentMethod.set(defaultMethod);
    this.receivedAmount.set(this.cartTotalWithDeliveryFee());
    this.orderNotes.set('');
    this.loadDirectoryForCheckout();
    this.showCheckoutModal.set(true);
  }

  selectSinglePaymentMethod(method: PaymentMethod): void {
    if (!this.enabledPaymentMethods().includes(method)) {
      return;
    }
    this.isMixedPaymentMode.set(false);
    this.selectedPaymentMethod.set(method);
    if (method === 'CASH' && this.receivedAmount() < this.cartTotalWithDeliveryFee()) {
      this.receivedAmount.set(this.cartTotalWithDeliveryFee());
    }
  }

  toggleMixedPaymentMode(): void {
    if (!this.canUseMixedPayment()) {
      return;
    }
    if (this.isMixedPaymentMode()) {
      this.isMixedPaymentMode.set(false);
      this.mixedPaymentLines.set([]);
      return;
    }
    const enabled = this.enabledPaymentMethods();
    const first = enabled[0];
    const second = enabled[1];
    const total = this.cartTotalWithDeliveryFee();
    const half = Number((total / 2).toFixed(2));
    const rest = Number((total - half).toFixed(2));
    this.isMixedPaymentMode.set(true);
    this.mixedPaymentLines.set([
      { paymentMethod: first, amount: half },
      { paymentMethod: second, amount: rest },
    ]);
  }

  availablePaymentMethodsForLine(index: number): PaymentMethod[] {
    const lines = this.mixedPaymentLines();
    const usedPreviously = new Set(
      lines.slice(0, index).map((line) => line.paymentMethod)
    );
    return this.enabledPaymentMethods().filter((method) => !usedPreviously.has(method));
  }

  setMixedLineMethod(index: number, method: PaymentMethod): void {
    const enabled = this.enabledPaymentMethods();
    if (!enabled.includes(method)) {
      return;
    }
    this.mixedPaymentLines.update((lines) => {
      const usedPreviously = new Set(
        lines.slice(0, index).map((line) => line.paymentMethod)
      );
      if (usedPreviously.has(method)) {
        return lines;
      }

      const assigned = new Set(usedPreviously);
      assigned.add(method);

      return lines.map((line, i) => {
        if (i < index) {
          return line;
        }
        if (i === index) {
          return { ...line, paymentMethod: method };
        }
        if (!assigned.has(line.paymentMethod)) {
          assigned.add(line.paymentMethod);
          return line;
        }
        const fallback = enabled.find((candidate) => !assigned.has(candidate));
        if (fallback) {
          assigned.add(fallback);
          return { ...line, paymentMethod: fallback };
        }
        return line;
      });
    });
  }

  setMixedLineAmount(index: number, amount: number | null): void {
    const valid = amount == null || Number.isNaN(Number(amount)) || Number(amount) < 0
      ? 0
      : Number(Number(amount).toFixed(2));
    this.mixedPaymentLines.update((lines) =>
      lines.map((line, i) => (i === index ? { ...line, amount: valid } : line))
    );
  }

  addMixedPaymentLine(): void {
    const enabled = this.enabledPaymentMethods();
    const currentLines = this.mixedPaymentLines();
    if (enabled.length === 0 || currentLines.length >= enabled.length) {
      return;
    }
    const used = new Set(currentLines.map((l) => l.paymentMethod));
    const nextMethod = enabled.find((m) => !used.has(m));
    if (!nextMethod) {
      return;
    }
    const remaining = Math.max(0, this.mixedRemainingAmount());
    this.mixedPaymentLines.update((lines) => [
      ...lines,
      { paymentMethod: nextMethod, amount: remaining },
    ]);
  }

  removeMixedPaymentLine(index: number): void {
    if (this.mixedPaymentLines().length <= 2) {
      return;
    }
    this.mixedPaymentLines.update((lines) => lines.filter((_, i) => i !== index));
  }

  fillRemainingOnLine(index: number): void {
    const remaining = this.mixedRemainingAmount();
    this.mixedPaymentLines.update((lines) =>
      lines.map((line, i) =>
        i === index
          ? { ...line, amount: Number(Math.max(0, line.amount + remaining).toFixed(2)) }
          : line
      )
    );
  }

  getPaymentMethodLabel(method: string): string {
    switch (method?.toUpperCase()) {
      case 'CASH':
        return 'Efectivo';
      case 'QR':
        return 'Pago QR';
      case 'CARD':
        return 'Tarjeta';
      case 'TRANSFER':
        return 'Transferencia';
      case 'MIXED':
        return 'Pago Mixto';
      default:
        return method || 'Efectivo';
    }
  }

  getPaymentMethodShortLabel(method: string): string {
    switch (method?.toUpperCase()) {
      case 'CASH':
        return 'Efectivo';
      case 'QR':
        return 'QR';
      case 'CARD':
        return 'Tarjeta';
      case 'TRANSFER':
        return 'Transf.';
      default:
        return method;
    }
  }

  getPaymentMethodIcon(method: string): string {
    switch (method?.toUpperCase()) {
      case 'CASH':
        return '💵';
      case 'QR':
        return '📱';
      case 'CARD':
        return '💳';
      case 'TRANSFER':
        return '🏦';
      default:
        return '💰';
    }
  }

  private buildNormalizedMixedPayments(): OrderPaymentDto[] {
    const consolidated = new Map<PaymentMethod, number>();
    for (const line of this.mixedPaymentLines()) {
      if (line.amount > 0) {
        consolidated.set(
          line.paymentMethod,
          Number(((consolidated.get(line.paymentMethod) ?? 0) + line.amount).toFixed(2))
        );
      }
    }
    const total = this.cartTotalWithDeliveryFee();
    const sum = Array.from(consolidated.values()).reduce((a, b) => a + b, 0);
    const change = Number(Math.max(0, sum - total).toFixed(2));
    if (change > 0 && consolidated.has('CASH')) {
      const cashNet = Number(((consolidated.get('CASH') ?? 0) - change).toFixed(2));
      if (cashNet > 0) {
        consolidated.set('CASH', cashNet);
      } else {
        consolidated.delete('CASH');
      }
    }
    return Array.from(consolidated.entries()).map(([paymentMethod, amount]) => ({
      paymentMethod,
      amount,
    }));
  }

  private loadDirectoryForCheckout(): void {
    const user = this.authService.currentUser();
    const canReadCustomers =
      !!user &&
      (user.role === 'ADMIN_TENANT' ||
        user.role === 'SUPERADMIN' ||
        this.authService.hasPrivilege('customers:read'));
    if (!this.customerService || !canReadCustomers) {
      return;
    }
    this.customerService.loadDirectory().subscribe({
      next: (items) => this.directoryCustomers.set(items ?? []),
      error: () => {
        void this.customerService?.searchOfflineDirectory('').then((cached) => {
          this.directoryCustomers.set(cached);
        });
      },
    });
  }

  selectPosCustomer(customer: CustomerDirectoryItemDto): void {
    this.customerId.set(customer.id);
    this.customerName.set(customer.fullName);
    if (customer.phone && !this.customerPhone().trim()) {
      this.customerPhone.set(customer.phone);
    }
    this.customerSearchQuery.set('');
  }

  clearSelectedPosCustomer(): void {
    this.customerId.set(null);
  }

  onCustomerNameInput(value: string): void {
    this.customerName.set(value);
    if (this.customerId() && !value.trim()) {
      this.customerId.set(null);
    }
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

    this.checkoutError.set(null);
    this.isSubmitting.set(true);
    const isMixed = this.isMixedPaymentMode();
    const paidBeforeCheckout = isMixed ? this.mixedTenderedTotal() : this.receivedAmount();
    const expectedTotalBeforeCheckout = this.cartTotalWithDeliveryFee();
    try {
      const branchId = this.branchContextService.activeBranchId() || this.authService.currentUser()?.branchId || undefined;
      const cashShiftId = this.financeService.currentShift()?.id || null;

      const activeCustomerId = this.customerId();
      let order: OrderDto;
      if (isMixed) {
        const normalizedPayments = this.buildNormalizedMixedPayments();
        order = await this.posService.checkout(
          'MIXED',
          this.orderNotes(),
          branchId,
          cashShiftId,
          this.selectedOrderType(),
          this.customerName(),
          this.customerPhone(),
          this.deliveryAddress(),
          this.deliveryFee(),
          this.deliveryNotes(),
          activeCustomerId ?? null,
          normalizedPayments
        );
      } else {
        order = activeCustomerId
          ? await this.posService.checkout(
              this.selectedPaymentMethod(),
              this.orderNotes(),
              branchId,
              cashShiftId,
              this.selectedOrderType(),
              this.customerName(),
              this.customerPhone(),
              this.deliveryAddress(),
              this.deliveryFee(),
              this.deliveryNotes(),
              activeCustomerId
            )
          : await this.posService.checkout(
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
      }

      const finalTotal = order.totalAmount ?? expectedTotalBeforeCheckout;
      this.ticketReceivedAmount.set(paidBeforeCheckout);
      this.ticketChangeAmount.set(Math.max(0, Number((paidBeforeCheckout - finalTotal).toFixed(2))));
      this.fallbackTicketDate.set(order.createdAt || new Date().toISOString());
      this.lastOrder.set(order);
      this.showCheckoutModal.set(false);
      this.showTicketModal.set(true);
      this.showExpandedReceiptModal.set(false);
      this.customerId.set(null);
      this.customerName.set('');
      this.customerPhone.set('');
      this.orderNotes.set('');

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
      const errObj = err as { error?: { detail?: string; message?: string }; message?: string };
      const errorMsg =
        errObj?.error?.detail ||
        errObj?.error?.message ||
        errObj?.message ||
        'Error al procesar el cobro';
      this.checkoutError.set(errorMsg);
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
    this.showExpandedReceiptModal.set(false);
    this.showTicketModal.set(false);
    this.lastOrder.set(null);
    this.customerId.set(null);
  }

  onEscapeKey(): void {
    if (this.showExpandedReceiptModal()) {
      this.showExpandedReceiptModal.set(false);
      return;
    }
    if (this.showTicketModal()) {
      this.closeTicketModal();
    }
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

      const company = this.companyService?.currentCompany?.() ?? null;
      const branch =
        typeof this.branchContextService.activeBranch === 'function'
          ? this.branchContextService.activeBranch()
          : null;
      const brandName = company?.legalName || this.platformBrandingService?.brandName() || 'Tecton';
      const companyName = company?.legalName || this.authService.currentUser()?.tenantSlug || undefined;
      const branchName = branch?.name;
      const cashierName = this.authService.currentUser()?.fullName || this.authService.currentUser()?.username || order.cashierName;

      const printData = this.reportPrintService.buildSalesReceiptData(order, {
        brandName,
        companyName,
        branchName,
        cashierName,
        company,
        branch,
        amountTendered: this.ticketReceivedAmount() || undefined,
        changeAmount: this.ticketChangeAmount() || undefined,
      });

      const branchId = this.branchContextService.activeBranchId() || this.authService.currentUser()?.branchId || undefined;
      await this.reportPrintService.printReceipt(template, printData, branchId);

      if (order.id && !order.ticketNumber.startsWith('LOCAL-')) {
        if (typeof this.posService.recordOrderPrint === 'function') {
          try {
            const updated = await firstValueFrom(this.posService.recordOrderPrint(order.id));
            this.lastOrder.update((curr) =>
              curr && curr.id === order.id
                ? {
                    ...curr,
                    receiptPrintCount:
                      updated?.receiptPrintCount ?? (curr.receiptPrintCount ?? 0) + 1,
                    lastPrintedAt: updated?.lastPrintedAt ?? curr.lastPrintedAt ?? null,
                  }
                : curr
            );
          } catch {
            // Ignorar error de auditoría si se interrumpe conectividad durante la impresión
          }
        }
      }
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

  async discardFailedLocalOrder(localId?: number): Promise<void> {
    if (localId == null || typeof this.posService.deleteLocalOrder !== 'function') {
      return;
    }
    await this.posService.deleteLocalOrder(localId);
    this.showNotification('info', 'Registro fallido eliminado de la cola local.');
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
