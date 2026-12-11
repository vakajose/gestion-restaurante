import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { CatalogService } from './catalog.service';
import {
  BranchOverrideRequest,
  CategoryDto,
  CloneDishRequest,
  CreateCategoryRequest,
  CreateDishRequest,
  CreateIngredientRequest,
  DishDto,
  DishPriceDto,
  DishRecipeDto,
  DishRecipeItemRequest,
  IngredientDto,
  ComboDto,
  DailyMenuDto,
  ShiftMenuDto,
} from '../models/catalog.models';

describe('CatalogService', () => {
  let service: CatalogService;
  let httpTesting: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [CatalogService, provideHttpClient(), provideHttpClientTesting()],
    });

    service = TestBed.inject(CatalogService);
    httpTesting = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpTesting.verify();
  });

  it('debe crearse correctamente', () => {
    expect(service).toBeTruthy();
  });

  it('debe obtener las categorías con getCategories()', () => {
    const mockCategories: CategoryDto[] = [
      { id: 'cat-1', name: 'Platos Fuertes', icon: '🍲', sortOrder: 1 },
      { id: 'cat-2', name: 'Bebidas', icon: '🥤', sortOrder: 2 },
    ];

    let result: CategoryDto[] | undefined;
    service.getCategories().subscribe((res) => (result = res));

    const req = httpTesting.expectOne('/api/v1/catalog/categories');
    expect(req.request.method).toBe('GET');
    req.flush(mockCategories);

    expect(result).toEqual(mockCategories);
  });

  it('debe registrar una categoría con createCategory()', () => {
    const createReq: CreateCategoryRequest = {
      name: 'Postres',
      icon: '🍰',
      sortOrder: 3,
    };
    const mockCategory: CategoryDto = {
      id: 'cat-3',
      name: 'Postres',
      icon: '🍰',
      sortOrder: 3,
    };

    let result: CategoryDto | undefined;
    service.createCategory(createReq).subscribe((res) => (result = res));

    const req = httpTesting.expectOne('/api/v1/catalog/categories');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual(createReq);
    req.flush(mockCategory);

    expect(result).toEqual(mockCategory);
  });

  it('debe obtener los ingredientes con getIngredients()', () => {
    const mockIngredients: IngredientDto[] = [
      { id: 'ing-1', name: 'Carne de Res', unitOfMeasure: 'KG', minStockAlert: 5.0 },
      { id: 'ing-2', name: 'Aceite de Oliva', unitOfMeasure: 'LITER', minStockAlert: 2.0 },
    ];

    let result: IngredientDto[] | undefined;
    service.getIngredients().subscribe((res) => (result = res));

    const req = httpTesting.expectOne('/api/v1/catalog/ingredients');
    expect(req.request.method).toBe('GET');
    req.flush(mockIngredients);

    expect(result).toEqual(mockIngredients);
  });

  it('debe registrar un ingrediente con createIngredient()', () => {
    const createReq: CreateIngredientRequest = {
      name: 'Papas Criollas',
      unitOfMeasure: 'KG',
      minStockAlert: 10,
    };
    const mockCreated: IngredientDto = {
      id: 'ing-3',
      name: 'Papas Criollas',
      unitOfMeasure: 'KG',
      minStockAlert: 10,
    };

    let result: IngredientDto | undefined;
    service.createIngredient(createReq).subscribe((res) => (result = res));

    const req = httpTesting.expectOne('/api/v1/catalog/ingredients');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual(createReq);
    req.flush(mockCreated);

    expect(result).toEqual(mockCreated);
  });

  it('debe obtener los platos sin branchId', () => {
    const mockDishes: DishPriceDto[] = [
      {
        dishId: 'dish-1',
        code: 'PL01',
        name: 'Hamburguesa Clásica',
        description: 'Carne y queso',
        categoryId: 'cat-1',
        categoryName: 'Platos Fuertes',
        basePrice: 35.0,
        effectivePrice: 35.0,
        hasOverride: false,
        isAvailable: true,
      },
    ];

    let result: DishPriceDto[] | undefined;
    service.getDishes().subscribe((res) => (result = res));

    const req = httpTesting.expectOne('/api/v1/catalog/dishes');
    expect(req.request.method).toBe('GET');
    expect(req.request.params.has('branchId')).toBe(false);
    req.flush(mockDishes);

    expect(result).toEqual(mockDishes);
  });

  it('debe obtener los platos con filtro por sucursal branchId', () => {
    const mockDishes: DishPriceDto[] = [
      {
        dishId: 'dish-1',
        code: 'PL01',
        name: 'Hamburguesa Clásica',
        description: 'Carne y queso',
        categoryId: 'cat-1',
        categoryName: 'Platos Fuertes',
        basePrice: 35.0,
        effectivePrice: 40.0,
        hasOverride: true,
        isAvailable: true,
      },
    ];

    let result: DishPriceDto[] | undefined;
    service.getDishes('branch-uuid-123').subscribe((res) => (result = res));

    const req = httpTesting.expectOne((r) => r.url === '/api/v1/catalog/dishes' && r.params.get('branchId') === 'branch-uuid-123');
    expect(req.request.method).toBe('GET');
    req.flush(mockDishes);

    expect(result).toEqual(mockDishes);
  });

  it('debe crear un nuevo plato con createDish()', () => {
    const createReq: CreateDishRequest = {
      categoryId: 'cat-1',
      code: 'PL02',
      name: 'Lomo Saltado',
      salePrice: 45.0,
      isActive: true,
    };
    const mockDish: DishDto = {
      id: 'dish-2',
      categoryId: 'cat-1',
      code: 'PL02',
      name: 'Lomo Saltado',
      salePrice: 45.0,
      isActive: true,
    };

    let result: DishDto | undefined;
    service.createDish(createReq).subscribe((res) => (result = res));

    const req = httpTesting.expectOne('/api/v1/catalog/dishes');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual(createReq);
    req.flush(mockDish);

    expect(result).toEqual(mockDish);
  });

  it('debe obtener la receta BOM de un plato con getDishRecipe()', () => {
    const mockRecipe: DishRecipeDto = {
      dishId: 'dish-1',
      dishName: 'Hamburguesa Clásica',
      items: [
        { ingredientId: 'ing-1', ingredientName: 'Carne Molida', unitOfMeasure: 'KG', quantity: 0.2 },
        { ingredientId: 'ing-2', ingredientName: 'Pan de Hamburguesa', unitOfMeasure: 'UNIT', quantity: 1.0 },
      ],
    };

    let result: DishRecipeDto | undefined;
    service.getDishRecipe('dish-1').subscribe((res) => (result = res));

    const req = httpTesting.expectOne('/api/v1/catalog/dishes/dish-1/recipe');
    expect(req.request.method).toBe('GET');
    req.flush(mockRecipe);

    expect(result).toEqual(mockRecipe);
  });

  it('debe actualizar la receta con updateDishRecipe()', () => {
    const items: DishRecipeItemRequest[] = [
      { ingredientId: 'ing-1', quantity: 0.25 },
      { ingredientId: 'ing-2', quantity: 1.0 },
    ];
    const mockRecipe: DishRecipeDto = {
      dishId: 'dish-1',
      dishName: 'Hamburguesa Clásica',
      items: [
        { ingredientId: 'ing-1', ingredientName: 'Carne Molida', unitOfMeasure: 'KG', quantity: 0.25 },
        { ingredientId: 'ing-2', ingredientName: 'Pan de Hamburguesa', unitOfMeasure: 'UNIT', quantity: 1.0 },
      ],
    };

    let result: DishRecipeDto | undefined;
    service.updateDishRecipe('dish-1', items).subscribe((res) => (result = res));

    const req = httpTesting.expectOne('/api/v1/catalog/dishes/dish-1/recipe');
    expect(req.request.method).toBe('PUT');
    expect(req.request.body).toEqual(items);
    req.flush(mockRecipe);

    expect(result).toEqual(mockRecipe);
  });

  it('debe guardar la sobreescritura de sucursal con setBranchOverride()', () => {
    const overrideReq: BranchOverrideRequest = {
      branchId: 'branch-1',
      isAvailable: true,
      priceOverride: 38.5,
    };

    let completed = false;
    service.setBranchOverride('dish-1', overrideReq).subscribe(() => (completed = true));

    const req = httpTesting.expectOne('/api/v1/catalog/dishes/dish-1/branch-override');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual(overrideReq);
    req.flush(null);

    expect(completed).toBe(true);
  });

  it('debe clonar un plato con cloneDish()', () => {
    const cloneReq: CloneDishRequest = {
      targetBranchId: 'branch-2',
      newCode: 'PL01-CBBA',
      newName: 'Hamburguesa Cochabambina',
      newSalePrice: 38.0,
      customRecipe: [{ ingredientId: 'ing-1', quantity: 0.3 }],
    };
    const mockCloned: DishDto = {
      id: 'dish-cloned-1',
      branchId: 'branch-2',
      clonedFromId: 'dish-1',
      categoryId: 'cat-1',
      code: 'PL01-CBBA',
      name: 'Hamburguesa Cochabambina',
      salePrice: 38.0,
      isActive: true,
    };

    let result: DishDto | undefined;
    service.cloneDish('dish-1', cloneReq).subscribe((res) => (result = res));

    const req = httpTesting.expectOne('/api/v1/catalog/dishes/dish-1/clone');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual(cloneReq);
    req.flush(mockCloned);

    expect(result).toEqual(mockCloned);
  });

  it('debe obtener combos disponibles con getCombos()', () => {
    const mockCombos = [
      {
        id: 'combo-1',
        categoryId: 'cat-1',
        code: 'COMBO-01',
        name: 'Combo Burger',
        basePrice: 50,
        isActive: true,
        items: [],
      },
    ];

    let result: ComboDto[] | undefined;
    service.getCombos('branch-1').subscribe((res) => (result = res));

    const req = httpTesting.expectOne('/api/v1/catalog/combos?branchId=branch-1');
    expect(req.request.method).toBe('GET');
    req.flush(mockCombos);

    expect(result).toEqual(mockCombos);
  });

  it('debe crear un combo con createCombo()', () => {
    const reqDto = {
      categoryId: 'cat-1',
      code: 'COMBO-NEW',
      name: 'Combo Nuevo',
      basePrice: 45,
      items: [],
    };
    const mockCreated = { id: 'combo-new', ...reqDto, isActive: true };

    let result: ComboDto | undefined;
    service.createCombo(reqDto).subscribe((res) => (result = res));

    const req = httpTesting.expectOne('/api/v1/catalog/combos');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual(reqDto);
    req.flush(mockCreated);

    expect(result).toEqual(mockCreated);
  });

  it('debe obtener plantillas de menú con getDailyMenus()', () => {
    const mockMenus: DailyMenuDto[] = [
      {
        id: 'menu-1',
        name: 'Menú Ejecutivo',
        dayOfWeek: 'LUNES',
        priceMode: 'FIXED_PACKAGE',
        packagePrice: 25,
        isActive: true,
        isTemplate: true,
        items: [],
        comboIds: [],
      },
    ];

    let result: DailyMenuDto[] | undefined;
    service.getDailyMenus('branch-1', true).subscribe((res) => (result = res));

    const req = httpTesting.expectOne('/api/v1/catalog/menus?branchId=branch-1&templateOnly=true');
    expect(req.request.method).toBe('GET');
    req.flush(mockMenus);

    expect(result).toEqual(mockMenus);
  });

  it('debe crear una plantilla de menú con createDailyMenu()', () => {
    const createReq = {
      name: 'Menú Viernes',
      dayOfWeek: 'VIERNES',
      priceMode: 'FIXED_PACKAGE' as const,
      packagePrice: 30,
      isTemplate: true,
      items: [
        {
          dishId: 'dish-1',
          courseType: 'MAIN' as const,
          suggestedQuota: 25,
          allowIndividualSale: true,
          isUnlimited: false,
        },
      ],
      comboIds: [],
    };
    const mockCreated: DailyMenuDto = { id: 'menu-v', ...createReq, isActive: true, isTemplate: true, items: [] };

    let result: DailyMenuDto | undefined;
    service.createDailyMenu(createReq).subscribe((res) => (result = res));

    const req = httpTesting.expectOne('/api/v1/catalog/menus');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual(createReq);
    req.flush(mockCreated);

    expect(result).toEqual(mockCreated);
  });

  it('debe obtener el menú activo de un turno con getShiftMenu()', () => {
    const mockShiftMenu: ShiftMenuDto = {
      id: 'assign-1',
      cashShiftId: 'shift-1',
      menuId: 'menu-1',
      menuName: 'Menú Ejecutivo',
      items: [],
      combos: [],
    };

    let result: ShiftMenuDto | null | undefined;
    service.getShiftMenu('shift-1').subscribe((res) => (result = res));

    const req = httpTesting.expectOne('/api/v1/catalog/shifts/shift-1/menu');
    expect(req.request.method).toBe('GET');
    req.flush(mockShiftMenu);

    expect(result).toEqual(mockShiftMenu);
  });

  it('debe configurar y consultar la jornada de sucursal (ServiceSession)', () => {
    service.configureServiceSession({
      branchId: 'branch-1',
      menuMode: 'DAILY_MENU',
      dailyMenuId: 'menu-1',
    }).subscribe();
    const req = httpTesting.expectOne('/api/v1/catalog/service-sessions/configure');
    expect(req.request.method).toBe('POST');
    req.flush({ id: 'sess-1', menuMode: 'DAILY_MENU', status: 'CONFIGURED' });

    service.getCurrentServiceSession('branch-1').subscribe();
    const getReq = httpTesting.expectOne('/api/v1/catalog/service-sessions/current?branchId=branch-1');
    expect(getReq.request.method).toBe('GET');
    getReq.flush({ id: 'sess-1' });
  });

  it('debe sugerir siguiente código de combo con suggestNextComboCode()', () => {
    service.suggestNextComboCode('cat-1').subscribe((res) => {
      expect(res.nextCode).toBe('PLA-4');
    });

    const req = httpTesting.expectOne('/api/v1/catalog/combos/next-code?categoryId=cat-1');
    expect(req.request.method).toBe('GET');
    req.flush({ nextCode: 'PLA-4', prefix: 'PLA', suggestedSequence: 4 });
  });

  it('debe duplicar menú y consultar menú sugerido para hoy', () => {
    service.duplicateDailyMenu('menu-1').subscribe((res) => {
      expect(res.name).toBe('Menú Ejecutivo (Copia)');
    });
    const dupReq = httpTesting.expectOne('/api/v1/catalog/menus/menu-1/duplicate');
    expect(dupReq.request.method).toBe('POST');
    dupReq.flush({ id: 'menu-copy', name: 'Menú Ejecutivo (Copia)', priceMode: 'FIXED_PACKAGE', isActive: true, isTemplate: true, items: [] });

    service.getSuggestedMenu('branch-1').subscribe((res) => {
      expect(res?.hasDefaultForToday).toBe(true);
    });
    const sugReq = httpTesting.expectOne('/api/v1/catalog/menus/suggested?branchId=branch-1');
    expect(sugReq.request.method).toBe('GET');
    sugReq.flush({
      branchId: 'branch-1',
      branchTimezone: 'America/La_Paz',
      serviceDate: '2026-11-20',
      dayOfWeek: 'FRIDAY',
      suggestedMenu: null,
      fallbackFullCatalogMenu: { id: 'full-1', name: 'Catálogo Completo', priceMode: 'INDIVIDUAL_ITEMS', isActive: true, isTemplate: true, isFullCatalog: true, items: [] },
      hasDefaultForToday: true,
    });
  });

  it('debe actualizar InventoryStrategy mediante PATCH /api/v1/catalog/dishes/{id}/inventory-strategy', () => {
    service.updateDishInventoryStrategy('dish-1', 'COMMERCIAL_NO_INVENTORY').subscribe((res) => {
      expect(res.inventoryStrategy).toBe('COMMERCIAL_NO_INVENTORY');
    });

    const req = httpTesting.expectOne('/api/v1/catalog/dishes/dish-1/inventory-strategy');
    expect(req.request.method).toBe('PATCH');
    expect(req.request.body).toEqual({ inventoryStrategy: 'COMMERCIAL_NO_INVENTORY' });
    req.flush({
      id: 'dish-1',
      name: 'Agua Mineral',
      inventoryStrategy: 'COMMERCIAL_NO_INVENTORY',
    });
  });

  it('debe crear insumo con syncToInventory/inventoryCode y vincular insumo existente con linkIngredientToInventory()', () => {
    const createReq: CreateIngredientRequest = {
      name: 'Aceite de Oliva',
      unitOfMeasure: 'LITER',
      minStockAlert: 2,
      syncToInventory: true,
      inventoryCode: 'ACE-01',
    };

    service.createIngredient(createReq).subscribe((res) => {
      expect(res.linkedToInventory).toBe(true);
      expect(res.inventoryItemId).toBe('inv-100');
    });

    const createCall = httpTesting.expectOne('/api/v1/catalog/ingredients');
    expect(createCall.request.method).toBe('POST');
    expect(createCall.request.body).toEqual(createReq);
    createCall.flush({
      id: 'ing-99',
      name: 'Aceite de Oliva',
      unitOfMeasure: 'LITER',
      minStockAlert: 2,
      inventoryItemId: 'inv-100',
      linkedToInventory: true,
    });

    service.linkIngredientToInventory('ing-55').subscribe((res) => {
      expect(res.linkedToInventory).toBe(true);
      expect(res.inventoryItemId).toBe('inv-55');
    });

    const linkCall = httpTesting.expectOne('/api/v1/catalog/ingredients/ing-55/link-inventory');
    expect(linkCall.request.method).toBe('POST');
    expect(linkCall.request.body).toEqual({});
    linkCall.flush({
      id: 'ing-55',
      name: 'Sal Marina',
      unitOfMeasure: 'KG',
      minStockAlert: 1,
      inventoryItemId: 'inv-55',
      linkedToInventory: true,
    });
  });

  it('debe consultar impacto lifecycle, actualizar status, eliminar suavemente, listar archivados y restaurar entidades', () => {
    service.getCombos('branch-1', true).subscribe((res) => {
      expect(res.length).toBe(0);
    });
    const combosReq = httpTesting.expectOne('/api/v1/catalog/combos?branchId=branch-1&includeInactive=true');
    expect(combosReq.request.method).toBe('GET');
    combosReq.flush([]);

    service.getLifecycleImpact('DISH', 'dish-10', 'DELETE').subscribe((impact) => {
      expect(impact.entityId).toBe('dish-10');
      expect(impact.canProceed).toBe(true);
    });
    const impactReq = httpTesting.expectOne('/api/v1/catalog/dishes/dish-10/lifecycle-impact?action=DELETE');
    expect(impactReq.request.method).toBe('GET');
    impactReq.flush({
      entityType: 'DISH',
      entityId: 'dish-10',
      entityName: 'Sopa',
      action: 'DELETE',
      canProceed: true,
      blockers: [],
      strictDependents: [],
      compatibleDependents: [],
      warnings: [],
      availableResolutions: [],
      hasLinkedInventory: false,
    });

    service
      .updateEntityStatus('DISH', 'dish-10', {
        isActive: false,
        execution: { resolution: 'PAUSE_STRICT_DEPENDENTS' },
      })
      .subscribe();
    const statusReq = httpTesting.expectOne('/api/v1/catalog/dishes/dish-10/status');
    expect(statusReq.request.method).toBe('PATCH');
    expect(statusReq.request.body).toEqual({
      isActive: false,
      execution: { resolution: 'PAUSE_STRICT_DEPENDENTS' },
    });
    statusReq.flush({ id: 'dish-10', isActive: false });

    service.deleteDish('dish-10', { resolution: 'DETACH_AND_CONTINUE', applyToLinkedInventory: true }).subscribe();
    const delDishReq = httpTesting.expectOne('/api/v1/catalog/dishes/dish-10');
    expect(delDishReq.request.method).toBe('DELETE');
    expect(delDishReq.request.body).toEqual({ resolution: 'DETACH_AND_CONTINUE', applyToLinkedInventory: true });
    delDishReq.flush(null);

    service.getArchivedItems('DISH', 'Sopa').subscribe((archived) => {
      expect(archived.length).toBe(1);
    });
    const archReq = httpTesting.expectOne('/api/v1/catalog/archived?type=DISH&q=Sopa');
    expect(archReq.request.method).toBe('GET');
    archReq.flush([
      {
        entityType: 'DISH',
        id: 'dish-10',
        code: 'SOP-1',
        name: 'Sopa',
        deletedAt: '2026-12-10T10:00:00Z',
      },
    ]);

    service.restoreArchivedItem('DISH', 'dish-10').subscribe();
    const resReq = httpTesting.expectOne('/api/v1/catalog/dishes/dish-10/restore');
    expect(resReq.request.method).toBe('POST');
    expect(resReq.request.body).toEqual({});
    resReq.flush({ id: 'dish-10', isActive: false });
  });
});
