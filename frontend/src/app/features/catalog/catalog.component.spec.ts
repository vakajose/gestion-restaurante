import { ComponentFixture, TestBed } from '@angular/core/testing';
import { signal, WritableSignal } from '@angular/core';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { UserDto } from '../../core/models/auth.models';
import {
  CategoryDto,
  DishDto,
  DishPriceDto,
  DishRecipeDto,
} from '../../core/models/catalog.models';
import { BranchDto } from '../../core/models/company.models';
import { InventoryItemDto } from '../../core/models/inventory.models';
import { AuthService } from '../../core/services/auth.service';
import { BranchContextService } from '../../core/services/branch-context.service';
import { CatalogService } from '../../core/services/catalog.service';
import { ConfigurationService } from '../../core/services/configuration.service';
import { InventoryService } from '../../core/services/inventory.service';
import { NotificationService } from '../../core/services/notification.service';
import { PosService } from '../../core/services/pos.service';
import { CatalogComponent } from './catalog.component';

describe('CatalogComponent (PB-100 Zero-Legacy)', () => {
  let component: CatalogComponent;
  let fixture: ComponentFixture<CatalogComponent>;
  let catalogServiceSpy: Record<string, ReturnType<typeof vi.fn>>;
  let inventoryServiceSpy: Record<string, ReturnType<typeof vi.fn>>;
  let authServiceSpy: {
    currentUser: WritableSignal<UserDto | null>;
    hasPermission: (perm: string) => boolean;
    hasPrivilege: (perms: string[]) => boolean;
  };
  let branchesSignal: WritableSignal<BranchDto[]>;
  let activeBranchIdSignal: WritableSignal<string | null>;

  const mockUser: UserDto = {
    id: 'user-1',
    username: 'gerente',
    email: 'gerente@tecton.work',
    role: 'ADMIN_TENANT',
    tenantId: 'tenant-1',
    branchId: 'branch-1',
  };

  const mockCategories: CategoryDto[] = [
    { id: 'cat-1', name: 'Bebidas y Barra', codePrefix: 'BEB', icon: '🥤', sortOrder: 1 },
    { id: 'cat-2', name: 'Suplementos', codePrefix: 'SUP', icon: '💪', sortOrder: 2 },
  ];

  const mockInventoryItems: InventoryItemDto[] = [
    {
      id: 'inv-1',
      code: 'PRO-001',
      name: 'Proteína Whey 2lb',
      unit: 'GRAM',
      itemType: 'RAW',
      itemNature: 'RAW_MATERIAL',
      baseUnitCost: 0.25,
      currentStock: 2000,
      minStock: 200,
      isActive: true,
    },
    {
      id: 'inv-2',
      code: 'AGU-001',
      name: 'Agua Mineral 500ml',
      unit: 'UNIT',
      itemType: 'FINISHED_GOOD',
      itemNature: 'MERCHANDISE',
      baseUnitCost: 3.0,
      currentStock: 48,
      minStock: 12,
      isActive: true,
    },
  ];

  const mockDishes: DishPriceDto[] = [
    {
      dishId: 'dish-1',
      code: 'BEB-01',
      name: 'Batido Proteico',
      description: 'Scoop 30g proteína',
      categoryId: 'cat-1',
      categoryName: 'Bebidas y Barra',
      basePrice: 20.0,
      effectivePrice: 20.0,
      hasOverride: false,
      isAvailable: true,
      isActive: true,
      itemType: 'PHYSICAL_PRODUCT',
      inventoryStrategy: 'RECIPE_BOM_STRICT',
    },
    {
      dishId: 'dish-2',
      code: 'SUP-01',
      name: 'Pack 6 Aguas',
      description: 'Six-pack hidratación',
      categoryId: 'cat-2',
      categoryName: 'Suplementos',
      basePrice: 25.0,
      effectivePrice: 25.0,
      hasOverride: false,
      isAvailable: true,
      isActive: true,
      itemType: 'PHYSICAL_PRODUCT',
      inventoryStrategy: 'DISH_AS_INVENTORY_UNIT',
    },
  ];

  const mockRecipe: DishRecipeDto = {
    dishId: 'dish-1',
    dishName: 'Batido Proteico',
    items: [
      {
        inventoryItemId: 'inv-1',
        itemCode: 'PRO-001',
        itemName: 'Proteína Whey 2lb',
        unitOfMeasure: 'GRAM',
        quantity: 30,
      },
    ],
  };

  beforeEach(async () => {
    branchesSignal = signal<BranchDto[]>([
      { id: 'branch-1', name: 'Sucursal Central', address: 'Av. Principal 123', timezone: 'America/La_Paz' } as BranchDto,
    ]);
    activeBranchIdSignal = signal<string | null>('branch-1');

    authServiceSpy = {
      currentUser: signal<UserDto | null>(mockUser),
      hasPermission: () => true,
      hasPrivilege: () => true,
    };

    catalogServiceSpy = {
      getCategories: vi.fn().mockReturnValue(of(mockCategories)),
      getDishes: vi.fn().mockReturnValue(of(mockDishes)),
      getDishById: vi.fn().mockReturnValue(
        of({
          id: 'dish-2',
          categoryId: 'cat-2',
          code: 'SUP-01',
          name: 'Pack 6 Aguas',
          salePrice: 25,
          isActive: true,
          inventoryStrategy: 'DISH_AS_INVENTORY_UNIT',
          inventoryItemId: 'inv-2',
          inventoryQtyPerSale: 6,
        } satisfies DishDto)
      ),
      getCombos: vi.fn().mockReturnValue(of([])),
      createCombo: vi.fn().mockReturnValue(of({})),
      updateCombo: vi.fn().mockReturnValue(of({})),
      deleteCombo: vi.fn().mockReturnValue(of(void 0)),
      getModifierGroups: vi.fn().mockReturnValue(of([])),
      createModifierGroup: vi.fn().mockReturnValue(of({ id: 'mg-1', name: 'Extras', minSelectable: 0, maxSelectable: 2, isRequired: false, modifiers: [] })),
      updateModifierGroup: vi.fn().mockReturnValue(of({ id: 'mg-1', name: 'Extras', minSelectable: 0, maxSelectable: 2, isRequired: false, modifiers: [] })),
      deleteModifierGroup: vi.fn().mockReturnValue(of(void 0)),
      getModifierGroupsForDish: vi.fn().mockReturnValue(of([])),
      assignModifierGroupsToDish: vi.fn().mockReturnValue(of(void 0)),
      createDish: vi.fn().mockReturnValue(of({ id: 'dish-new', name: 'Nuevo', code: 'BEB-02', categoryId: 'cat-1', salePrice: 30, isActive: true })),
      updateDish: vi.fn().mockReturnValue(of({ id: 'dish-1', name: 'Batido', code: 'BEB-01', categoryId: 'cat-1', salePrice: 20, isActive: true })),
      updateDishInventoryStrategy: vi.fn().mockReturnValue(of({})),
      updateDishStockOutOverride: vi.fn().mockReturnValue(of({})),
      getDishRecipe: vi.fn().mockReturnValue(of(mockRecipe)),
      updateDishRecipe: vi.fn().mockReturnValue(of(mockRecipe)),
      setBranchOverride: vi.fn().mockReturnValue(of(void 0)),
      cloneDish: vi.fn().mockReturnValue(of({})),
      createCategory: vi.fn().mockReturnValue(of(mockCategories[0])),
      updateCategory: vi.fn().mockReturnValue(of(mockCategories[0])),
      deleteCategory: vi.fn().mockReturnValue(of(void 0)),
      uploadDishImage: vi.fn().mockReturnValue(of({})),
      suggestNextDishCode: vi.fn().mockReturnValue(of({ nextCode: 'BEB-03', prefix: 'BEB', suggestedSequence: 3 })),
      suggestNextComboCode: vi.fn().mockReturnValue(of({ nextCode: 'CMB-01', prefix: 'CMB', suggestedSequence: 1 })),
      getDailyMenus: vi.fn().mockReturnValue(of([])),
      getCurrentServiceSession: vi.fn().mockReturnValue(of(null)),
      duplicateDailyMenu: vi.fn().mockReturnValue(of({})),
      getSuggestedMenu: vi.fn().mockReturnValue(of(null)),
      createDailyMenu: vi.fn().mockReturnValue(of({})),
      updateDailyMenu: vi.fn().mockReturnValue(of({})),
      deleteDailyMenu: vi.fn().mockReturnValue(of(void 0)),
      cloneDailyMenu: vi.fn().mockReturnValue(of({})),
      configureServiceSession: vi.fn().mockReturnValue(of({})),
      closeServiceSession: vi.fn().mockReturnValue(of({})),
      getLifecycleImpact: vi.fn().mockReturnValue(
        of({
          entityType: 'DISH',
          entityId: 'dish-1',
          entityName: 'Batido Proteico',
          action: 'DELETE',
          canProceed: true,
          blockers: [],
          strictDependents: [],
          compatibleDependents: [],
          warnings: [],
          availableResolutions: [],
          hasLinkedInventory: false,
        })
      ),
      updateEntityStatus: vi.fn().mockReturnValue(of({})),
      deleteDish: vi.fn().mockReturnValue(of(void 0)),
      getArchivedItems: vi.fn().mockReturnValue(of([])),
      restoreArchivedItem: vi.fn().mockReturnValue(of({})),
    };

    inventoryServiceSpy = {
      loadItems: vi.fn().mockReturnValue(of(mockInventoryItems)),
      createItem: vi.fn().mockReturnValue(
        of({
          id: 'inv-quick-9',
          code: 'INS-099',
          name: 'Leche de Almendras',
          unit: 'LITER',
          itemType: 'RAW',
          itemNature: 'RAW_MATERIAL',
          baseUnitCost: 18,
          currentStock: 0,
          minStock: 2,
          isActive: true,
        } satisfies InventoryItemDto)
      ),
    };

    await TestBed.configureTestingModule({
      imports: [CatalogComponent],
      providers: [
        provideRouter([]),
        { provide: CatalogService, useValue: catalogServiceSpy },
        { provide: InventoryService, useValue: inventoryServiceSpy },
        { provide: AuthService, useValue: authServiceSpy },
        { provide: PosService, useValue: { loadCatalog: vi.fn() } },
        { provide: ConfigurationService, useValue: { loadParameters: vi.fn().mockReturnValue(of([])) } },
        { provide: NotificationService, useValue: { success: vi.fn(), error: vi.fn(), info: vi.fn() } },
        {
          provide: BranchContextService,
          useValue: {
            branches: branchesSignal,
            activeBranchId: activeBranchIdSignal,
            activeBranch: () => branchesSignal().find((b) => b.id === activeBranchIdSignal()) ?? null,
          },
        },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(CatalogComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('renderiza exactamente las 6 pestañas comerciales sin Materias Primas usando Floating Context Chips', () => {
    const tabs = Array.from(fixture.nativeElement.querySelectorAll('[role="tab"]')) as HTMLElement[];
    expect(tabs.length).toBe(6);
    expect(fixture.nativeElement.querySelector('[data-testid="tab-dishes"]')).toBeTruthy();
    expect(fixture.nativeElement.querySelector('[data-testid="tab-menus"]')).toBeTruthy();
    expect(fixture.nativeElement.querySelector('[data-testid="tab-categories"]')).toBeTruthy();
    expect(fixture.nativeElement.querySelector('[data-testid="tab-combos"]')).toBeTruthy();
    expect(fixture.nativeElement.querySelector('[data-testid="tab-modifiers"]')).toBeTruthy();
    expect(fixture.nativeElement.querySelector('[data-testid="tab-rules"]')).toBeTruthy();
    expect(fixture.nativeElement.querySelector('[data-testid="tab-ingredients"]')).toBeFalsy();
  });

  it('repliega las pestañas hermanas al abrir el Editor de Combos como extensión', () => {
    component.setTab('combos');
    component.openCreateComboModal();
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('[data-testid="extension-combo-editor"]')).toBeTruthy();
    expect(fixture.nativeElement.querySelector('[data-testid="tab-dishes"]')).toBeFalsy();

    const backBtn = fixture.nativeElement.querySelector('[data-testid="module-context-back-btn"]') as HTMLButtonElement;
    backBtn.click();
    fixture.detectChanges();

    expect(component.isComboEditorOpen()).toBe(false);
    expect(fixture.nativeElement.querySelector('[data-testid="tab-dishes"]')).toBeTruthy();
  });

  it('permite vincular un vendible directo a un artículo existente con multiplicador Pack × N y preview', () => {
    component.openCreateDishModal();
    component.onSellableArchetypeChange('PHYSICAL_DIRECT');
    component.onDirectLinkModeChange('LINK_EXISTING');
    component.newDishForm.code = 'SUP-PACK';
    component.newDishForm.name = 'Six-Pack Agua';
    component.newDishForm.categoryId = 'cat-2';
    component.newDishForm.salePrice = 24;
    component.newDishForm.inventoryItemId = 'inv-2';
    component.newDishForm.inventoryQtyPerSale = 6;
    component.dishDrawerStep.set(2);
    fixture.detectChanges();

    const preview = fixture.nativeElement.querySelector('[data-testid="dish-deduction-preview"]') as HTMLElement;
    expect(preview.textContent).toContain('6 UNIT');
    expect(preview.textContent).toContain('AGU-001');

    component.saveDish();
    expect(catalogServiceSpy['createDish']).toHaveBeenCalledWith(
      expect.objectContaining({
        inventoryItemId: 'inv-2',
        inventoryQtyPerSale: 6,
        syncToInventory: false,
      })
    );
  });

  it('calcula costo base CPP y margen en receta BOM y permite crear un insumo rápido inline', () => {
    component.openEditDishModal(mockDishes[0]);
    component.dishDrawerStep.set(2);
    fixture.detectChanges();

    // 30g * Bs. 0.25/g = Bs. 7.50 -> Margen sobre Bs. 20 = 62.5%
    expect(component.recipeEstimatedCost()).toBe(7.5);
    expect(component.recipeEstimatedMarginPct()).toBe(62.5);
    expect(fixture.nativeElement.querySelector('[data-testid="dish-bom-margin-strip"]')?.textContent).toContain('7.50');

    component.showQuickInventoryItemForm.set(true);
    component.quickInvItem = { name: 'Leche de Almendras', unit: 'LITER', baseUnitCost: 18, minStock: 2 };
    component.createQuickInventoryItemForBom();
    fixture.detectChanges();

    expect(inventoryServiceSpy['createItem']).toHaveBeenCalledWith(
      expect.objectContaining({ name: 'Leche de Almendras', unit: 'LITER', baseUnitCost: 18 })
    );
    expect(component.editingRecipeItems().some((i) => i.inventoryItemId === 'inv-quick-9')).toBe(true);
  });

  it('ajusta qué pasa al agotarse y permite volver a lo definido en la sucursal (TASK-1128)', () => {
    const choose = (value: string) => {
      component.openEditDishModal({ ...mockDishes[0], allowNegativeStockOverride: false });
      component.dishDrawerStep.set(2);
      fixture.detectChanges();
      const select = fixture.nativeElement.querySelector('[data-testid="dish-stockout-select"]') as HTMLSelectElement;
      select.value = value;
      select.dispatchEvent(new Event('change'));
      component.saveDish();
    };

    choose('block');
    expect(catalogServiceSpy['updateDishStockOutOverride']).not.toHaveBeenCalled();

    choose('inherit');
    expect(catalogServiceSpy['updateDishStockOutOverride']).toHaveBeenCalledWith('dish-1', null);

    choose('allow');
    expect(catalogServiceSpy['updateDishStockOutOverride']).toHaveBeenCalledWith('dish-1', true);
  });

  it('guarda modificadores vinculados directamente por inventoryItemId sin prefijos legados', () => {
    component.openCreateModifierGroupModal();
    component.modifierGroupForm.name = 'Extras Barra';
    component.modifierGroupForm.modifiers[0].name = 'Scoop Extra';
    component.onModifierInventoryItemChange(component.modifierGroupForm.modifiers[0], 'inv-1');
    component.modifierGroupForm.modifiers[0].quantityConsumed = 30;
    component.saveModifierGroup();

    expect(catalogServiceSpy['createModifierGroup']).toHaveBeenCalledWith(
      expect.objectContaining({
        name: 'Extras Barra',
        modifiers: [
          expect.objectContaining({
            name: 'Scoop Extra',
            inventoryItemId: 'inv-1',
            quantityConsumed: 30,
          }),
        ],
      })
    );
  });
});
