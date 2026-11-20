import { Component, OnInit, inject, signal, computed, effect } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { PosService } from '../../core/services/pos.service';
import { AuthService } from '../../core/services/auth.service';
import { CatalogService } from '../../core/services/catalog.service';
import { BranchContextService } from '../../core/services/branch-context.service';
import { FinanceService } from '../../core/services/finance.service';
import { ConfigurationService } from '../../core/services/configuration.service';
import { resolveMediaUrl } from '../../core/config/runtime-env';
import {
  CachedProduct,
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
  DailyMenuDto,
  DailyMenuItemDto,
  ModifierDto,
  ShiftMenuDto,
  ShiftMenuItemDto,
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
  readonly resolveMediaUrl = resolveMediaUrl;

  getProductImageUrl(prod: { imageUrl?: string | null }): string | null {
    return resolveMediaUrl(prod.imageUrl);
  }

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

  // Plantillas de Menú para el Modal de Apertura de Turno
  readonly dailyMenuTemplates = signal<DailyMenuDto[]>([]);
  readonly selectedMenuTemplateId = signal<string>('');
  readonly customQuotasMap = signal<Record<string, number>>({});
  readonly selectedTemplateItems = signal<DailyMenuItemDto[]>([]);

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
      this.posService.pendingCount() > 0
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

  // Productos con cupos de menú del día mapeados reactivamente
  readonly effectiveProducts = computed<CachedProduct[]>(() => {
    const rawProducts = this.posService.products();
    const currentShiftMenu = this.shiftMenu();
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
        return {
          ...p,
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
  }

  initCatalogViewMode(): void {
    const branchId = this.branchContextService.activeBranchId() || this.authService.currentUser()?.branchId || 'default';
    const storageKey = `pos_catalog_view_mode_${branchId}`;
    try {
      const savedMode = localStorage.getItem(storageKey) as 'grid' | 'compact' | 'list' | null;
      if (savedMode && (savedMode === 'grid' || savedMode === 'compact' || savedMode === 'list')) {
        this.catalogViewMode.set(savedMode);
        return;
      }
    } catch {
      // ignore
    }

    // Consulta de parámetro pos.display_dish_images (ADR-0021 / PB-036)
    this.configurationService
      .loadParameters('BRANCH', 'POS', branchId === 'default' ? null : branchId)
      .subscribe({
        next: (params) => {
          const param = params.find((p) => p.key === 'pos.display_dish_images');
          if (param) {
            const isEnabled = param.effectiveValue === 'true' || param.defaultValue === 'true';
            this.catalogViewMode.set(isEnabled ? 'grid' : 'compact');
          }
        },
        error: () => {
          this.catalogViewMode.set('grid');
        },
      });
  }

  loadShiftMenu(shiftId: string): void {
    this.catalogService.getShiftMenu(shiftId).subscribe({
      next: (menu) => {
        this.shiftMenu.set(menu);
      },
      error: () => {
        this.shiftMenu.set(null);
      },
    });
    const branchId = this.branchContextService.activeBranchId() || this.authService.currentUser()?.branchId;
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

  openOpenShiftModal(): void {
    if (!this.canOpenShift()) {
      this.showNotification('warning', 'No tienes permisos para abrir turnos de caja');
      return;
    }
    this.initialCashInput.set(200);
    this.selectedMenuTemplateId.set('');
    this.customQuotasMap.set({});
    this.selectedTemplateItems.set([]);
    this.awaitingEmptyCatalogConfirm.set(false);

    const branchId = this.branchContextService.activeBranchId() || this.authService.currentUser()?.branchId;
    this.catalogService.getCurrentServiceSession?.(branchId || null).subscribe({
      next: (session) => this.activeBranchSession.set(session),
      error: () => this.activeBranchSession.set(null),
    });

    this.catalogService.getDailyMenus(branchId || undefined, true).subscribe({
      next: (templates) => {
        this.dailyMenuTemplates.set(templates || []);
      },
      error: () => {
        this.dailyMenuTemplates.set([]);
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
        quotas[item.dishId] = item.suggestedQuota || 20;
      }
      this.customQuotasMap.set(quotas);
    } else {
      this.selectedTemplateItems.set([]);
      this.customQuotasMap.set({});
    }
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
        this.showNotification('error', msg);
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

    this.catalogService.getCombos(branchId).subscribe({
      next: (c) => this.combos.set(c || []),
      error: () => {
        this.showNotification('info', 'No se pudieron sincronizar combos remotos');
      },
    });

    this.posService.loadActivePromotions(branchId || undefined).catch(() => {
      // Ignorar si falla la carga offline de promociones
    });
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

  onComboClicked(combo: ComboDto): void {
    if (!this.financeService.hasOpenShift()) {
      this.showNotification('warning', '🔴 Caja Cerrada — Debes abrir un turno para comenzar a vender');
      return;
    }

    const hasChoices = combo.items.some(
      (i) =>
        i.selectionSource === 'MENU_COURSE' ||
        (i.selectionSource === 'SPECIFIC_OPTIONS' && i.options.length > 0) ||
        (i.selectionMode === 'CHOICE' && i.options.length > 1)
    );
    if (!hasChoices) {
      this.posService.addComboToCart(combo);
      this.showNotification('success', `Combo "${combo.name}" agregado`);
      return;
    }

    const initialSelections: Record<string, string> = {};
    for (const item of combo.items) {
      const key = item.id || item.name;
      if (item.selectionSource === 'MENU_COURSE') {
        const choices = this.getComboItemChoices(item);
        const firstAvailable = choices.find((c) => !c.isSoldOut) || choices[0];
        if (firstAvailable) {
          initialSelections[key] = firstAvailable.dishId;
        }
      } else if (item.options.length > 0) {
        const defaultOpt = item.options.find((o) => o.isDefault) || item.options[0];
        initialSelections[key] = defaultOpt.dishId;
      }
    }
    this.comboValidationError.set(null);
    this.comboSelections.set(initialSelections);
    this.selectedCombo.set(combo);
    this.showComboModal.set(true);
  }

  setComboOption(itemId: string, dishId: string): void {
    this.comboValidationError.set(null);
    this.comboSelections.update((prev) => ({
      ...prev,
      [itemId]: dishId,
    }));
  }

  readonly selectedComboExtraPrice = computed(() => {
    const combo = this.selectedCombo();
    const selections = this.comboSelections();
    if (!combo) return 0;
    let extra = 0;
    for (const item of combo.items) {
      const key = item.id || item.name;
      const dishId = selections[key];
      const choice = this.getComboItemChoices(item).find((c) => c.dishId === dishId);
      if (choice?.priceAdjustment) {
        extra += choice.priceAdjustment;
      }
    }
    return Number(extra.toFixed(2));
  });

  confirmComboSelection(): void {
    const combo = this.selectedCombo();
    if (!combo) return;

    const selectionsMap = this.comboSelections();
    const componentIds: string[] = [];
    const orderSelections: OrderItemSelectionRequest[] = [];
    const noteParts: string[] = [];

    for (const item of combo.items) {
      const key = item.id || item.name;
      const choices = this.getComboItemChoices(item);

      if (item.selectionSource === 'MENU_COURSE' || (item.selectionMode === 'CHOICE' && choices.length > 0)) {
        const selectedDishId = selectionsMap[key];
        const chosen = choices.find((c) => c.dishId === selectedDishId);
        if (item.isRequired && (!selectedDishId || !chosen)) {
          const msg = `Debes seleccionar una opción para "${item.name}"`;
          this.comboValidationError.set(msg);
          this.showNotification('warning', msg);
          return;
        }
        if (chosen?.isSoldOut) {
          const msg = `La opción "${chosen.dishName}" está agotada`;
          this.comboValidationError.set(msg);
          this.showNotification('error', msg);
          return;
        }
        if (selectedDishId && chosen) {
          const qty = Math.max(1, item.quantity || 1);
          for (let q = 0; q < qty; q++) {
            componentIds.push(selectedDishId);
          }
          orderSelections.push({
            slotLabel: item.name,
            selectedDishId,
            selectedDishName: chosen.dishName,
            quantity: qty,
            priceAdjustment: chosen.priceAdjustment || 0,
          });
          noteParts.push(`${item.name}: ${chosen.dishName}`);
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

    const summaryNotes = noteParts.length > 0 ? noteParts.join(' · ') : undefined;
    const dailyMenuId = this.shiftMenu()?.menuId ?? null;

    this.posService.addComboToCart(combo, 1, componentIds, summaryNotes, orderSelections, dailyMenuId);
    this.comboValidationError.set(null);
    this.showComboModal.set(false);
    this.selectedCombo.set(null);
    this.showNotification('success', `Combo "${combo.name}" personalizado agregado`);
  }

  closeComboModal(): void {
    this.comboValidationError.set(null);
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
    this.selectedOrderType.set(type);
    if (type !== 'DELIVERY') {
      this.deliveryFee.set(0);
    }
    if (this.showCheckoutModal() && this.selectedPaymentMethod() === 'CASH') {
      this.setExactAmount();
    }
  }

  onDeliveryFeeChange(fee: number | null): void {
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

  printTicket(): void {
    if (typeof window !== 'undefined') {
      window.print();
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

  private showNotification(type: 'success' | 'error' | 'warning' | 'info', message: string): void {
    this.notification.set({ type, message });
    setTimeout(() => {
      this.notification.set(null);
    }, 4500);
  }
}
