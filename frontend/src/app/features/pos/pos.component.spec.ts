import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { PosComponent } from './pos.component';
import { PosService } from '../../core/services/pos.service';
import { AuthService } from '../../core/services/auth.service';
import { CatalogService } from '../../core/services/catalog.service';
import { BranchContextService } from '../../core/services/branch-context.service';
import { FinanceService } from '../../core/services/finance.service';
import { ConfigurationService } from '../../core/services/configuration.service';
import { PlatformBrandingService } from '../../core/services/platform-branding.service';
import { ReportingService } from '../../core/reporting/reporting.service';
import { FALLBACK_POS_RECEIPT_TEMPLATE } from '../../core/reporting/report-print.service';
import { signal } from '@angular/core';
import { of } from 'rxjs';
import { CachedCategory, CachedProduct, CartItem, OrderDto, PendingOrderEntity, PromotionDto, PricingRuleDto } from '../../core/models/pos.models';
import { ComboDto, ShiftMenuDto } from '../../core/models/catalog.models';
import { CashShiftDto } from '../../core/models/finance.models';

describe('PosComponent', () => {
  let component: PosComponent;
  let fixture: ComponentFixture<PosComponent>;
  let mockPosService: {
    isOnline: ReturnType<typeof signal<boolean>>;
    pendingCount: ReturnType<typeof signal<number>>;
    pendingOrders: ReturnType<typeof signal<PendingOrderEntity[]>>;
    cartItems: ReturnType<typeof signal<CartItem[]>>;
    isSyncing: ReturnType<typeof signal<boolean>>;
    isLoading: ReturnType<typeof signal<boolean>>;
    categories: ReturnType<typeof signal<CachedCategory[]>>;
    products: ReturnType<typeof signal<CachedProduct[]>>;
    activePromotions: ReturnType<typeof signal<PromotionDto[]>>;
    selectedPromotion: ReturnType<typeof signal<PromotionDto | null>>;
    effectivePromotion: ReturnType<typeof signal<PromotionDto | null>>;
    rawSubtotal: ReturnType<typeof signal<number>>;
    discountAmount: ReturnType<typeof signal<number>>;
    totalAmount: ReturnType<typeof signal<number>>;
    totalItemsCount: ReturnType<typeof signal<number>>;
    loadCatalog: ReturnType<typeof vi.fn>;
    loadActivePromotions: ReturnType<typeof vi.fn>;
    addToCart: ReturnType<typeof vi.fn>;
    addComboToCart: ReturnType<typeof vi.fn>;
    updateQuantity: ReturnType<typeof vi.fn>;
    removeFromCart: ReturnType<typeof vi.fn>;
    clearCart: ReturnType<typeof vi.fn>;
    checkout: ReturnType<typeof vi.fn>;
    recordOrderPrint: ReturnType<typeof vi.fn>;
    syncPendingOrders: ReturnType<typeof vi.fn>;
    deleteLocalOrder: ReturnType<typeof vi.fn>;
    pricingRules: ReturnType<typeof signal<PricingRuleDto[]>>;
    applicablePricingRules: ReturnType<typeof signal<PricingRuleDto[]>>;
    autoAppliedRules: ReturnType<typeof signal<{ ruleId: string; ruleName: string; discountAmount: number }[]>>;
    pendingRulesToConfirm: ReturnType<typeof signal<{ ruleId: string; ruleName: string; discountAmount: number }[]>>;
    catalogBaseCosts: ReturnType<typeof signal<Record<string, number>>>;
    itemDiscountsTotal: ReturnType<typeof signal<number>>;
    orderDiscountAmount: ReturnType<typeof signal<number>>;
    orderDiscountType: ReturnType<typeof signal<string>>;
    orderDiscountValue: ReturnType<typeof signal<number>>;
    loadPricingRules: ReturnType<typeof vi.fn>;
    loadCatalogBaseCosts: ReturnType<typeof vi.fn>;
    applyConditionalRule: ReturnType<typeof vi.fn>;
    dismissConditionalRule: ReturnType<typeof vi.fn>;
    setItemDiscount: ReturnType<typeof vi.fn>;
    overrideItemPrice: ReturnType<typeof vi.fn>;
    setOrderDiscount: ReturnType<typeof vi.fn>;
    togglePricingRule: ReturnType<typeof vi.fn>;
    deletePricingRule: ReturnType<typeof vi.fn>;
    createPricingRule: ReturnType<typeof vi.fn>;
  };
  let mockAuthService: {
    currentUser: ReturnType<typeof vi.fn>;
    hasPrivilege: ReturnType<typeof vi.fn>;
  };
  let mockCatalogService: {
    getCombos: ReturnType<typeof vi.fn>;
    getDailyMenus: ReturnType<typeof vi.fn>;
    getShiftMenu: ReturnType<typeof vi.fn>;
    getCurrentServiceSession: ReturnType<typeof vi.fn>;
    getSuggestedMenu: ReturnType<typeof vi.fn>;
    createDailyMenu: ReturnType<typeof vi.fn>;
  };
  let mockBranchContextService: {
    activeBranchId: ReturnType<typeof signal<string | null>>;
  };
  let mockFinanceService: {
    currentShift: ReturnType<typeof signal<CashShiftDto | null>>;
    hasOpenShift: ReturnType<typeof signal<boolean>>;
    isLoading: ReturnType<typeof signal<boolean>>;
    errorMessage: ReturnType<typeof signal<string | null>>;
    loadCurrentShift: ReturnType<typeof vi.fn>;
    openShift: ReturnType<typeof vi.fn>;
  };

  const sampleCategories: CachedCategory[] = [
    { id: 'cat-1', name: 'Hamburguesas', icon: '🍔', sortOrder: 1 },
    { id: 'cat-2', name: 'Bebidas', icon: '🥤', sortOrder: 2 },
  ];

  const sampleProducts: CachedProduct[] = [
    {
      id: 'p-1',
      categoryId: 'cat-1',
      code: 'HAMB-01',
      name: 'Hamburguesa Doble',
      salePrice: 35.0,
      isAvailable: true,
      categoryName: 'Hamburguesas',
    },
    {
      id: 'p-2',
      categoryId: 'cat-1',
      code: 'HAMB-02',
      name: 'Hamburguesa Triple',
      salePrice: 45.0,
      isAvailable: false,
      categoryName: 'Hamburguesas',
    },
    {
      id: 'p-3',
      categoryId: 'cat-2',
      code: 'BEB-01',
      name: 'Gaseosa Cola',
      salePrice: 10.0,
      isAvailable: true,
      categoryName: 'Bebidas',
    },
  ];

  const sampleCombos: ComboDto[] = [
    {
      id: 'combo-1',
      categoryId: 'cat-1',
      code: 'PACK-01',
      name: 'Combo Duo Clásico',
      description: 'Hamburguesa y soda a elección',
      basePrice: 40.0,
      isActive: true,
      items: [
        {
          id: 'ci-1',
          name: 'Hamburguesa Doble',
          selectionMode: 'FIXED',
          isRequired: true,
          quantity: 1,
          sortOrder: 1,
          options: [{ id: 'opt-1', dishId: 'p-1', dishName: 'Hamburguesa Doble', priceAdjustment: 0, isDefault: true }],
        },
        {
          id: 'ci-2',
          name: 'Bebida a Elección',
          selectionMode: 'CHOICE',
          isRequired: true,
          quantity: 1,
          sortOrder: 2,
          options: [
            { id: 'opt-2', dishId: 'p-3', dishName: 'Gaseosa Cola', priceAdjustment: 0, isDefault: true },
            { id: 'opt-3', dishId: 'p-4', dishName: 'Jugo Natural', priceAdjustment: 2, isDefault: false },
          ],
        },
      ],
    },
  ];

  const sampleOpenShift: CashShiftDto = {
    id: 'shift-open-uuid-1',
    tenantId: 'tenant-1',
    branchId: 'branch-100',
    openedBy: 'usr-1',
    openedByName: 'Juan Cajero',
    openedAt: '2026-10-29T08:00:00Z',
    initialCash: 200,
    totalCashSales: 0,
    totalCardSales: 0,
    totalOtherSales: 0,
    totalCashExpenses: 0,
    status: 'OPEN',
  };

  beforeEach(async () => {
    mockPosService = {
      isOnline: signal(true),
      pendingCount: signal(0),
      pendingOrders: signal<PendingOrderEntity[]>([]),
      cartItems: signal<CartItem[]>([]),
      isSyncing: signal(false),
      isLoading: signal(false),
      categories: signal<CachedCategory[]>(sampleCategories),
      products: signal<CachedProduct[]>(sampleProducts),
      activePromotions: signal<PromotionDto[]>([]),
      selectedPromotion: signal<PromotionDto | null>(null),
      effectivePromotion: signal<PromotionDto | null>(null),
      rawSubtotal: signal(0),
      discountAmount: signal(0),
      totalAmount: signal(0),
      totalItemsCount: signal(0),
      loadCatalog: vi.fn().mockResolvedValue({ categories: sampleCategories, products: sampleProducts }),
      loadActivePromotions: vi.fn().mockResolvedValue([]),
      addToCart: vi.fn(),
      addComboToCart: vi.fn(),
      updateQuantity: vi.fn(),
      removeFromCart: vi.fn(),
      clearCart: vi.fn(),
      checkout: vi.fn(),
      recordOrderPrint: vi.fn().mockImplementation((id: string) =>
        of({
          id,
          branchId: 'branch-100',
          ticketNumber: 'T-REC-1',
          orderStatus: 'PAID',
          paymentMethod: 'CASH',
          totalAmount: 35,
          createdAt: new Date().toISOString(),
          items: [],
          receiptPrintCount: 1,
          lastPrintedAt: new Date().toISOString(),
        } as OrderDto)
      ),
      syncPendingOrders: vi.fn(),
      deleteLocalOrder: vi.fn(),
      pricingRules: signal<PricingRuleDto[]>([]),
      applicablePricingRules: signal<PricingRuleDto[]>([]),
      autoAppliedRules: signal([]),
      pendingRulesToConfirm: signal([]),
      catalogBaseCosts: signal<Record<string, number>>({}),
      itemDiscountsTotal: signal(0),
      orderDiscountAmount: signal(0),
      orderDiscountType: signal('NONE'),
      orderDiscountValue: signal(0),
      loadPricingRules: vi.fn().mockResolvedValue([]),
      loadCatalogBaseCosts: vi.fn().mockResolvedValue({}),
      applyConditionalRule: vi.fn(),
      dismissConditionalRule: vi.fn(),
      setItemDiscount: vi.fn(),
      overrideItemPrice: vi.fn(),
      setOrderDiscount: vi.fn(),
      togglePricingRule: vi.fn().mockReturnValue(of({ id: 'rule-1', name: 'Rule 1', isActive: true })),
      deletePricingRule: vi.fn().mockReturnValue(of(undefined)),
      createPricingRule: vi.fn().mockReturnValue(of({ id: 'rule-1', name: 'Rule 1' })),
    };

    mockFinanceService = {
      currentShift: signal<CashShiftDto | null>(sampleOpenShift),
      hasOpenShift: signal<boolean>(true),
      isLoading: signal(false),
      errorMessage: signal(null),
      loadCurrentShift: vi.fn().mockReturnValue(of(sampleOpenShift)),
      openShift: vi.fn().mockReturnValue(of(sampleOpenShift)),
    };

    mockAuthService = {
      currentUser: vi.fn().mockReturnValue({
        id: 'usr-1',
        username: 'cajero1',
        fullName: 'Juan Cajero',
        branchId: 'branch-100',
        role: 'CASHIER',
        permissions: ['finance:shifts'],
      }),
      hasPrivilege: vi.fn().mockReturnValue(true),
    };

    mockCatalogService = {
      getCombos: vi.fn().mockReturnValue(of(sampleCombos)),
      getDailyMenus: vi.fn().mockReturnValue(of([])),
      getShiftMenu: vi.fn().mockReturnValue(of(null)),
      getCurrentServiceSession: vi.fn().mockReturnValue(of(null)),
      getSuggestedMenu: vi.fn().mockReturnValue(of(null)),
      createDailyMenu: vi.fn(),
    };

    mockBranchContextService = {
      activeBranchId: signal<string | null>('branch-100'),
    };

    const mockReportingService = {
      getTemplates: vi.fn().mockReturnValue(of([FALLBACK_POS_RECEIPT_TEMPLATE])),
      resolveTemplate: vi.fn().mockReturnValue(of(FALLBACK_POS_RECEIPT_TEMPLATE)),
    };

    const mockPlatformBrandingService = {
      brandName: signal('Tecton'),
    };

    await TestBed.configureTestingModule({
      imports: [PosComponent],
      providers: [
        provideRouter([]),
        { provide: PosService, useValue: mockPosService },
        { provide: AuthService, useValue: mockAuthService },
        { provide: CatalogService, useValue: mockCatalogService },
        { provide: BranchContextService, useValue: mockBranchContextService },
        { provide: FinanceService, useValue: mockFinanceService },
        { provide: ReportingService, useValue: mockReportingService },
        { provide: PlatformBrandingService, useValue: mockPlatformBrandingService },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(PosComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('debe crearse correctamente e invocar loadCatalog en ngOnInit', () => {
    expect(component).toBeTruthy();
    expect(mockPosService.loadCatalog).toHaveBeenCalled();
  });

  describe('Filtros y Búsqueda de Productos', () => {
    it('debe listar categorías reales contabilizando combos en su categoría sin pseudo-categoría virtual "combos"', () => {
      const cats = component.categoriesWithCount();
      expect(cats.length).toBe(3);
      expect(cats[0].id).toBe('all');
      expect(cats[0].count).toBe(4);
      expect(cats.some((c) => c.id === 'combos')).toBe(false);
      expect(cats[1].id).toBe('cat-1');
      expect(cats[1].count).toBe(3);
      expect(cats[2].id).toBe('cat-2');
      expect(cats[2].count).toBe(1);
    });

    it('debe filtrar productos por categoría seleccionada', () => {
      component.selectCategory('cat-2');
      const filtered = component.filteredProducts();
      expect(filtered.length).toBe(1);
      expect(filtered[0].code).toBe('BEB-01');
    });

    it('debe filtrar productos por texto de búsqueda (nombre o código)', () => {
      component.searchQuery.set('triple');
      let filtered = component.filteredProducts();
      expect(filtered.length).toBe(1);
      expect(filtered[0].code).toBe('HAMB-02');

      component.searchQuery.set('BEB');
      filtered = component.filteredProducts();
      expect(filtered.length).toBe(1);
      expect(filtered[0].name).toBe('Gaseosa Cola');
    });
  });

  describe('Gestión y Selección de Combos', () => {
    it('debe listar combos dentro de "all" y de su categoryId real (sin ocultarse en su categoría)', () => {
      component.selectCategory('all');
      expect(component.filteredCombos().length).toBe(1);
      expect(component.filteredCombos()[0].code).toBe('PACK-01');

      component.selectCategory('cat-1');
      expect(component.filteredCombos().length).toBe(1);
      expect(component.filteredCombos()[0].code).toBe('PACK-01');

      component.selectCategory('cat-2');
      expect(component.filteredCombos().length).toBe(0);
    });

    it('ordena unificadamente combos y productos por sortOrder ASC y permite fijar combos en Favoritos Top 5', () => {
      mockPosService.products.set([
        { ...sampleProducts[0], sortOrder: 5 },
        { ...sampleProducts[1], sortOrder: 200 },
        { ...sampleProducts[2], sortOrder: 10 },
      ]);
      component.combos.set([{ ...sampleCombos[0], sortOrder: 50 }]);
      fixture.detectChanges();

      const ordered = component.orderedPosItems();
      expect(ordered.map((e) => e.code)).toEqual(['HAMB-01', 'BEB-01', 'PACK-01', 'HAMB-02']);

      // Pin combo en favoritos (★) y verificar apertura al pulsarlo en barra rápida
      const comboFavBtn = fixture.nativeElement.querySelector('[data-testid="fav-toggle-PACK-01"]') as HTMLButtonElement;
      expect(comboFavBtn).toBeTruthy();
      comboFavBtn.click();
      fixture.detectChanges();

      const quickComboFav = fixture.nativeElement.querySelector('[data-testid="fav-quick-btn-PACK-01"]') as HTMLButtonElement;
      expect(quickComboFav).toBeTruthy();
      quickComboFav.click();
      fixture.detectChanges();
      expect(component.showComboModal()).toBe(true);
      expect(component.selectedCombo()?.id).toBe('combo-1');
    });

    it('debe abrir modal de personalización si el combo tiene opciones CHOICE', () => {
      const comboWithChoice = sampleCombos[0];
      component.onComboClicked(comboWithChoice);

      expect(component.showComboModal()).toBe(true);
      expect(component.selectedCombo()).toBe(comboWithChoice);
      expect(component.comboSelections()['ci-2']).toBe('p-3');
    });

    it('debe permitir cambiar opción en modal y confirmar agregado al carrito', () => {
      const comboWithChoice = sampleCombos[0];
      component.onComboClicked(comboWithChoice);

      component.setComboOption('ci-2', 'p-4');
      expect(component.comboSelections()['ci-2']).toBe('p-4');

      component.confirmComboSelection();

      expect(mockPosService.addComboToCart).toHaveBeenCalledWith(
        comboWithChoice,
        1,
        ['p-1', 'p-4'],
        expect.any(String),
        expect.arrayContaining([
          expect.objectContaining({ slotLabel: 'Bebida a Elección', selectedDishId: 'p-4', quantity: 1 }),
        ]),
        null
      );
      expect(component.showComboModal()).toBe(false);
      expect(component.selectedCombo()).toBeNull();
    });

    it('debe agregar directamente al carrito si el combo solo tiene items fijos', () => {
      const fixedCombo: ComboDto = {
        id: 'combo-fixed',
        categoryId: 'cat-1',
        code: 'PACK-FIXED',
        name: 'Combo Fijo',
        basePrice: 25.0,
        isActive: true,
        items: [
          {
            id: 'ci-f',
            name: 'Papas Fritas',
            selectionMode: 'FIXED',
            isRequired: true,
            quantity: 1,
            sortOrder: 1,
            options: [{ id: 'opt-f', dishId: 'p-1', dishName: 'Papas', priceAdjustment: 0, isDefault: true }],
          },
        ],
      };

      component.onComboClicked(fixedCombo);
      expect(mockPosService.addComboToCart).toHaveBeenCalledWith(fixedCombo);
      expect(component.showComboModal()).toBe(false);
    });
  });

  describe('Interacciones con el Carrito', () => {
    it('debe agregar producto disponible al carrito', () => {
      component.addToCart(sampleProducts[0]);
      expect(mockPosService.addToCart).toHaveBeenCalledWith(sampleProducts[0]);
    });

    it('no debe agregar producto no disponible y mostrar advertencia', () => {
      component.addToCart(sampleProducts[1]);
      expect(mockPosService.addToCart).not.toHaveBeenCalled();
      expect(component.notification()?.type).toBe('warning');
    });

    it('debe delegar updateQuantity, removeFromCart y clearCart al servicio', () => {
      component.updateQuantity('p-1', 1);
      expect(mockPosService.updateQuantity).toHaveBeenCalledWith('p-1', 1, undefined);

      component.updateQuantity('p-1', 1, 2);
      expect(mockPosService.updateQuantity).toHaveBeenCalledWith('p-1', 1, 2);

      component.removeFromCart('p-1');
      expect(mockPosService.removeFromCart).toHaveBeenCalledWith('p-1', undefined);

      component.removeFromCart('p-1', 2);
      expect(mockPosService.removeFromCart).toHaveBeenCalledWith('p-1', 2);

      component.clearCart();
      expect(mockPosService.clearCart).toHaveBeenCalled();
    });
  });

  describe('Modal de Cobro (Checkout)', () => {
    it('no debe abrir el modal de cobro si el carrito está vacío', () => {
      mockPosService.cartItems.set([]);
      component.openCheckoutModal();
      expect(component.showCheckoutModal()).toBe(false);
    });

    it('debe abrir el modal de cobro con montos preestablecidos cuando hay ítems', () => {
      mockPosService.cartItems.set([
        { dishId: 'p-1', code: 'HAMB-01', name: 'Hamburguesa Doble', unitPrice: 35.0, quantity: 2, subtotal: 70.0 },
      ]);
      mockPosService.totalAmount.set(70.0);

      component.openCheckoutModal();
      expect(component.showCheckoutModal()).toBe(true);
      expect(component.selectedPaymentMethod()).toBe('CASH');
      expect(component.receivedAmount()).toBe(70.0);
    });

    it('debe calcular el cambio correctamente', () => {
      mockPosService.totalAmount.set(70.0);
      component.receivedAmount.set(100.0);
      expect(component.changeAmount()).toBe(30.0);
    });

    it('debe validar si el pago es suficiente en efectivo', () => {
      mockPosService.totalAmount.set(70.0);
      component.selectedPaymentMethod.set('CASH');

      component.receivedAmount.set(50.0);
      expect(component.isPaymentValid()).toBe(false);

      component.receivedAmount.set(70.0);
      expect(component.isPaymentValid()).toBe(true);

      component.selectedPaymentMethod.set('CARD');
      expect(component.isPaymentValid()).toBe(true);
    });

    it('debe sumar dinero rápido con addQuickCash y setExactAmount', () => {
      mockPosService.totalAmount.set(50.0);
      component.setExactAmount();
      expect(component.receivedAmount()).toBe(50.0);

      component.addQuickCash(20.0);
      expect(component.receivedAmount()).toBe(70.0);
    });

    it('debe procesar confirmCheckout y mostrar ticket modal', async () => {
      mockPosService.totalAmount.set(35.0);
      component.receivedAmount.set(50.0);
      component.selectedPaymentMethod.set('CASH');
      component.orderNotes.set('Sin cebolla');

      const mockResult: OrderDto = {
        id: 'ord-123',
        branchId: 'branch-100',
        ticketNumber: 'TKT-001',
        orderStatus: 'PAID',
        paymentMethod: 'CASH',
        totalAmount: 35.0,
        createdAt: '2026-10-01T00:00:00Z',
        items: [],
      };
      mockPosService.checkout.mockResolvedValue(mockResult);

      await component.confirmCheckout();

      expect(mockPosService.checkout).toHaveBeenCalledWith(
        'CASH',
        'Sin cebolla',
        'branch-100',
        'shift-open-uuid-1',
        'DINE_IN',
        '',
        '',
        '',
        0,
        ''
      );
      expect(component.showCheckoutModal()).toBe(false);
      expect(component.showTicketModal()).toBe(true);
      expect(component.lastOrder()).toEqual(mockResult);
    });
  });

  describe('Modalidades de Servicio, Delivery y Distintivos en Ticket (TASK-505 / ADR-0020)', () => {
    beforeEach(() => {
      mockFinanceService.currentShift.set({
        id: 'shift-open-uuid-1',
        tenantId: 'tenant-1',
        branchId: 'branch-100',
        openedBy: 'cashier-1',
        status: 'OPEN',
        openedAt: '2026-10-01T08:00:00Z',
        initialCash: 200,
        totalCashSales: 0,
        totalCardSales: 0,
        totalOtherSales: 0,
        totalCashExpenses: 0,
        expectedCash: 200,
      });
      mockPosService.totalAmount.set(50.0);
    });

    it('debe permitir seleccionar modalidad desde el selector rápido de topbar', () => {
      component.setOrderType('TAKEOUT');
      expect(component.selectedOrderType()).toBe('TAKEOUT');
      expect(component.isTakeout()).toBe(true);

      component.setOrderType('DELIVERY');
      expect(component.selectedOrderType()).toBe('DELIVERY');
      expect(component.isDelivery()).toBe(true);

      component.setOrderType('SCHEDULED_PICKUP');
      expect(component.selectedOrderType()).toBe('SCHEDULED_PICKUP');
      expect(component.isScheduledPickup()).toBe(true);
    });

    it('debe calcular cartTotalWithDeliveryFee sumando deliveryFee si es DELIVERY', () => {
      component.setOrderType('DELIVERY');
      component.onDeliveryFeeChange(12.5);
      expect(component.deliveryFee()).toBe(12.5);
      expect(component.cartTotalWithDeliveryFee()).toBe(62.5); // 50 + 12.5
    });

    it('debe resetear deliveryFee a 0 si la modalidad cambia a otra distinta de DELIVERY', () => {
      component.setOrderType('DELIVERY');
      component.onDeliveryFeeChange(15.0);
      expect(component.deliveryFee()).toBe(15.0);

      component.setOrderType('TAKEOUT');
      expect(component.deliveryFee()).toBe(0);
      expect(component.cartTotalWithDeliveryFee()).toBe(50.0);
    });

    it('debe bloquear confirmCheckout con advertencia si es DELIVERY y no se ingresó dirección', async () => {
      component.setOrderType('DELIVERY');
      component.deliveryAddress.set('   ');
      component.receivedAmount.set(100);

      await component.confirmCheckout();

      expect(mockPosService.checkout).not.toHaveBeenCalled();
      expect(component.notification()?.type).toBe('warning');
      expect(component.notification()?.message).toContain('dirección de entrega es obligatoria');
    });

    it('debe enviar los parámetros de DELIVERY a posService.checkout cuando los datos son válidos', async () => {
      const mockResult: OrderDto = {
        id: 'ord-del-1',
        branchId: 'branch-100',
        ticketNumber: 'TKT-DEL-01',
        orderStatus: 'PAID',
        paymentMethod: 'CASH',
        totalAmount: 65.0,
        orderType: 'DELIVERY',
        customerName: 'Mario Vargas',
        customerPhone: '+591 78912345',
        deliveryAddress: 'Av. Arce 500',
        deliveryFee: 15.0,
        deliveryNotes: 'Dejar en conserjería',
        createdAt: '2026-10-01T00:00:00Z',
        items: [],
      };
      mockPosService.checkout.mockResolvedValue(mockResult);

      component.setOrderType('DELIVERY');
      component.customerName.set('Mario Vargas');
      component.customerPhone.set('+591 78912345');
      component.deliveryAddress.set('Av. Arce 500');
      component.onDeliveryFeeChange(15.0);
      component.deliveryNotes.set('Dejar en conserjería');
      component.receivedAmount.set(65.0);

      await component.confirmCheckout();

      expect(mockPosService.checkout).toHaveBeenCalledWith(
        'CASH',
        '',
        'branch-100',
        'shift-open-uuid-1',
        'DELIVERY',
        'Mario Vargas',
        '+591 78912345',
        'Av. Arce 500',
        15.0,
        'Dejar en conserjería'
      );
      expect(component.lastOrder()).toEqual(mockResult);
      expect(component.showTicketModal()).toBe(true);
    });

    it('debe invocar printTicket sin errores', () => {
      component.printTicket();
    });
  });

  describe('Promociones Temporales y Happy Hour', () => {
    it('debe mostrar banner de promoción activa si existe una vigente', () => {
      mockPosService.effectivePromotion.set({
        id: 'promo-hh',
        name: 'Happy Hour 20%',
        discountType: 'PERCENTAGE',
        discountValue: 20,
        scope: 'GLOBAL',
        applicationMode: 'AUTOMATIC',
        isActive: true,
      });
      fixture.detectChanges();

      const banner = fixture.nativeElement.querySelector('[data-testid="active-promotion-banner"]');
      expect(banner).toBeTruthy();
      expect(banner.textContent).toContain('Happy Hour 20%');
      expect(banner.textContent).toContain('20% de descuento');
    });

    it('debe renderizar desglose de descuento en el carrito cuando discountAmount > 0', () => {
      mockPosService.effectivePromotion.set({
        id: 'promo-hh',
        name: 'Happy Hour 20%',
        discountType: 'PERCENTAGE',
        discountValue: 20,
        scope: 'GLOBAL',
        applicationMode: 'AUTOMATIC',
        isActive: true,
      });
      mockPosService.rawSubtotal.set(100.0);
      mockPosService.discountAmount.set(20.0);
      mockPosService.totalAmount.set(80.0);
      fixture.detectChanges();

      const discountRow = fixture.nativeElement.querySelector('[data-testid="cart-discount-row"]');
      expect(discountRow).toBeTruthy();
      expect(discountRow.textContent).toContain('-Bs. 20.00');
    });
  });

  describe('Sincronización Manual', () => {
    it('debe invocar syncPendingOrders y mostrar notificación de éxito', async () => {
      mockPosService.isOnline.set(true);
      mockPosService.syncPendingOrders.mockResolvedValue({ totalProcessed: 3, totalReceived: 3, syncedOrders: [] });

      await component.syncNow();

      expect(mockPosService.syncPendingOrders).toHaveBeenCalled();
      expect(component.notification()?.type).toBe('success');
      expect(component.notification()?.message).toContain('3 órdenes');
    });
  });

  describe('Grupos de Modificadores y Extras (TASK-210)', () => {
    const productWithModifiers: CachedProduct = {
      id: 'p-custom-burger',
      categoryId: 'cat-1',
      code: 'HAMB-EXTRA',
      name: 'Hamburguesa Personalizable',
      salePrice: 30.0,
      isAvailable: true,
      categoryName: 'Hamburguesas',
      modifierGroups: [
        {
          id: 'grp-1',
          name: 'Extras de Queso y Salsas',
          minSelectable: 0,
          maxSelectable: 2,
          isRequired: false,
          modifiers: [
            {
              id: 'mod-1',
              groupId: 'grp-1',
              name: 'Extra Cheddar',
              additionalPrice: 5.0,
              quantityConsumed: 0.05,
              sortOrder: 1,
            },
            {
              id: 'mod-2',
              groupId: 'grp-1',
              name: 'Extra Salsa BBQ',
              additionalPrice: 2.5,
              quantityConsumed: 0.03,
              sortOrder: 2,
            },
          ],
        },
      ],
    };

    it('debe abrir modal de modificadores al hacer clic en un plato con grupos de extras', () => {
      component.addToCart(productWithModifiers);
      expect(component.showModifierModal()).toBe(true);
      expect(component.selectedDishForModifiers()?.id).toBe('p-custom-burger');
      expect(mockPosService.addToCart).not.toHaveBeenCalled();
    });

    it('debe permitir seleccionar y deseleccionar modificadores calculando el recargo', () => {
      component.addToCart(productWithModifiers);
      const mod1 = productWithModifiers.modifierGroups![0].modifiers[0];
      const mod2 = productWithModifiers.modifierGroups![0].modifiers[1];

      component.toggleModifier(mod1);
      expect(component.isModifierSelected('mod-1')).toBe(true);
      expect(component.modifierExtraTotal()).toBe(5.0);

      component.toggleModifier(mod2);
      expect(component.isModifierSelected('mod-2')).toBe(true);
      expect(component.modifierExtraTotal()).toBe(7.5);

      // Deseleccionar mod1
      component.toggleModifier(mod1);
      expect(component.isModifierSelected('mod-1')).toBe(false);
      expect(component.modifierExtraTotal()).toBe(2.5);
    });

    it('debe agregar el plato con los modificadores seleccionados al confirmar y cerrar modal', () => {
      component.addToCart(productWithModifiers);
      const mod1 = productWithModifiers.modifierGroups![0].modifiers[0];
      component.toggleModifier(mod1);

      component.confirmModifierSelection();

      expect(mockPosService.addToCart).toHaveBeenCalledWith(
        productWithModifiers,
        1,
        undefined,
        [
          {
            modifierId: 'mod-1',
            modifierName: 'Extra Cheddar',
            name: 'Extra Cheddar',
            additionalPrice: 5.0,
            unitPrice: 5.0,
            inventoryItemId: undefined,
            quantityConsumed: 0.05,
          },
        ]
      );
      expect(component.showModifierModal()).toBe(false);
      expect(component.notification()?.type).toBe('success');
    });

    it('debe validar selección mínima si el grupo de modificadores es requerido', () => {
      const requiredProduct: CachedProduct = {
        ...productWithModifiers,
        id: 'p-req',
        modifierGroups: [
          {
            id: 'grp-req',
            name: 'Punto de Cocción',
            minSelectable: 1,
            maxSelectable: 1,
            isRequired: true,
            modifiers: [
              { id: 'm-term-medio', name: 'Término Medio', additionalPrice: 0, sortOrder: 1 },
              { id: 'm-bien-cocido', name: 'Bien Cocido', additionalPrice: 0, sortOrder: 2 },
            ],
          },
        ],
      };

      component.addToCart(requiredProduct);
      component.confirmModifierSelection();

      // Debe fallar por minSelectable = 1
      expect(mockPosService.addToCart).not.toHaveBeenCalled();
      expect(component.notification()?.type).toBe('error');
      expect(component.notification()?.message).toContain('Debes seleccionar al menos 1 opción');
    });

    it('debe permitir ingresar notas de cocina en el modal de modificadores y pasarlas a addToCart al confirmar (TASK-502)', () => {
      component.addToCart(productWithModifiers);
      const mod1 = productWithModifiers.modifierGroups![0].modifiers[0];
      component.toggleModifier(mod1);

      component.itemKitchenNotes.set('Término medio, salsa aparte');
      component.confirmModifierSelection();

      expect(mockPosService.addToCart).toHaveBeenCalledWith(
        productWithModifiers,
        1,
        'Término medio, salsa aparte',
        [
          {
            modifierId: 'mod-1',
            modifierName: 'Extra Cheddar',
            name: 'Extra Cheddar',
            additionalPrice: 5.0,
            unitPrice: 5.0,
            inventoryItemId: undefined,
            quantityConsumed: 0.05,
          },
        ]
      );
      expect(component.showModifierModal()).toBe(false);
      expect(component.itemKitchenNotes()).toBe('');
    });

    it('debe renderizar el campo de texto data-testid="item-kitchen-notes-input" en el DOM del modal (TASK-502)', () => {
      component.addToCart(productWithModifiers);
      fixture.detectChanges();

      const notesInput = fixture.nativeElement.querySelector(
        '[data-testid="item-kitchen-notes-input"]'
      ) as HTMLTextAreaElement;
      expect(notesInput).toBeTruthy();
    });
  });

  describe('Adaptabilidad Móvil y Modo Lista Compacta (TASK-317 / PB-028)', () => {
    it('debe alternar entre modo cuadrícula (grid) y modo lista compacta (list)', () => {
      expect(component.catalogViewMode()).toBe('grid');
      expect(fixture.nativeElement.querySelector('[data-testid="catalog-grid-view"]')).toBeTruthy();

      const listBtn = fixture.nativeElement.querySelector(
        '[data-testid="view-mode-list-btn"]'
      ) as HTMLButtonElement;
      listBtn.click();
      fixture.detectChanges();

      expect(component.catalogViewMode()).toBe('list');
      expect(fixture.nativeElement.querySelector('[data-testid="catalog-list-view"]')).toBeTruthy();

      const gridBtn = fixture.nativeElement.querySelector(
        '[data-testid="view-mode-grid-btn"]'
      ) as HTMLButtonElement;
      gridBtn.click();
      fixture.detectChanges();

      expect(component.catalogViewMode()).toBe('grid');
    });

    it('debe mostrar la barra flotante de comanda cuando hay ítems y abrir el BottomSheet móvil', () => {
      expect(fixture.nativeElement.querySelector('[data-testid="floating-cart-bar"]')).toBeFalsy();

      mockPosService.cartItems.set([
        {
          dishId: 'p-1',
          code: 'HAMB-01',
          name: 'Hamburguesa Doble',
          unitPrice: 35.0,
          quantity: 2,
          subtotal: 70.0,
        },
      ]);
      mockPosService.totalItemsCount.set(2);
      mockPosService.totalAmount.set(70.0);
      fixture.detectChanges();

      const floatingBar = fixture.nativeElement.querySelector('[data-testid="floating-cart-bar"]');
      expect(floatingBar).toBeTruthy();

      const openCartBtn = fixture.nativeElement.querySelector(
        '[data-testid="open-mobile-cart-btn"]'
      ) as HTMLButtonElement;
      openCartBtn.click();
      fixture.detectChanges();

      expect(component.isMobileCartOpen()).toBe(true);

      const sheetCheckoutBtn = fixture.nativeElement.querySelector(
        '[data-testid="mobile-sheet-checkout-btn"]'
      ) as HTMLButtonElement;
      sheetCheckoutBtn.click();
      fixture.detectChanges();

      expect(component.isMobileCartOpen()).toBe(false);
      expect(component.showCheckoutModal()).toBe(true);
    });
  });

  describe('Blindaje Reactivo de Turno de Caja (TASK-403 / PB-041 / ADR-0013)', () => {
    it('debe invocar loadCurrentShift al inicializar o al cambiar la sucursal activa', () => {
      expect(mockFinanceService.loadCurrentShift).toHaveBeenCalled();
    });

    it('si no hay turno abierto, debe renderizar el banner accesible de Caja Cerrada', () => {
      mockFinanceService.hasOpenShift.set(false);
      mockFinanceService.currentShift.set(null);
      fixture.detectChanges();

      const banner = fixture.nativeElement.querySelector('[data-testid="closed-shift-banner"]');
      expect(banner).toBeTruthy();
      expect(banner.textContent).toContain('Caja Cerrada — Debes abrir un turno para comenzar a vender');
    });

    it('si no hay turno abierto, debe ocultar catálogo, mostrar invitación a abrir turno y deshabilitar checkout', () => {
      mockFinanceService.hasOpenShift.set(false);
      fixture.detectChanges();

      const addBtn = fixture.nativeElement.querySelector('[data-testid="add-btn-HAMB-01"]');
      expect(addBtn).toBeFalsy();

      const invitation = fixture.nativeElement.querySelector('[data-testid="pos-closed-shift-state"]');
      expect(invitation).toBeTruthy();
      expect(invitation.textContent).toContain('¡Bienvenido al Servicio!');

      const checkoutBtn = fixture.nativeElement.querySelector('[data-testid="open-checkout-btn"]') as HTMLButtonElement;
      expect(checkoutBtn.disabled).toBe(true);
    });

    it('si no hay turno abierto, debe bloquear agregar platos o combos e informar con notificación', () => {
      mockFinanceService.hasOpenShift.set(false);
      fixture.detectChanges();

      component.addToCart(sampleProducts[0]);
      expect(mockPosService.addToCart).not.toHaveBeenCalled();
      expect(component.notification()?.type).toBe('warning');

      component.onComboClicked(sampleCombos[0]);
      expect(mockPosService.addComboToCart).not.toHaveBeenCalled();
      expect(component.notification()?.type).toBe('warning');
    });

    it('si no hay turno abierto, debe bloquear abrir checkout y confirmCheckout', async () => {
      mockFinanceService.hasOpenShift.set(false);
      fixture.detectChanges();

      component.openCheckoutModal();
      expect(component.showCheckoutModal()).toBe(false);

      await component.confirmCheckout();
      expect(mockPosService.checkout).not.toHaveBeenCalled();
      expect(component.notification()?.type).toBe('error');
    });

    it('debe permitir apertura rápida de turno mediante modal y emitir openShift', () => {
      mockFinanceService.hasOpenShift.set(false);
      fixture.detectChanges();

      const ctaBtn = fixture.nativeElement.querySelector('[data-testid="open-shift-cta-btn"]') as HTMLButtonElement;
      expect(ctaBtn).toBeTruthy();
      ctaBtn.click();
      fixture.detectChanges();

      expect(component.showOpenShiftModal()).toBe(true);
      expect(fixture.nativeElement.querySelector('[data-testid="open-shift-modal"]')).toBeTruthy();

      component.initialCashInput.set(300);
      component.confirmOpenShift();

      expect(mockFinanceService.openShift).toHaveBeenCalledWith(
        expect.objectContaining({
          branchId: 'branch-100',
          initialCash: 300,
        })
      );
      expect(component.showOpenShiftModal()).toBe(false);
      expect(component.notification()?.type).toBe('success');
    });

    it('debe advertir y pedir segunda confirmación al abrir turno sin platos registrados (TASK-627)', () => {
      mockFinanceService.hasOpenShift.set(false);
      mockPosService.products.set([]);
      fixture.detectChanges();

      component.openOpenShiftModal();
      fixture.detectChanges();

      const warning = fixture.nativeElement.querySelector('[data-testid="empty-catalog-warning"]');
      expect(warning?.textContent).toContain('Vas a abrir tu turno sin ningún ítem registrado. ¿Estás seguro?');

      // Primer clic: exige confirmación explícita y NO abre turno todavía
      component.confirmOpenShift();
      fixture.detectChanges();

      expect(component.awaitingEmptyCatalogConfirm()).toBe(true);
      expect(mockFinanceService.openShift).not.toHaveBeenCalled();

      // Segundo clic: confirma y abre el turno
      component.confirmOpenShift();
      fixture.detectChanges();

      expect(mockFinanceService.openShift).toHaveBeenCalledTimes(1);
      expect(component.showOpenShiftModal()).toBe(false);
    });

    it('debe mostrar mensaje de supervisor si el colaborador no posee permiso para abrir turno', () => {
      mockFinanceService.hasOpenShift.set(false);
      mockAuthService.hasPrivilege.mockReturnValue(false);
      mockAuthService.currentUser.mockReturnValue({
        id: 'usr-regular',
        username: 'mesero1',
        role: 'WAITER',
        permissions: [],
      });
      fixture.detectChanges();

      expect(component.canOpenShift()).toBe(false);
      const banner = fixture.nativeElement.querySelector('[data-testid="closed-shift-banner"]');
      expect(banner.textContent).toContain('Esperando apertura de turno por parte de un supervisor');
      expect(fixture.nativeElement.querySelector('[data-testid="open-shift-cta-btn"]')).toBeFalsy();
    });
  });

  describe('Ergonomía Móvil y Barra de Advertencia Offline (ADR-0013)', () => {
    it('no debe mostrar barra de advertencia en estado normal (en línea y 0 pendientes)', () => {
      mockPosService.isOnline.set(true);
      mockPosService.pendingCount.set(0);
      fixture.detectChanges();

      expect(fixture.nativeElement.querySelector('[data-testid="offline-warning-bar"]')).toBeFalsy();
    });

    it('debe desplegar barra ámbar de advertencia al estar sin conexión (!isOnline)', () => {
      mockPosService.isOnline.set(false);
      mockPosService.pendingCount.set(0);
      fixture.detectChanges();

      const warningBar = fixture.nativeElement.querySelector('[data-testid="offline-warning-bar"]');
      expect(warningBar).toBeTruthy();
      expect(warningBar.textContent).toContain('Modo Offline (Sin conexión a internet)');
    });

    it('debe desplegar barra ámbar de advertencia si hay órdenes pendientes en terminal', () => {
      mockPosService.isOnline.set(true);
      mockPosService.pendingCount.set(2);
      fixture.detectChanges();

      const warningBar = fixture.nativeElement.querySelector('[data-testid="offline-warning-bar"]');
      expect(warningBar).toBeTruthy();
      expect(warningBar.textContent).toContain('Tienes 2 órdenes locales pendientes de sincronizar con el servidor central');

      const syncBtn = fixture.nativeElement.querySelector('[data-testid="sync-pending-btn"]');
      expect(syncBtn).toBeTruthy();
    });

    it('no debe renderizar el botón de tres puntos [•••] ni el modal de reglas en POS (TASK-813)', () => {
      mockPosService.pendingCount.set(1);
      component.shiftMenu.set({
        id: 'assign-1',
        cashShiftId: 'shift-open-uuid-1',
        menuId: 'tpl-1',
        menuName: 'Menú Ejecutivo',
        items: [],
      });
      fixture.detectChanges();

      expect(fixture.nativeElement.querySelector('[data-testid="pos-context-menu-btn"]')).toBeFalsy();
      expect(fixture.nativeElement.querySelector('[data-testid="pos-context-dropdown"]')).toBeFalsy();
      expect(fixture.nativeElement.querySelector('[data-testid="pricing-rules-modal"]')).toBeFalsy();
      expect(fixture.nativeElement.querySelector('[data-testid="toggle-daily-menu-mode-btn"]')).toBeFalsy();
      expect(fixture.nativeElement.querySelector('[data-testid="filter-course-all"]')).toBeFalsy();
      expect(fixture.nativeElement.querySelector('[data-testid="sync-pending-btn"]')).toBeTruthy();
    });

    it('debe mostrar directamente el botón de abrir turno sin desplegable contextual cuando la caja está cerrada', () => {
      mockFinanceService.hasOpenShift.set(false);
      fixture.detectChanges();

      const openShiftBtn = fixture.nativeElement.querySelector('[data-testid="open-shift-cta-btn"]');
      expect(openShiftBtn).toBeTruthy();
      expect(openShiftBtn.textContent).toContain('Abrir Turno');
    });
  });

  describe('Ticket In-Place con Animación Flip 3D y Motor de Reportes (TASK-1019)', () => {
    it('debe renderizar el comprobante in-place desde el motor de reportes sin modal invasivo ni selector en POS', () => {
      component.lastOrder.set({
        id: 'order-ticket-1',
        branchId: 'branch-100',
        cashShiftId: 'shift-open-uuid-1',
        cashierId: 'usr-1',
        ticketNumber: 'TKT-9999',
        orderStatus: 'PAID',
        paymentMethod: 'CASH',
        totalAmount: 50.0,
        createdAt: '2026-10-29T10:00:00Z',
        items: [
          {
            dishId: 'p-1',
            dishName: 'Hamburguesa Doble',
            quantity: 1,
            unitPrice: 35.0,
            subtotal: 35.0,
          },
        ],
      });
      component.showTicketModal.set(true);
      fixture.detectChanges();

      expect(fixture.nativeElement.querySelector('[data-testid="ticket-modal"]')).toBeNull();
      expect(fixture.nativeElement.querySelector('[data-testid="pos-select-receipt-template"]')).toBeNull();

      const confirmView = fixture.nativeElement.querySelector('[data-testid="pos-confirmation-view"]') as HTMLElement;
      expect(confirmView).toBeTruthy();
      expect(confirmView.className).toContain('animate-card-flip-in');

      const previewIframe = fixture.nativeElement.querySelector('[data-testid="pos-receipt-preview-iframe"]') as HTMLIFrameElement;
      expect(previewIframe).toBeTruthy();
      expect(previewIframe.getAttribute('sandbox')).toBe('');

      const html = component.receiptPreviewRawHtml();
      expect(html).toContain('TKT-9999');
      expect(html).toContain('Hamburguesa Doble');
    });

    it('permite agregar ítems en segundo plano, muestra contador en Nueva Venta y cierra con botón o Escape', () => {
      component.lastOrder.set({
        id: 'ord-bg-1',
        branchId: 'branch-100',
        cashShiftId: 'shift-open-uuid-1',
        cashierId: 'usr-1',
        ticketNumber: 'T-1001',
        orderStatus: 'PAID',
        paymentMethod: 'CASH',
        totalAmount: 210.0,
        createdAt: '2026-11-27T11:41:01Z',
        items: [{ dishId: 'p-1', dishName: 'Hamburguesa Doble', quantity: 1, unitPrice: 35.0, subtotal: 35.0 }],
      });
      component.showTicketModal.set(true);
      fixture.detectChanges();

      // Mientras el comprobante está abierto, agregar producto en segundo plano actualiza totalItemsCount
      mockPosService.totalItemsCount.set(2);
      fixture.detectChanges();

      const closeFooterBtn = fixture.nativeElement.querySelector('[data-testid="close-ticket-btn"]') as HTMLButtonElement;
      expect(closeFooterBtn).toBeTruthy();
      expect(closeFooterBtn.textContent).toContain('Nueva Venta (2 en carrito)');
      expect(component.showTicketModal()).toBe(true);

      const closeXBtn = fixture.nativeElement.querySelector('[data-testid="close-ticket-x-btn"]') as HTMLButtonElement;
      closeXBtn.click();
      fixture.detectChanges();
      expect(component.showTicketModal()).toBe(false);
      expect(component.lastOrder()).toBeNull();
      expect(mockPosService.clearCart).not.toHaveBeenCalled();

      // Reabrir y probar Escape
      component.lastOrder.set({
        id: 'ord-bg-2',
        branchId: 'branch-100',
        cashShiftId: 'shift-open-uuid-1',
        cashierId: 'usr-1',
        ticketNumber: 'T-1003',
        orderStatus: 'PAID',
        paymentMethod: 'CASH',
        totalAmount: 50.0,
        createdAt: '2026-11-27T11:46:00Z',
        items: [{ dishId: 'p-1', dishName: 'Sopa', quantity: 1, unitPrice: 50.0, subtotal: 50.0 }],
      });
      component.showTicketModal.set(true);
      fixture.detectChanges();

      document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }));
      fixture.detectChanges();
      expect(component.showTicketModal()).toBe(false);
      expect(component.lastOrder()).toBeNull();
    });

    it('ofrece Ampliar vista previa solo para formato LETTER y registra printCount al imprimir', async () => {
      component.lastOrder.set({
        id: 'ord-letter-1',
        branchId: 'branch-100',
        cashShiftId: 'shift-open-uuid-1',
        cashierId: 'usr-1',
        ticketNumber: 'T-9001',
        orderStatus: 'PAID',
        paymentMethod: 'CASH',
        totalAmount: 120.0,
        receiptPrintCount: 0,
        createdAt: '2026-12-09T10:00:00Z',
        items: [{ dishId: 'p-1', dishName: 'Membresía Full', quantity: 1, unitPrice: 120.0, subtotal: 120.0 }],
      });
      component.availableReceiptTemplates.set([
        { ...FALLBACK_POS_RECEIPT_TEMPLATE, id: 'tpl-letter', name: 'Carta Formal', paperFormat: 'LETTER', stylePreset: 'DETAILED' },
      ]);
      component.selectedReceiptTemplateId.set('tpl-letter');
      component.showTicketModal.set(true);
      fixture.detectChanges();

      const expandBtn = fixture.nativeElement.querySelector('[data-testid="expand-letter-receipt-btn"]') as HTMLButtonElement;
      expect(expandBtn).toBeTruthy();
      expandBtn.click();
      fixture.detectChanges();
      expect(fixture.nativeElement.querySelector('[data-testid="letter-receipt-preview-modal"]')).toBeTruthy();

      document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }));
      fixture.detectChanges();
      expect(fixture.nativeElement.querySelector('[data-testid="letter-receipt-preview-modal"]')).toBeNull();
      expect(component.showTicketModal()).toBe(true);

      await component.printTicket();
      fixture.detectChanges();
      expect(mockPosService.recordOrderPrint).toHaveBeenCalledWith('ord-letter-1');
      expect(component.lastOrder()?.receiptPrintCount).toBe(1);
    });
  });

  describe('Menú del Día y Control de Cupos Reactivo (TASK-409 / ADR-0015 / PB-043 / PB-044)', () => {
    it('debe cargar plantillas de menú al abrir el modal de turno sin permitir modificar cupos desde caja', () => {
      const mockTemplates = [
        {
          id: 'tpl-1',
          name: 'Menú Ejecutivo',
          dayOfWeek: 'VIERNES',
          basePrice: 25,
          isActive: true,
          isTemplate: true,
          items: [
            {
              id: 'it-1',
              dishId: 'p-1',
              dishName: 'Hamburguesa Doble',
              dishCode: 'HAMB-01',
              courseType: 'SEGUNDO' as const,
              suggestedQuota: 20,
              priceMode: 'INCLUDED' as const,
              surcharge: 0,
              sortOrder: 1,
            },
          ],
        },
      ];
      mockCatalogService.getDailyMenus.mockReturnValue(of(mockTemplates));

      component.openOpenShiftModal();
      fixture.detectChanges();
      expect(mockCatalogService.getDailyMenus).toHaveBeenCalledWith('branch-100', true);
      expect(component.dailyMenuTemplates().length).toBe(1);

      // Seleccionar la plantilla y verificar que no se rendericen inputs editables de cupos para cajero
      component.onMenuTemplateChange('tpl-1');
      fixture.detectChanges();
      expect(fixture.nativeElement.querySelectorAll('[data-testid^="quota-input-"]').length).toBe(0);

      // Confirmar apertura de turno sin enviar customQuotas desde POS
      component.confirmOpenShift();
      expect(mockFinanceService.openShift).toHaveBeenCalledWith(
        expect.objectContaining({
          branchId: 'branch-100',
          initialCash: 200,
          menuTemplateId: 'tpl-1',
          customQuotas: null,
        })
      );
    });

    it('debe mapear cupos reactivos sobre los productos y marcar AGOTADO si el cupo es 0', () => {
      const mockShiftMenu = {
        id: 'assign-1',
        cashShiftId: 'shift-open-uuid-1',
        menuId: 'tpl-1',
        menuName: 'Menú Ejecutivo',
        items: [
          {
            id: 'smi-1',
            dishId: 'p-1',
            dishName: 'Hamburguesa Doble',
            dishCode: 'HAMB-01',
            courseType: 'MAIN' as const,
            initialQuota: 10,
            currentQuota: 5,
            soldCount: 5,
            effectivePrice: 40,
            isSoldOut: false,
            version: 0,
            allowIndividualSale: true,
            isUnlimited: false,
          },
          {
            id: 'smi-2',
            dishId: 'p-2',
            dishName: 'Hamburguesa Triple',
            dishCode: 'HAMB-02',
            courseType: 'MAIN' as const,
            initialQuota: 5,
            currentQuota: 0,
            soldCount: 5,
            effectivePrice: 45,
            isSoldOut: true,
            version: 0,
            allowIndividualSale: true,
            isUnlimited: false,
          },
        ],
      };
      component.shiftMenu.set(mockShiftMenu);
      fixture.detectChanges();

      const effective = component.effectiveProducts();
      const p1 = effective.find((p) => p.id === 'p-1');
      const p2 = effective.find((p) => p.id === 'p-2');

      expect(p1?.quota).toBe(5);
      expect(p1?.isSoldOut).toBe(false);
      expect(p1?.courseType).toBe('MAIN');

      expect(p2?.quota).toBe(0);
      expect(p2?.isSoldOut).toBe(true);
      expect(p2?.isAvailable).toBe(false);

      // Intentar agregar p2 (agotado) al carrito debe bloquearse
      component.addToCart(p2!);
      expect(mockPosService.addToCart).not.toHaveBeenCalled();
      expect(component.notification()?.message).toContain('AGOTADO');
    });

    it('debe alternar entre Modo Menú del Día y Carta Completa', () => {
      const mockShiftMenu = {
        id: 'assign-1',
        cashShiftId: 'shift-open-uuid-1',
        menuId: 'tpl-1',
        menuName: 'Menú Ejecutivo',
        items: [
          {
            id: 'smi-1',
            dishId: 'p-1',
            dishName: 'Hamburguesa Doble',
            dishCode: 'HAMB-01',
            courseType: 'MAIN' as const,
            initialQuota: 10,
            currentQuota: 8,
            soldCount: 2,
            effectivePrice: 40,
            isSoldOut: false,
            version: 0,
            allowIndividualSale: true,
            isUnlimited: false,
          },
        ],
      };
      component.shiftMenu.set(mockShiftMenu);

      // En modalidad DAILY_MENU restringe automáticamente al menú de la jornada activa
      component.activeBranchSession.set({
        id: 'sess-1',
        tenantId: 'tenant-1',
        branchId: 'branch-100',
        serviceDate: '2026-11-21',
        menuMode: 'DAILY_MENU',
        status: 'ACTIVE',
        createdAt: '2026-11-21T10:00:00Z',
      });
      expect(component.isDailyMenuRestricted()).toBe(true);
      expect(component.filteredProducts().length).toBe(1);
      expect(component.filteredProducts()[0].id).toBe('p-1');

      // En modalidad FULL_CATALOG muestra todo el catálogo activo
      component.activeBranchSession.set({
        id: 'sess-1',
        tenantId: 'tenant-1',
        branchId: 'branch-100',
        serviceDate: '2026-11-21',
        menuMode: 'FULL_CATALOG',
        status: 'ACTIVE',
        createdAt: '2026-11-21T10:00:00Z',
      });
      expect(component.isDailyMenuRestricted()).toBe(false);
      expect(component.filteredProducts().length).toBe(3);
    });

    it('debe filtrar únicamente por categorías reales de la jornada activa sin botones de tiempos heredados', () => {
      const mockShiftMenu = {
        id: 'assign-1',
        cashShiftId: 'shift-open-uuid-1',
        menuId: 'tpl-1',
        menuName: 'Menú Ejecutivo',
        items: [
          {
            id: 'smi-1',
            dishId: 'p-1',
            dishName: 'Hamburguesa Doble',
            dishCode: 'HAMB-01',
            courseType: 'MAIN' as const,
            initialQuota: 10,
            currentQuota: 8,
            soldCount: 2,
            effectivePrice: 40,
            isSoldOut: false,
            version: 0,
            allowIndividualSale: true,
            isUnlimited: false,
          },
          {
            id: 'smi-3',
            dishId: 'p-3',
            dishName: 'Gaseosa Cola',
            dishCode: 'BEB-01',
            courseType: 'BEVERAGE' as const,
            initialQuota: 20,
            currentQuota: 15,
            soldCount: 5,
            effectivePrice: 10,
            isSoldOut: false,
            version: 0,
            allowIndividualSale: true,
            isUnlimited: false,
          },
        ],
      };
      component.shiftMenu.set(mockShiftMenu);
      component.activeBranchSession.set({
        id: 'sess-2',
        tenantId: 'tenant-1',
        branchId: 'branch-100',
        serviceDate: '2026-11-21',
        menuMode: 'DAILY_MENU',
        status: 'ACTIVE',
        createdAt: '2026-11-21T10:00:00Z',
      });
      fixture.detectChanges();

      expect(fixture.nativeElement.querySelector('[data-testid="daily-menu-banner"]')).toBeTruthy();
      expect(fixture.nativeElement.querySelector('[data-testid="filter-course-all"]')).toBeFalsy();
      expect(fixture.nativeElement.querySelector('[data-testid="toggle-daily-menu-mode"]')).toBeFalsy();
      expect(component.filteredProducts().length).toBe(2);

      // Filtrado por categoría real
      component.selectCategory('cat-2');
      expect(component.filteredProducts().length).toBe(1);
      expect(component.filteredProducts()[0].id).toBe('p-3');
    });

    it('debe ocultar del catálogo individual platos con allowIndividualSale=false pero mantenerlos en combos MENU_COURSE', () => {
      const dynamicCombo: ComboDto = {
        id: 'combo-lunch',
        categoryId: 'cat-1',
        code: 'ALM-DIN',
        name: 'Almuerzo Completo',
        basePrice: 25,
        isActive: true,
        items: [
          {
            id: 'ci-starter',
            name: 'Sopa del día',
            selectionMode: 'CHOICE',
            selectionSource: 'MENU_COURSE',
            courseType: 'STARTER',
            isRequired: true,
            quantity: 1,
            sortOrder: 1,
            options: [],
          },
          {
            id: 'ci-main',
            name: 'Segundo del día',
            selectionMode: 'CHOICE',
            selectionSource: 'MENU_COURSE',
            courseType: 'MAIN',
            isRequired: true,
            quantity: 1,
            sortOrder: 2,
            options: [],
          },
        ],
      };

      component.shiftMenu.set({
        id: 'assign-dyn',
        cashShiftId: 'shift-open-uuid-1',
        menuId: 'menu-lunch-1',
        menuName: 'Almuerzo Dinámico',
        combos: [dynamicCombo],
        items: [
          {
            id: 'smi-starter',
            dishId: 'p-1',
            dishName: 'Sopa de Maní',
            dishCode: 'SOP-01',
            courseType: 'STARTER',
            initialQuota: 20,
            currentQuota: 10,
            soldCount: 10,
            effectivePrice: 12,
            isSoldOut: false,
            version: 0,
            allowIndividualSale: false,
            isUnlimited: false,
          },
          {
            id: 'smi-main',
            dishId: 'p-3',
            dishName: 'Milanesa',
            dishCode: 'MIL-01',
            courseType: 'MAIN',
            initialQuota: 0,
            currentQuota: 0,
            soldCount: 25,
            effectivePrice: 22,
            isSoldOut: false,
            version: 0,
            allowIndividualSale: true,
            isUnlimited: true,
          },
        ],
      });

      // p-1 tiene allowIndividualSale=false -> oculto para venta suelta
      expect(component.filteredProducts().some((p) => p.id === 'p-1')).toBe(false);
      // p-3 tiene isUnlimited=true -> disponible sin quedar agotado aunque currentQuota=0
      const unlimitedProd = component.effectiveProducts().find((p) => p.id === 'p-3');
      expect(unlimitedProd?.isUnlimited).toBe(true);
      expect(unlimitedProd?.isSoldOut).toBe(false);
      expect(unlimitedProd?.quota).toBeNull();

      // Abrir modal de combo dinámico debe ofrecer p-1 en STARTER y p-3 en MAIN
      expect(component.filteredCombos().map((c) => c.id)).toContain('combo-lunch');
      component.onComboClicked(dynamicCombo);
      expect(component.showComboModal()).toBe(true);
      expect(component.comboSelections()['ci-starter']).toBe('p-1');
      expect(component.comboSelections()['ci-main']).toBe('p-3');

      component.confirmComboSelection();
      expect(mockPosService.addComboToCart).toHaveBeenCalledWith(
        dynamicCombo,
        1,
        ['p-1', 'p-3'],
        expect.stringContaining('Sopa de Maní'),
        [
          { slotLabel: 'Sopa del día', selectedDishId: 'p-1', selectedDishName: 'Sopa de Maní', quantity: 1, priceAdjustment: 0 },
          { slotLabel: 'Segundo del día', selectedDishId: 'p-3', selectedDishName: 'Milanesa', quantity: 1, priceAdjustment: 0 },
        ],
        'menu-lunch-1'
      );
    });
  });

  describe('Catálogo Visual, Selector Triple y Ergonomía POS (TASK-506 / ADR-0021 / PB-036)', () => {
    beforeEach(() => {
      localStorage.clear();
    });

    afterEach(() => {
      localStorage.clear();
    });

    it('debe conmutar entre los tres modos de vista: Galería (grid), Compacto (compact) y Lista (list)', () => {
      expect(component.catalogViewMode()).toBe('grid');
      expect(fixture.nativeElement.querySelector('[data-testid="catalog-grid-view"]')).toBeTruthy();

      // Cambiar a modo compacto
      const compactBtn = fixture.nativeElement.querySelector('[data-testid="view-mode-compact-btn"]') as HTMLButtonElement;
      compactBtn.click();
      fixture.detectChanges();

      expect(component.catalogViewMode()).toBe('compact');
      expect(fixture.nativeElement.querySelector('[data-testid="catalog-compact-view"]')).toBeTruthy();

      // Cambiar a modo lista
      const listBtn = fixture.nativeElement.querySelector('[data-testid="view-mode-list-btn"]') as HTMLButtonElement;
      listBtn.click();
      fixture.detectChanges();

      expect(component.catalogViewMode()).toBe('list');
      expect(fixture.nativeElement.querySelector('[data-testid="catalog-list-view"]')).toBeTruthy();

      // Volver a modo galería
      const gridBtn = fixture.nativeElement.querySelector('[data-testid="view-mode-grid-btn"]') as HTMLButtonElement;
      gridBtn.click();
      fixture.detectChanges();

      expect(component.catalogViewMode()).toBe('grid');
      expect(fixture.nativeElement.querySelector('[data-testid="catalog-grid-view"]')).toBeTruthy();
    });

    it('debe persistir el modo de vista seleccionado en localStorage por sucursal', () => {
      component.setCatalogViewMode('compact');
      expect(localStorage.getItem('pos_catalog_view_mode_branch-100')).toBe('compact');

      component.setCatalogViewMode('list');
      expect(localStorage.getItem('pos_catalog_view_mode_branch-100')).toBe('list');

      component.setCatalogViewMode('grid');
      expect(localStorage.getItem('pos_catalog_view_mode_branch-100')).toBe('grid');
    });

    it('debe recuperar el modo de vista desde localStorage al inicializar', () => {
      localStorage.setItem('pos_catalog_view_mode_branch-100', 'compact');
      component.initCatalogViewMode();
      expect(component.catalogViewMode()).toBe('compact');

      localStorage.setItem('pos_catalog_view_mode_branch-100', 'list');
      component.initCatalogViewMode();
      expect(component.catalogViewMode()).toBe('list');
    });

    it('debe registrar error de imagen y conmutar a fallback temático con emoji gastronómico', () => {
      const prod = sampleProducts[0]; // Hamburguesa Doble, categoryId: cat-1
      expect(component.hasImageError(prod)).toBe(false);

      // Simular error al cargar la imagen
      component.onImgError(prod);
      expect(component.hasImageError(prod)).toBe(true);

      // Obtener icono culinario según categoría
      const icon = component.getDishThematicIcon(prod);
      expect(icon).toBe('🍔');
    });

    it('debe renderizar la imagen del plato cuando está presente y el fallback temático cuando no tiene imagen', () => {
      const prodWithImg = {
        ...sampleProducts[0],
        imageUrl: '/uploads/dishes/hamb_test.webp',
      };
      const prodWithoutImg = {
        ...sampleProducts[1],
        imageUrl: null,
      };
      mockPosService.products.set([prodWithImg, prodWithoutImg]);
      component.setCatalogViewMode('grid');
      fixture.detectChanges();

      const images = fixture.nativeElement.querySelectorAll('[data-testid="dish-card-image"]');
      expect(images.length).toBe(1);
      expect(images[0].getAttribute('src')).toBe('/uploads/dishes/hamb_test.webp');

      const fallbacks = fixture.nativeElement.querySelectorAll('[data-testid="dish-card-fallback-icon"]');
      expect(fallbacks.length).toBe(1);
      expect(fallbacks[0].textContent).toContain('🍔');
    });
  });

  describe('Combos Dinámicos por Categoría 0..*, Complementos en Combos y Sugerencia de Apertura (TASK-708 / TASK-710)', () => {
    it('debe resolver dinámicamente platos de bloques CATEGORY y soportar cardinalidad 0..* con contadores', () => {
      mockPosService.products.set([
        {
          id: 'beb-1',
          categoryId: 'cat-2',
          code: 'BEB-01',
          name: 'Coca Cola',
          salePrice: 10,
          isAvailable: true,
        },
        {
          id: 'beb-2',
          categoryId: 'cat-2',
          code: 'BEB-02',
          name: 'Jugo Naranja',
          salePrice: 12,
          isAvailable: true,
        },
        {
          id: 'pos-1',
          categoryId: 'cat-dessert',
          code: 'POS-01',
          name: 'Flan Casero',
          salePrice: 14,
          isAvailable: true,
        },
      ]);

      const categoryCombo: ComboDto = {
        id: 'combo-cat-1',
        categoryId: 'cat-1',
        code: 'CMB-CAT',
        name: 'Combo Familiar Categoría',
        basePrice: 80,
        isActive: true,
        items: [
          {
            id: 'slot-beverages',
            name: 'Bebidas',
            selectionMode: 'CHOICE',
            selectionSource: 'CATEGORY',
            categoryId: 'cat-2',
            categoryName: 'Bebidas',
            minSelections: 1,
            maxSelections: 2,
            isRequired: true,
            quantity: 1,
            sortOrder: 1,
            options: [],
          },
          {
            id: 'slot-dessert',
            name: 'Postre Opcional',
            selectionMode: 'CHOICE',
            selectionSource: 'CATEGORY',
            categoryId: 'cat-dessert',
            categoryName: 'Postres',
            minSelections: 0,
            maxSelections: 1,
            isRequired: false,
            quantity: 1,
            sortOrder: 2,
            options: [],
          },
        ],
      };

      const drinkSlot = categoryCombo.items[0];
      const dessertSlot = categoryCombo.items[1];

      const drinkChoices = component.getComboItemChoices(drinkSlot);
      expect(drinkChoices.map((c) => c.dishId)).toEqual(['beb-1', 'beb-2']);

      component.onComboClicked(categoryCombo);
      fixture.detectChanges();
      expect(component.showComboModal()).toBe(true);

      // slot-beverages min=1 preselecciona beb-1 (1 unidad); slot-dessert min=0 queda vacío (0 unidades)
      expect(component.getSlotTotalSelected(drinkSlot)).toBe(1);
      expect(component.getSlotTotalSelected(dessertSlot)).toBe(0);

      // Incrementar beb-2 para completar 2 de 2 bebidas permitidas
      component.incrementComboDishCount(drinkSlot, 'beb-2');
      expect(component.getSlotTotalSelected(drinkSlot)).toBe(2);

      // Intentar exceder max=2 muestra error inline y no agrega una 3ra
      component.incrementComboDishCount(drinkSlot, 'beb-1');
      expect(component.getSlotTotalSelected(drinkSlot)).toBe(2);
      expect(component.comboValidationError()).toContain('Máximo 2 selección');

      component.confirmComboSelection();
      expect(mockPosService.addComboToCart).toHaveBeenCalledWith(
        categoryCombo,
        1,
        ['beb-1', 'beb-2'],
        expect.stringContaining('Bebidas: Coca Cola, Jugo Naranja'),
        [
          { slotLabel: 'Bebidas', selectedDishId: 'beb-1', selectedDishName: 'Coca Cola', quantity: 1, priceAdjustment: 0 },
          { slotLabel: 'Bebidas', selectedDishId: 'beb-2', selectedDishName: 'Jugo Naranja', quantity: 1, priceAdjustment: 0 },
        ],
        null
      );
      expect(component.showComboModal()).toBe(false);
    });

    it('debe omitir mensaje legado cuando categoría está vacía y permitir continuar si minSelections es 0', () => {
      const optionalEmptyCombo: ComboDto = {
        id: 'combo-empty-opt',
        categoryId: 'cat-1',
        code: 'CMB-OPT',
        name: 'Combo Postre Opcional',
        basePrice: 50,
        isActive: true,
        items: [
          {
            id: 'slot-empty-dessert',
            name: 'Postre',
            selectionMode: 'CHOICE',
            selectionSource: 'CATEGORY',
            categoryId: 'cat-sin-platos',
            categoryName: 'Postres',
            minSelections: 0,
            maxSelections: 1,
            isRequired: false,
            quantity: 1,
            sortOrder: 1,
            options: [],
          },
        ],
      };

      component.onComboClicked(optionalEmptyCombo);
      fixture.detectChanges();

      const modalText = fixture.nativeElement.querySelector('[data-testid="combo-selection-modal"]')?.textContent || '';
      expect(modalText).not.toContain('No hay platos cargados para');
      expect(modalText).toContain('opcional');

      component.confirmComboSelection();
      expect(mockPosService.addComboToCart).toHaveBeenCalled();
    });

    it('debe permitir seleccionar Grupos de Complementos asignados al combo y sumarlos al total', () => {
      const comboWithMods: ComboDto = {
        id: 'combo-mods',
        categoryId: 'cat-1',
        code: 'CMB-MOD',
        name: 'Combo Bacon',
        basePrice: 45,
        isActive: true,
        items: [
          {
            id: 'slot-fixed',
            name: 'Hamburguesa',
            selectionMode: 'FIXED',
            selectionSource: 'FIXED',
            defaultDishId: 'p-1',
            defaultDishName: 'Hamburguesa Doble',
            isRequired: true,
            quantity: 1,
            sortOrder: 1,
            options: [],
          },
        ],
        modifierGroups: [
          {
            id: 'mg-combo',
            name: 'Adicionales Combo',
            minSelectable: 0,
            maxSelectable: 2,
            isRequired: false,
            modifiers: [
              { id: 'm-tocino', name: 'Tocino Extra', additionalPrice: 6, sortOrder: 1 },
              { id: 'm-huevo', name: 'Huevo Frito', additionalPrice: 4, sortOrder: 2 },
            ],
          },
        ],
      };

      component.onComboClicked(comboWithMods);
      fixture.detectChanges();

      expect(component.showComboModal()).toBe(true);
      expect(fixture.nativeElement.querySelector('[data-testid="combo-modifiers-section"]')).toBeTruthy();

      component.toggleComboModifier(comboWithMods.modifierGroups![0], comboWithMods.modifierGroups![0].modifiers[0]);
      expect(component.comboModifierExtraTotal()).toBe(6);
      expect(component.selectedComboExtraPrice()).toBe(6);

      component.confirmComboSelection();
      expect(component.showComboModal()).toBe(false);
      expect(mockPosService.cartItems().length).toBe(1);
      expect(mockPosService.cartItems()[0]).toEqual(
        expect.objectContaining({
          comboId: 'combo-mods',
          unitPrice: 51,
          selectedModifiers: [expect.objectContaining({ modifierId: 'm-tocino', additionalPrice: 6 })],
        })
      );
    });

    it('debe preseleccionar el menú sugerido para hoy al abrir turno y soportar creación rápida inline', () => {
      mockFinanceService.hasOpenShift.set(false);
      const fullCatalogSystemMenu = {
        id: 'menu-system-full',
        name: 'Catálogo Completo',
        priceMode: 'INDIVIDUAL_ITEMS' as const,
        isActive: true,
        isTemplate: true,
        isFullCatalog: true,
        items: [],
      };
      const fridayMenu = {
        id: 'menu-friday',
        name: 'Menú Viernes Grill',
        defaultDayOfWeek: 'FRIDAY',
        isDefaultForToday: true,
        priceMode: 'INDIVIDUAL_ITEMS' as const,
        isActive: true,
        isTemplate: true,
        isFullCatalog: false,
        items: [
          {
            id: 'dmi-1',
            dishId: 'p-1',
            dishName: 'Hamburguesa Doble',
            dishCode: 'HAMB-01',
            suggestedQuota: 15,
            overridePrice: 32,
            sortOrder: 1,
            allowIndividualSale: true,
            isUnlimited: false,
          },
        ],
      };

      mockCatalogService.getDailyMenus.mockReturnValue(of([fullCatalogSystemMenu, fridayMenu]));
      mockCatalogService.getSuggestedMenu.mockReturnValue(
        of({
          branchId: 'branch-100',
          branchTimezone: 'America/La_Paz',
          serviceDate: '2026-11-20',
          dayOfWeek: 'FRIDAY',
          suggestedMenu: fridayMenu,
          fallbackFullCatalogMenu: fullCatalogSystemMenu,
          hasDefaultForToday: true,
        })
      );

      component.openOpenShiftModal();
      fixture.detectChanges();

      expect(component.selectedMenuTemplateId()).toBe('menu-friday');
      const badge = fixture.nativeElement.querySelector('[data-testid="suggested-menu-badge"]');
      expect(badge?.textContent).toContain('Sugerido para hoy');

      // Carta Completa sistema no se duplica como segunda opción (solo option "" + menús custom)
      const options = Array.from(
        fixture.nativeElement.querySelectorAll('[data-testid="select-menu-template"] option')
      ) as HTMLOptionElement[];
      expect(options.length).toBe(2);
      expect(options[0].value).toBe('');

      // Cambiar libremente a Carta Completa ("") sigue funcionando
      component.onMenuTemplateChange('');
      expect(component.selectedMenuTemplateId()).toBe('');

      // Creación rápida inline (+ Crear nuevo menú)
      const createdQuick = {
        ...fridayMenu,
        id: 'menu-quick-new',
        name: 'Menú Express Hoy',
        isDefaultForToday: false,
      };
      mockCatalogService.createDailyMenu.mockReturnValue(of(createdQuick));

      component.toggleQuickCreateMenu();
      component.quickMenuName.set('Menú Express Hoy');
      component.addDishToQuickMenu(sampleProducts[0]);
      component.saveQuickMenu();

      expect(mockCatalogService.createDailyMenu).toHaveBeenCalledWith(
        expect.objectContaining({
          name: 'Menú Express Hoy',
          items: expect.arrayContaining([expect.objectContaining({ dishId: 'p-1' })]),
        })
      );
      expect(component.selectedMenuTemplateId()).toBe('menu-quick-new');
    });
  });

  describe('Parámetros POS dinámicos y overridePrice del Menú del Turno (TASK-711)', () => {
    const buildPosParam = (
      key: string,
      type: 'BOOLEAN' | 'DOUBLE',
      defaultValue: string,
      effectiveValue: string
    ) => ({
      key,
      name: key,
      description: '',
      type,
      category: 'POS' as const,
      scope: 'BRANCH' as const,
      inheritedFrom: 'TENANT' as const,
      defaultValue,
      effectiveValue,
      isOverridden: effectiveValue !== defaultValue,
      criticality: 'MEDIUM' as const,
      requiresRestart: false,
      options: [],
    });

    it('debe ocultar y bloquear SCHEDULED_PICKUP cuando pos.allow_scheduled_pickup es false', () => {
      const configService = TestBed.inject(ConfigurationService);
      vi.spyOn(configService, 'loadParameters').mockReturnValue(
        of([buildPosParam('pos.allow_scheduled_pickup', 'BOOLEAN', 'true', 'false')])
      );

      component.selectedOrderType.set('SCHEDULED_PICKUP');
      component.loadPosParameters('branch-100');
      fixture.detectChanges();

      expect(component.allowScheduledPickup()).toBe(false);
      // Debe revertir a DINE_IN si estaba en SCHEDULED_PICKUP
      expect(component.selectedOrderType()).toBe('DINE_IN');

      // Botón oculto en topbar
      const topbarPickup = fixture.nativeElement.querySelector('[data-testid="topbar-modality-pickup"]');
      expect(topbarPickup).toBeNull();

      // Llamada programática bloqueada
      component.setOrderType('SCHEDULED_PICKUP');
      expect(component.selectedOrderType()).toBe('DINE_IN');
    });

    it('debe precargar pos.delivery_fee_default al elegir DELIVERY cuando pos.delivery_fee_enabled es true y desactivar auto-tarifa cuando es false', () => {
      const configService = TestBed.inject(ConfigurationService);
      const loadSpy = vi.spyOn(configService, 'loadParameters');

      // Caso 1: delivery_fee_enabled = true, delivery_fee_default = 14.50
      loadSpy.mockReturnValue(
        of([
          buildPosParam('pos.delivery_fee_enabled', 'BOOLEAN', 'false', 'true'),
          buildPosParam('pos.delivery_fee_default', 'DOUBLE', '0.00', '14.50'),
        ])
      );

      component.loadPosParameters('branch-100');
      component.setOrderType('DELIVERY');
      fixture.detectChanges();

      expect(component.deliveryFeeEnabled()).toBe(true);
      expect(component.deliveryFeeDefault()).toBe(14.5);
      expect(component.deliveryFee()).toBe(14.5);

      // Caso 2: delivery_fee_enabled = false desactiva tarifa automática aunque exista default
      loadSpy.mockReturnValue(
        of([
          buildPosParam('pos.delivery_fee_enabled', 'BOOLEAN', 'false', 'false'),
          buildPosParam('pos.delivery_fee_default', 'DOUBLE', '0.00', '14.50'),
        ])
      );

      component.loadPosParameters('branch-100');
      component.setOrderType('TAKEOUT');
      component.setOrderType('DELIVERY');
      expect(component.deliveryFeeEnabled()).toBe(false);
      expect(component.deliveryFee()).toBe(0);
    });

    it('debe reflejar overridePrice y cupos del shiftMenu en effectiveProducts', () => {
      component.shiftMenu.set({
        id: 'sm-override',
        menuName: 'Menú con Override',
        items: [
          {
            id: 'smi-1',
            dishId: 'p-1',
            dishName: 'Hamburguesa Doble',
            dishCode: 'HAMB-01',
            initialQuota: 10,
            currentQuota: 7,
            soldCount: 3,
            effectivePrice: 35,
            isSoldOut: false,
            version: 1,
            allowIndividualSale: true,
            isUnlimited: false,
            overridePrice: 28.5,
          } as ShiftMenuDto['items'][number] & { overridePrice?: number },
        ],
      });
      fixture.detectChanges();

      const p1 = component.effectiveProducts().find((p) => p.id === 'p-1');
      expect(p1?.salePrice).toBe(28.5);
      expect(p1?.quota).toBe(7);
    });
  });

  describe('TASK-714 & TASK-715: Reglas de Precios Condicionales y Descuentos Granulares', () => {
    it('debe mostrar chip/aviso sutil si hay reglas auto-aplicadas', () => {
      mockPosService.autoAppliedRules.set([
        { ruleId: 'rule-auto-1', ruleName: 'Promo Viernes 10%', discountAmount: 15 },
      ]);
      fixture.detectChanges();

      const banner = fixture.nativeElement.querySelector('[data-testid="auto-applied-rules-banner"]');
      expect(banner).toBeTruthy();
      expect(banner.textContent).toContain('Promo Viernes 10%');
    });

    it('debe mostrar banner con botón Aplicar y Omitir para regla pendiente no automática', () => {
      const pendingRule = { ruleId: 'rule-pend-1', ruleName: 'Combo Hamburguesa + Bebida', discountAmount: 5 };
      mockPosService.pendingRulesToConfirm.set([pendingRule]);
      fixture.detectChanges();

      const banner = fixture.nativeElement.querySelector('[data-testid="pending-rule-banner"]');
      expect(banner).toBeTruthy();
      expect(banner.textContent).toContain('Combo Hamburguesa + Bebida');

      const applyBtn = fixture.nativeElement.querySelector('[data-testid="apply-rule-btn"]');
      expect(applyBtn).toBeTruthy();
      applyBtn.click();
      expect(mockPosService.applyConditionalRule).toHaveBeenCalledWith(pendingRule);

      const dismissBtn = fixture.nativeElement.querySelector('[data-testid="dismiss-rule-btn"]');
      expect(dismissBtn).toBeTruthy();
      dismissBtn.click();
      expect(mockPosService.dismissConditionalRule).toHaveBeenCalledWith('rule-pend-1');
    });

    it('debe mostrar advertencia si el precio ingresado está por debajo del costo base', () => {
      mockPosService.catalogBaseCosts.set({ 'p-1': 25.0 });
      mockPosService.cartItems.set([
        {
          dishId: 'p-1',
          code: 'HAMB-01',
          name: 'Hamburguesa Doble',
          unitPrice: 20.0,
          quantity: 1,
          subtotal: 20.0,
          priceOverridden: true,
          originalUnitPrice: 35.0,
        },
      ]);
      fixture.detectChanges();

      const warning = fixture.nativeElement.querySelector('[data-testid="below-cost-warning"]');
      expect(warning).toBeTruthy();
      expect(warning.textContent).toContain('Bajo costo');
    });

    it('debe abrir modal de descuento por ítem y llamar a setItemDiscount', () => {
      mockPosService.cartItems.set([
        {
          dishId: 'p-1',
          code: 'HAMB-01',
          name: 'Hamburguesa Doble',
          unitPrice: 35.0,
          quantity: 1,
          subtotal: 35.0,
        },
      ]);
      fixture.detectChanges();

      component.openItemDiscountModal(0);
      expect(component.showItemDiscountModal()).toBe(true);

      component.itemDiscountType.set('PERCENTAGE');
      component.itemDiscountValue.set(10);
      component.confirmItemDiscount();

      expect(mockPosService.setItemDiscount).toHaveBeenCalledWith(0, 'PERCENTAGE', 10);
      expect(component.showItemDiscountModal()).toBe(false);
    });

    it('debe abrir modal de precio libre y llamar a overrideItemPrice', () => {
      mockPosService.cartItems.set([
        {
          dishId: 'p-1',
          code: 'HAMB-01',
          name: 'Hamburguesa Doble',
          unitPrice: 35.0,
          quantity: 1,
          subtotal: 35.0,
        },
      ]);
      fixture.detectChanges();

      component.openItemPriceOverrideModal(0);
      expect(component.showItemPriceOverrideModal()).toBe(true);

      component.overridePriceInput.set(30.0);
      component.confirmItemPriceOverride();

      expect(mockPosService.overrideItemPrice).toHaveBeenCalledWith(0, 30.0);
      expect(component.showItemPriceOverrideModal()).toBe(false);
    });

    it('debe abrir modal de descuento general y llamar a setOrderDiscount', () => {
      component.openOrderDiscountModal();
      expect(component.showOrderDiscountModal()).toBe(true);

      component.orderDiscountTypeInput.set('FIXED');
      component.orderDiscountValueInput.set(15);
      component.confirmOrderDiscount();

      expect(mockPosService.setOrderDiscount).toHaveBeenCalledWith('FIXED', 15);
      expect(component.showOrderDiscountModal()).toBe(false);
    });
  });

  describe('POS Agnóstico y Panel Derecho de 3 Vistas (TASK-907 / Stitch)', () => {
    it('no debe renderizar h1 propio en el POS y debe alternar las 3 vistas en el panel derecho', async () => {
      expect(fixture.nativeElement.querySelector('h1')).toBeFalsy();

      mockPosService.totalAmount.set(220);
      mockPosService.cartItems.set([
        {
          dishId: 'srv-1',
          code: 'SRV-001',
          name: 'Mensualidad Full',
          unitPrice: 220,
          quantity: 1,
          subtotal: 220,
          itemType: 'SERVICE',
        },
      ]);
      fixture.detectChanges();

      expect(component.rightPanelView()).toBe('cart');
      const checkoutBtn = fixture.nativeElement.querySelector('[data-testid="open-checkout-btn"]') as HTMLButtonElement;
      checkoutBtn.click();
      fixture.detectChanges();

      expect(component.rightPanelView()).toBe('payment');
      expect(fixture.nativeElement.querySelector('[data-testid="pos-payment-panel"]')).toBeTruthy();
      expect(fixture.nativeElement.querySelector('[data-testid="confirm-checkout-btn"]')).toBeTruthy();

      mockPosService.checkout.mockResolvedValue({
        id: 'ord-srv-1',
        branchId: 'branch-100',
        ticketNumber: 'T-9001',
        orderStatus: 'PAID',
        paymentMethod: 'CASH',
        totalAmount: 220,
        createdAt: new Date().toISOString(),
        items: [],
      } as OrderDto);

      await component.confirmCheckout();
      fixture.detectChanges();

      expect(component.rightPanelView()).toBe('confirmation');
      expect(fixture.nativeElement.querySelector('[data-testid="pos-confirmation-view"]')).toBeTruthy();
    });

    it('debe respetar pos.order_mode_visibility (PHYSICAL_ITEMS_ONLY / HIDDEN) y pos.enabled_order_modes', () => {
      const configService = TestBed.inject(ConfigurationService);
      vi.spyOn(configService, 'loadParameters').mockReturnValue(
        of([
          { key: 'pos.order_mode_visibility', defaultValue: 'ALWAYS', effectiveValue: 'PHYSICAL_ITEMS_ONLY' },
          { key: 'pos.enabled_order_modes', defaultValue: 'DINE_IN,TAKEOUT,SCHEDULED_PICKUP,DELIVERY', effectiveValue: 'TAKEOUT,DELIVERY' },
        ]) as unknown as ReturnType<ConfigurationService['loadParameters']>
      );

      component.loadPosParameters('branch-100');
      mockPosService.cartItems.set([
        {
          dishId: 'srv-1',
          code: 'SRV-001',
          name: 'Pase Diario',
          unitPrice: 25,
          quantity: 1,
          subtotal: 25,
          itemType: 'SERVICE',
        },
      ]);
      fixture.detectChanges();

      expect(component.showOrderModeBar()).toBe(false);
      expect(fixture.nativeElement.querySelector('[data-testid="pos-topbar-modality-selector"]')).toBeFalsy();
      expect(fixture.nativeElement.querySelector('[data-testid="pos-service-only-badge"]')).toBeFalsy();

      mockPosService.cartItems.set([
        {
          dishId: 'p-1',
          code: 'HAMB-01',
          name: 'Hamburguesa Doble',
          unitPrice: 35,
          quantity: 1,
          subtotal: 35,
          itemType: 'PHYSICAL_PRODUCT',
        },
      ]);
      fixture.detectChanges();

      expect(component.showOrderModeBar()).toBe(true);
      expect(fixture.nativeElement.querySelector('[data-testid="topbar-modality-dine-in"]')).toBeFalsy();
      expect(fixture.nativeElement.querySelector('[data-testid="topbar-modality-takeout"]')).toBeTruthy();
      expect(fixture.nativeElement.querySelector('[data-testid="topbar-modality-delivery"]')).toBeTruthy();
    });
  });

  describe('Stitch Checkout Mini Summary & Terminología Agnóstica (TASK-918 / TASK-914B)', () => {
    it('debe renderizar resumen compacto de ítems en la vista Confirmar Pago y eliminar terminología Comanda', () => {
      mockPosService.cartItems.set([
        {
          dishId: 'p-1',
          code: 'MEM-01',
          name: 'Plan Mensual Full',
          unitPrice: 180,
          quantity: 1,
          subtotal: 180,
          itemType: 'SERVICE',
        },
        {
          dishId: 'p-2',
          code: 'BEB-01',
          name: 'Agua Mineral 500ml',
          unitPrice: 10,
          quantity: 2,
          subtotal: 20,
          itemType: 'PHYSICAL_PRODUCT',
        },
      ]);
      component.showCheckoutModal.set(true);
      fixture.detectChanges();

      const summary = fixture.nativeElement.querySelector('[data-testid="checkout-mini-items-summary"]') as HTMLElement;
      expect(summary).toBeTruthy();
      expect(summary.textContent).toContain('1×');
      expect(summary.textContent).toContain('Plan Mensual Full');
      expect(summary.textContent).toContain('Bs. 180.00');
      expect(summary.textContent).toContain('2×');
      expect(summary.textContent).toContain('Agua Mineral 500ml');
      expect(summary.textContent).toContain('Bs. 20.00');

      const rootText = (fixture.nativeElement as HTMLElement).textContent?.toLowerCase() ?? '';
      expect(rootText).not.toContain('comanda');
    });
  });

  describe('Pago Mixto y Parámetros de Métodos de Pago (TASK-1002)', () => {
    it('debe ocultar métodos deshabilitados y el botón Pago Mixto cuando pos.mixed_payment_enabled es false', () => {
      const configService = TestBed.inject(ConfigurationService);
      vi.spyOn(configService, 'loadParameters').mockReturnValue(
        of([
          { key: 'pos.enabled_payment_methods', defaultValue: 'CASH,QR,CARD,TRANSFER', effectiveValue: 'CASH,QR' },
          { key: 'pos.mixed_payment_enabled', defaultValue: 'true', effectiveValue: 'false' },
        ]) as unknown as ReturnType<ConfigurationService['loadParameters']>
      );

      component.loadPosParameters('branch-100');
      mockPosService.cartItems.set([
        { dishId: 'p-1', code: 'BEB-01', name: 'Agua', unitPrice: 20, quantity: 1, subtotal: 20 },
      ]);
      mockPosService.totalAmount.set(20);
      component.openCheckoutModal();
      fixture.detectChanges();

      expect(fixture.nativeElement.querySelector('[data-testid="pay-method-CASH"]')).toBeTruthy();
      expect(fixture.nativeElement.querySelector('[data-testid="pay-method-QR"]')).toBeTruthy();
      expect(fixture.nativeElement.querySelector('[data-testid="pay-method-CARD"]')).toBeNull();
      expect(fixture.nativeElement.querySelector('[data-testid="pay-method-TRANSFER"]')).toBeNull();
      expect(fixture.nativeElement.querySelector('[data-testid="toggle-mixed-payment-btn"]')).toBeNull();
    });

    it('debe cobrar en modo Pago Mixto calculando vuelto solo sobre efectivo y enviando montos netos en payments[]', async () => {
      const configService = TestBed.inject(ConfigurationService);
      vi.spyOn(configService, 'loadParameters').mockReturnValue(
        of([
          { key: 'pos.enabled_payment_methods', defaultValue: 'CASH,QR,CARD,TRANSFER', effectiveValue: 'CASH,QR,CARD' },
          { key: 'pos.mixed_payment_enabled', defaultValue: 'true', effectiveValue: 'true' },
        ]) as unknown as ReturnType<ConfigurationService['loadParameters']>
      );

      component.loadPosParameters('branch-100');
      mockPosService.cartItems.set([
        { dishId: 'p-1', code: 'MEM-01', name: 'Mensualidad', unitPrice: 100, quantity: 1, subtotal: 100 },
      ]);
      mockPosService.totalAmount.set(100);
      component.openCheckoutModal();
      fixture.detectChanges();

      const mixedBtn = fixture.nativeElement.querySelector('[data-testid="toggle-mixed-payment-btn"]') as HTMLButtonElement;
      expect(mixedBtn).toBeTruthy();
      mixedBtn.click();
      fixture.detectChanges();

      // Por defecto inicia con 2 líneas habilitadas (CASH y QR). Ajustar QR=60 y CASH=50 (vuelto=10)
      component.setMixedLineMethod(0, 'QR');
      component.setMixedLineAmount(0, 60);
      component.setMixedLineMethod(1, 'CASH');
      component.setMixedLineAmount(1, 50);
      fixture.detectChanges();

      expect(component.isPaymentValid()).toBe(true);
      expect(component.changeAmount()).toBe(10);

      mockPosService.checkout.mockResolvedValue({
        id: 'ord-mix-1',
        branchId: 'branch-100',
        ticketNumber: 'T-5001',
        orderStatus: 'PAID',
        paymentMethod: 'MIXED',
        payments: [
          { paymentMethod: 'QR', amount: 60 },
          { paymentMethod: 'CASH', amount: 40 },
        ],
        totalAmount: 100,
        createdAt: new Date().toISOString(),
        items: [],
      } as OrderDto);

      await component.confirmCheckout();
      fixture.detectChanges();

      expect(mockPosService.checkout).toHaveBeenCalledWith(
        'MIXED',
        expect.anything(),
        'branch-100',
        expect.anything(),
        expect.anything(),
        expect.anything(),
        expect.anything(),
        expect.anything(),
        expect.anything(),
        expect.anything(),
        null,
        [
          { paymentMethod: 'QR', amount: 60 },
          { paymentMethod: 'CASH', amount: 40 },
        ]
      );
      expect(component.ticketChangeAmount()).toBe(10);
      const html = component.receiptPreviewRawHtml();
      expect(html).toContain('QR');
      expect(html).toContain('60.00');
    });

    it('debe excluir métodos ya elegidos en otras filas de Pago Mixto y limitar líneas al máximo configurado', () => {
      const configService = TestBed.inject(ConfigurationService);
      vi.spyOn(configService, 'loadParameters').mockReturnValue(
        of([
          { key: 'pos.enabled_payment_methods', defaultValue: 'CASH,QR,CARD,TRANSFER', effectiveValue: 'CASH,QR,CARD' },
          { key: 'pos.mixed_payment_enabled', defaultValue: 'true', effectiveValue: 'true' },
        ]) as unknown as ReturnType<ConfigurationService['loadParameters']>
      );
      component.loadPosParameters('branch-100');
      mockPosService.cartItems.set([
        { dishId: 'p-1', code: 'HAMB-01', name: 'Hamburguesa Doble', unitPrice: 90, quantity: 1, subtotal: 90 },
      ]);
      mockPosService.totalAmount.set(90);

      fixture.detectChanges();
      component.openCheckoutModal();
      component.toggleMixedPaymentMode();
      fixture.detectChanges();

      const select0 = fixture.nativeElement.querySelector('[data-testid="mixed-method-select-0"]') as HTMLSelectElement;
      const select1 = fixture.nativeElement.querySelector('[data-testid="mixed-method-select-1"]') as HTMLSelectElement;
      const options0 = Array.from(select0.options).map((o) => o.value);
      const options1 = Array.from(select1.options).map((o) => o.value);

      // Combo 0 muestra todos los habilitados; Combo 1 excluye el método elegido en Combo 0 (CASH)
      expect(options0).toEqual(['CASH', 'QR', 'CARD']);
      expect(options1).toEqual(['QR', 'CARD']);

      // Si Combo 0 cambia a QR, Combo 1 rota automáticamente sin duplicar
      component.setMixedLineMethod(0, 'QR');
      fixture.detectChanges();
      expect(component.mixedPaymentLines()[0].paymentMethod).toBe('QR');
      expect(component.mixedPaymentLines()[1].paymentMethod).not.toBe('QR');

      // Intentar asignar QR duplicado en fila 1 (ya elegido previamente en fila 0) no debe permitirse
      const currentRow1 = component.mixedPaymentLines()[1].paymentMethod;
      component.setMixedLineMethod(1, 'QR');
      expect(component.mixedPaymentLines()[1].paymentMethod).toBe(currentRow1);

      // Restaurar fila 0 -> CASH, fila 1 -> QR y agregar tercera línea (solo queda CARD en Combo 2)
      component.setMixedLineMethod(0, 'CASH');
      component.setMixedLineMethod(1, 'QR');
      fixture.detectChanges();

      const addBtn = fixture.nativeElement.querySelector('[data-testid="add-mixed-payment-line-btn"]') as HTMLButtonElement;
      expect(addBtn).toBeTruthy();
      addBtn.click();
      fixture.detectChanges();

      const select2 = fixture.nativeElement.querySelector('[data-testid="mixed-method-select-2"]') as HTMLSelectElement;
      expect(Array.from(select2.options).map((o) => o.value)).toEqual(['CARD']);
      expect(component.mixedPaymentLines().length).toBe(3);
      expect(component.mixedPaymentLines().map((l) => l.paymentMethod)).toEqual(['CASH', 'QR', 'CARD']);
      expect(fixture.nativeElement.querySelector('[data-testid="add-mixed-payment-line-btn"]')).toBeNull();

      component.addMixedPaymentLine();
      expect(component.mixedPaymentLines().length).toBe(3);
    });
  });

  describe('Favoritos fijables por cajero y Venta Exprés Pase Diario (TASK-1005)', () => {
    beforeEach(() => {
      localStorage.clear();
    });

    afterEach(() => {
      localStorage.clear();
    });

    it('permite fijar y desfijar favoritos en tarjetas, muestra barra superior y agrega en 1 clic', () => {
      fixture.detectChanges();

      expect(fixture.nativeElement.querySelector('[data-testid="pos-favorites-bar"]')).toBeNull();

      const starBtn = fixture.nativeElement.querySelector('[data-testid="fav-toggle-HAMB-01"]') as HTMLButtonElement;
      expect(starBtn).toBeTruthy();
      starBtn.click();
      fixture.detectChanges();

      const favBar = fixture.nativeElement.querySelector('[data-testid="pos-favorites-bar"]') as HTMLElement;
      expect(favBar).toBeTruthy();
      expect(favBar.textContent).toContain('Hamburguesa Doble');

      const quickBtn = fixture.nativeElement.querySelector('[data-testid="fav-quick-btn-HAMB-01"]') as HTMLButtonElement;
      quickBtn.click();
      expect(mockPosService.addToCart).toHaveBeenCalledWith(expect.objectContaining({ id: 'p-1', code: 'HAMB-01' }));

      const unpinBtn = fixture.nativeElement.querySelector('[data-testid="fav-unpin-btn-HAMB-01"]') as HTMLButtonElement;
      unpinBtn.click();
      fixture.detectChanges();
      expect(fixture.nativeElement.querySelector('[data-testid="pos-favorites-bar"]')).toBeNull();
    });

    it('filtra favoritos fijados según la Lista de Ventas activa cuando la jornada está restringida', () => {
      component.toggleFavorite('p-1');
      component.toggleFavorite('p-3');

      component.activeBranchSession.set({
        id: 'sess-1',
        branchId: 'branch-100',
        menuMode: 'DAILY_MENU',
        status: 'OPEN',
        openedAt: new Date().toISOString(),
      } as never);
      component.shiftMenu.set({
        id: 'sm-1',
        menuId: 'm-1',
        menuName: 'Lista Gimnasio',
        items: [
          {
            dishId: 'p-3',
            dishName: 'Gaseosa Cola',
            dishCode: 'BEB-01',
            salePrice: 10,
            currentQuota: 10,
            isUnlimited: true,
            isSoldOut: false,
            allowIndividualSale: true,
          },
        ],
        combos: [],
      } as unknown as ShiftMenuDto);
      fixture.detectChanges();

      const favBar = fixture.nativeElement.querySelector('[data-testid="pos-favorites-bar"]') as HTMLElement;
      expect(favBar).toBeTruthy();
      expect(favBar.textContent).toContain('Gaseosa Cola');
      expect(favBar.textContent).not.toContain('Hamburguesa Doble');
    });

    it('permite cobro exprés de Pase Diario fijado sin seleccionar cliente', async () => {
      const dayPass: CachedProduct = {
        id: 'p-daypass',
        categoryId: 'cat-2',
        code: 'PASE-01',
        name: 'Pase Diario Gimnasio',
        salePrice: 25,
        isAvailable: true,
        isUnlimited: true,
        itemType: 'SERVICE',
      };
      mockPosService.products.set([...sampleProducts, dayPass]);
      fixture.detectChanges();

      const starBtn = fixture.nativeElement.querySelector('[data-testid="fav-toggle-PASE-01"]') as HTMLButtonElement;
      starBtn.click();
      fixture.detectChanges();

      mockPosService.addToCart.mockImplementationOnce(() => {
        mockPosService.cartItems.set([
          { dishId: 'p-daypass', code: 'PASE-01', name: 'Pase Diario Gimnasio', unitPrice: 25, quantity: 1, subtotal: 25, itemType: 'SERVICE' },
        ]);
        mockPosService.totalAmount.set(25);
      });
      const quickBtn = fixture.nativeElement.querySelector('[data-testid="fav-quick-btn-PASE-01"]') as HTMLButtonElement;
      quickBtn.click();
      fixture.detectChanges();

      component.customerId.set(null);
      component.openCheckoutModal();
      component.selectedPaymentMethod.set('CASH');
      component.receivedAmount.set(25);

      mockPosService.checkout.mockResolvedValue({
        id: 'ord-daypass-1',
        branchId: 'branch-100',
        ticketNumber: 'T-7701',
        orderStatus: 'PAID',
        paymentMethod: 'CASH',
        totalAmount: 25,
        createdAt: new Date().toISOString(),
        items: [],
      } as OrderDto);

      await component.confirmCheckout();
      expect(mockPosService.checkout).toHaveBeenCalledTimes(1);
      const checkoutArgs = mockPosService.checkout.mock.calls[0];
      expect(checkoutArgs[0]).toBe('CASH');
      expect(checkoutArgs[2]).toBe('branch-100');
      expect(checkoutArgs[10]).toBeFalsy();
      expect(component.showTicketModal()).toBe(true);
    });
  });

  describe('Carritos en Espera Locales y Handoff POS (TASK-1012)', () => {
    beforeEach(() => {
      localStorage.clear();
    });

    it('debe poner el carrito actual en espera y limpiar la comanda activa', () => {
      mockPosService.cartItems.set([
        { dishId: 'p-1', code: 'HAMB-01', name: 'Hamburguesa Doble', unitPrice: 35, quantity: 1, subtotal: 35 },
      ]);
      mockPosService.totalItemsCount.set(1);
      mockPosService.totalAmount.set(35);
      component.customerId.set('cust-77');
      component.customerName.set('Carlos Socio');
      fixture.detectChanges();

      const parkBtn = fixture.nativeElement.querySelector('[data-testid="pos-park-cart-btn"]') as HTMLButtonElement;
      expect(parkBtn).toBeTruthy();
      parkBtn.click();
      fixture.detectChanges();

      expect(mockPosService.clearCart).toHaveBeenCalledTimes(1);
      const heldBtn = fixture.nativeElement.querySelector('[data-testid="pos-held-carts-btn"]') as HTMLElement;
      expect(heldBtn.textContent).toContain('En Espera (1)');
    });

    it('debe restaurar directamente un carrito en espera cuando el carrito actual está vacío', () => {
      component.posHeldCartsService.setContext('tenant-1', 'branch-100', 'usr-1');
      component.posHeldCartsService.parkCart({
        label: 'Ana · Plan Mensual',
        source: 'CUSTOMERS',
        customer: { id: 'cust-10', fullName: 'Ana Pérez', documentNumber: '887766' },
        items: [{ dishId: 'p-1', code: 'HAMB-01', name: 'Hamburguesa Doble', unitPrice: 35, quantity: 2 }],
      });
      mockPosService.cartItems.set([]);
      fixture.detectChanges();

      const heldBtn = fixture.nativeElement.querySelector('[data-testid="pos-held-carts-btn"]') as HTMLButtonElement;
      heldBtn.click();
      fixture.detectChanges();

      const resumeBtn = fixture.nativeElement.querySelector('[data-testid="pos-held-resume-btn"]') as HTMLButtonElement;
      expect(resumeBtn).toBeTruthy();
      resumeBtn.click();
      fixture.detectChanges();

      expect(mockPosService.addToCart).toHaveBeenCalledTimes(1);
      expect(component.customerId()).toBe('cust-10');
      expect(component.customerName()).toBe('Ana Pérez');
      expect(component.posHeldCartsService.heldCount()).toBe(0);
    });

    it('debe pedir confirmación antes de sobrescribir un carrito activo no vacío al retomar', () => {
      mockPosService.cartItems.set([
        { dishId: 'p-3', code: 'BEB-01', name: 'Gaseosa Cola', unitPrice: 10, quantity: 1, subtotal: 10 },
      ]);
      mockPosService.totalItemsCount.set(1);

      component.posHeldCartsService.setContext('tenant-1', 'branch-100', 'usr-1');
      component.posHeldCartsService.parkCart({
        label: 'Pedido Pendiente',
        source: 'SUBSCRIPTIONS',
        customer: { id: 'cust-20', fullName: 'Luis Gómez' },
        items: [{ dishId: 'p-1', code: 'HAMB-01', name: 'Hamburguesa Doble', unitPrice: 35, quantity: 1 }],
      });
      fixture.detectChanges();

      (fixture.nativeElement.querySelector('[data-testid="pos-held-carts-btn"]') as HTMLButtonElement).click();
      fixture.detectChanges();

      (fixture.nativeElement.querySelector('[data-testid="pos-held-resume-btn"]') as HTMLButtonElement).click();
      fixture.detectChanges();

      const overwriteModal = fixture.nativeElement.querySelector('[data-testid="pos-held-overwrite-modal"]');
      expect(overwriteModal).toBeTruthy();

      // Guardar actual en espera y cargar el elegido
      (fixture.nativeElement.querySelector('[data-testid="pos-overwrite-save-current-btn"]') as HTMLButtonElement).click();
      fixture.detectChanges();

      expect(mockPosService.clearCart).toHaveBeenCalled();
      expect(component.customerId()).toBe('cust-20');
      expect(component.posHeldCartsService.heldCount()).toBe(1);
      expect(component.posHeldCartsService.heldCarts()[0].items[0].dishId).toBe('p-3');
    });

    it('reemplaza Limpiar Cola ciego por inspector de cola offline (BUG-1010)', () => {
      mockPosService.pendingCount.set(1);
      (mockPosService as unknown as { pendingOrders?: ReturnType<typeof signal> }).pendingOrders?.set([
        {
          localId: 11,
          clientTransactionId: 'tx-off-1',
          syncStatus: 'PENDING',
          createdAt: '2026-12-09T12:00:00Z',
          ticketNumber: 'LOCAL-1001',
          totalAmount: 250,
          orderData: {
            branchId: 'branch-100',
            paymentMethod: 'CASH',
            clientTransactionId: 'tx-off-1',
            customerName: 'Dennar',
            items: [{ dishId: 'p-1', quantity: 1, unitPrice: 250 }],
          },
        },
      ]);
      fixture.detectChanges();

      expect(fixture.nativeElement.querySelector('[data-testid="clear-offline-queue-btn"]')).toBeFalsy();
      const inspectBtn = fixture.nativeElement.querySelector('[data-testid="inspect-offline-queue-btn"]') as HTMLButtonElement;
      expect(inspectBtn).toBeTruthy();
      inspectBtn.click();
      fixture.detectChanges();

      const drawer = fixture.nativeElement.querySelector('[data-testid="pos-offline-queue-drawer"]') as HTMLElement;
      expect(drawer).toBeTruthy();
      expect(drawer.textContent).toContain('LOCAL-1001');
      expect(drawer.textContent).toContain('250.00');
    });

    it('muestra emoji de categoría en Compacto, Lista y barra de Favoritos, y destaca montos e iconos en Confirmar Pago (TASK-1018)', () => {
      localStorage.clear();
      component.toggleFavorite('p-1');

      component.setCatalogViewMode('compact');
      fixture.detectChanges();
      expect(fixture.nativeElement.querySelector('[data-testid="fav-dish-icon"]')).toBeTruthy();
      expect(fixture.nativeElement.querySelector('[data-testid="compact-dish-icon"]')).toBeTruthy();

      component.setCatalogViewMode('list');
      fixture.detectChanges();
      expect(fixture.nativeElement.querySelector('[data-testid="list-dish-icon"]')).toBeTruthy();

      mockPosService.cartItems.set([
        { dishId: 'p-1', code: 'HAMB-01', name: 'Hamburguesa Doble', unitPrice: 35, quantity: 1, subtotal: 35 },
      ]);
      mockPosService.totalItemsCount.set(1);
      mockPosService.totalAmount.set(35);
      component.openCheckoutModal();
      fixture.detectChanges();

      const netTotal = fixture.nativeElement.querySelector('[data-testid="checkout-net-total"]') as HTMLElement;
      expect(netTotal).toBeTruthy();
      expect(netTotal.className).toContain('text-3xl');
      expect(fixture.nativeElement.querySelector('[data-testid="pos-payment-panel"] app-icon')).toBeTruthy();
    });

    it('limita favoritos fijados a máximo 5 y notifica cuando se intenta agregar un 6to (TASK-1018)', () => {
      localStorage.clear();
      component.posFavoritesService.clearFavorites();
      const extraProducts: CachedProduct[] = [1, 2, 3, 4, 5, 6].map((n) => ({
        id: `fav-${n}`,
        categoryId: 'cat-1',
        code: `FAV-${n}`,
        name: `Favorito ${n}`,
        salePrice: 15,
        isAvailable: true,
        isUnlimited: true,
      }));
      mockPosService.products.set(extraProducts);
      fixture.detectChanges();

      for (let n = 1; n <= 5; n += 1) {
        component.toggleFavorite(`fav-${n}`);
      }
      component.toggleFavorite('fav-6');
      fixture.detectChanges();

      expect(component.posFavoritesService.favoriteIds().length).toBe(5);
      expect(component.posFavoritesService.isFavorite('fav-6')).toBe(false);
    });

    it('impide superar el cupo parametrizado del ítem al agregar, incrementar en carrito o combinar con extras/combos (BUG-1013)', () => {
      const shiftWithQuota = {
        id: 'assign-q1',
        cashShiftId: 'shift-open-uuid-1',
        menuId: 'menu-q1',
        menuName: 'Menú Limitado',
        items: [
          {
            id: 'smi-q1',
            dishId: 'p-1',
            dishName: 'Hamburguesa Doble',
            dishCode: 'HAMB-01',
            courseType: 'MAIN' as const,
            initialQuota: 5,
            currentQuota: 2,
            soldCount: 3,
            effectivePrice: 35,
            isSoldOut: false,
            version: 0,
            allowIndividualSale: true,
            isUnlimited: false,
          },
        ],
      };
      component.shiftMenu.set(shiftWithQuota);
      fixture.detectChanges();

      const p1 = component.effectiveProducts().find((p) => p.id === 'p-1')!;
      expect(p1.quota).toBe(2);

      // Simular que el carrito ya tiene 2 unidades (el máximo del cupo)
      mockPosService.cartItems.set([
        { dishId: 'p-1', code: 'HAMB-01', name: 'Hamburguesa Doble', unitPrice: 35, quantity: 2, subtotal: 70 },
      ]);
      fixture.detectChanges();

      // Intentar agregar una 3ra unidad desde catálogo o botón + debe bloquearse
      component.addToCart(p1);
      expect(mockPosService.addToCart).not.toHaveBeenCalled();
      expect(component.notification()?.type).toBe('error');
      expect(component.notification()?.message).toContain('Cupo máximo');

      // Intentar incrementar en el carrito (+1) también debe bloquearse
      component.updateQuantity('p-1', 1, 0);
      expect(mockPosService.updateQuantity).not.toHaveBeenCalled();

      // Decrementar (-1) sí debe delegarse normalmente
      component.updateQuantity('p-1', -1, 0);
      expect(mockPosService.updateQuantity).toHaveBeenCalledWith('p-1', -1, 0);

      // Botón + en la tarjeta del catálogo debe quedar deshabilitado al alcanzar el cupo
      const incBtn = fixture.nativeElement.querySelector('[data-testid="inc-btn-HAMB-01"]') as HTMLButtonElement;
      expect(incBtn).toBeTruthy();
      expect(incBtn.disabled).toBe(true);

      // Combo que incluye p-1 también debe bloquearse si p-1 ya agotó su cupo en la venta actual
      const comboWithP1: ComboDto = {
        id: 'combo-q1',
        categoryId: 'cat-1',
        code: 'CMB-Q1',
        name: 'Pack Doble',
        basePrice: 50,
        isActive: true,
        items: [
          {
            id: 'ci-1',
            name: 'Principal',
            selectionMode: 'FIXED',
            defaultDishId: 'p-1',
            isRequired: true,
            quantity: 1,
            sortOrder: 1,
            options: [],
          },
        ],
      };
      component.onComboClicked(comboWithP1);
      expect(mockPosService.addComboToCart).not.toHaveBeenCalled();
      expect(component.notification()?.message).toContain('Cupo máximo');
    });
  });
});
