import { ComponentFixture, TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';
import { of } from 'rxjs';
import { PricingRulesPanelComponent } from './pricing-rules-panel.component';
import { PosService } from '../../../core/services/pos.service';
import { CatalogService } from '../../../core/services/catalog.service';
import { BranchContextService } from '../../../core/services/branch-context.service';
import { AuthService } from '../../../core/services/auth.service';
import { NotificationService } from '../../../core/services/notification.service';
import { PricingRuleDto } from '../../../core/models/pos.models';
import { DishPriceDto } from '../../../core/models/catalog.models';

describe('PricingRulesPanelComponent', () => {
  let component: PricingRulesPanelComponent;
  let fixture: ComponentFixture<PricingRulesPanelComponent>;

  const rulesSignal = signal<PricingRuleDto[]>([
    {
      id: 'rule-1',
      name: 'Happy Hour 15%',
      description: 'Descuento tarde',
      ruleType: 'ORDER_SUBTOTAL_THRESHOLD',
      conditionsJson: '{"minSubtotal":80}',
      discountType: 'PERCENTAGE',
      discountValue: 15,
      targetScope: 'ORDER',
      autoApply: true,
      isActive: true,
    },
  ]);

  const mockDishes: DishPriceDto[] = [
    {
      dishId: 'd-1',
      code: 'PLA-1',
      name: 'Silpancho',
      categoryId: 'c-1',
      categoryName: 'Platos',
      basePrice: 35,
      effectivePrice: 35,
      hasOverride: false,
      isAvailable: true,
    },
  ];

  const posServiceMock = {
    pricingRules: rulesSignal,
    loadPricingRules: vi.fn().mockResolvedValue(rulesSignal()),
    createPricingRule: vi.fn().mockImplementation((req) =>
      of({ id: 'rule-new', isActive: true, ...req })
    ),
    updatePricingRule: vi.fn().mockImplementation((id, req) =>
      of({ id, isActive: true, ...req })
    ),
    togglePricingRule: vi.fn().mockReturnValue(
      of({ ...rulesSignal()[0], isActive: false })
    ),
    getPricingRuleLifecycleImpact: vi.fn().mockReturnValue(
      of({
        entityType: 'PRICING_RULE',
        entityId: 'rule-1',
        entityName: 'Happy Hour 15%',
        action: 'DELETE',
        canProceed: true,
        blockers: [],
        strictDependents: [],
        compatibleDependents: [],
        warnings: ['Esta regla está vigente actualmente en POS.'],
        availableResolutions: [],
        hasLinkedInventory: false,
      })
    ),
    updatePricingRuleStatus: vi.fn().mockReturnValue(
      of({ ...rulesSignal()[0], isActive: false })
    ),
    deletePricingRule: vi.fn().mockReturnValue(of(void 0)),
  };

  const notificationMock = {
    success: vi.fn(),
    error: vi.fn(),
  };

  beforeEach(async () => {
    vi.clearAllMocks();
    await TestBed.configureTestingModule({
      imports: [PricingRulesPanelComponent],
      providers: [
        { provide: PosService, useValue: posServiceMock },
        {
          provide: CatalogService,
          useValue: { getDishes: vi.fn().mockReturnValue(of(mockDishes)) },
        },
        {
          provide: BranchContextService,
          useValue: { activeBranchId: signal<string | null>('branch-1') },
        },
        {
          provide: AuthService,
          useValue: {
            currentUser: signal({ id: 'u1', username: 'admin', role: 'ADMIN_TENANT' }),
            hasPrivilege: vi.fn().mockReturnValue(true),
          },
        },
        { provide: NotificationService, useValue: notificationMock },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(PricingRulesPanelComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('debe cargar y renderizar las reglas de precios existentes', async () => {
    await fixture.whenStable();
    fixture.detectChanges();
    expect(posServiceMock.loadPricingRules).toHaveBeenCalledWith('branch-1');
    const row = fixture.nativeElement.querySelector('[data-testid="pricing-rule-row-rule-1"]');
    expect(row).toBeTruthy();
    expect(row.textContent).toContain('Happy Hour 15%');
    expect(row.textContent).toContain('Automática');
  });

  it('debe crear una nueva regla de monto mínimo desde el formulario', () => {
    component.openCreateForm();
    fixture.detectChanges();

    component.ruleName.set('Promo Nocturna');
    component.ruleType.set('ORDER_SUBTOTAL_THRESHOLD');
    component.minSubtotal.set(120);
    component.discountType.set('FIXED');
    component.discountValue.set(20);
    component.autoApply.set(true);
    component.saveRule();

    expect(posServiceMock.createPricingRule).toHaveBeenCalledWith(
      expect.objectContaining({
        branchId: 'branch-1',
        name: 'Promo Nocturna',
        ruleType: 'ORDER_SUBTOTAL_THRESHOLD',
        conditionsJson: '{"minSubtotal":120}',
        discountType: 'FIXED',
        discountValue: 20,
        autoApply: true,
      })
    );
    expect(notificationMock.success).toHaveBeenCalled();
  });

  it('debe editar, pausar y eliminar una regla existente', () => {
    component.openEditForm(rulesSignal()[0]);
    expect(component.editingRuleId()).toBe('rule-1');
    expect(component.minSubtotal()).toBe(80);

    component.ruleName.set('Happy Hour Editada');
    component.saveRule();
    expect(posServiceMock.updatePricingRule).toHaveBeenCalledWith(
      'rule-1',
      expect.objectContaining({ name: 'Happy Hour Editada' })
    );

    component.toggleRule(rulesSignal()[0]);
    expect(posServiceMock.getPricingRuleLifecycleImpact).toHaveBeenCalledWith('rule-1', 'DISABLE');
    expect(component.lifecycleModalOpen()).toBe(true);
    component.lifecycleImpact.set({
      entityType: 'PRICING_RULE',
      entityId: 'rule-1',
      entityName: 'Happy Hour 15%',
      action: 'DISABLE',
      canProceed: true,
      blockers: [],
      strictDependents: [],
      compatibleDependents: [],
      warnings: [],
      availableResolutions: [],
      hasLinkedInventory: false,
    });
    component.confirmRuleLifecycle();
    expect(posServiceMock.updatePricingRuleStatus).toHaveBeenCalledWith('rule-1', false);

    component.deleteRule(rulesSignal()[0]);
    expect(posServiceMock.getPricingRuleLifecycleImpact).toHaveBeenCalledWith('rule-1', 'DELETE');
    component.confirmRuleLifecycle();
    expect(posServiceMock.deletePricingRule).toHaveBeenCalledWith('rule-1');
  });
});
