import { ComponentFixture, TestBed } from '@angular/core/testing';
import { signal, WritableSignal } from '@angular/core';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { CatalogComponent } from './catalog.component';
import { CatalogService } from '../../core/services/catalog.service';
import { PosService } from '../../core/services/pos.service';
import { AuthService } from '../../core/services/auth.service';
import { BranchContextService } from '../../core/services/branch-context.service';
import { ConfigurationService } from '../../core/services/configuration.service';
import { NotificationService } from '../../core/services/notification.service';
import { BranchDto } from '../../core/models/company.models';
import {
  CategoryDto,
  DishPriceDto,
  DishRecipeDto,
  IngredientDto,
  DishDto,
} from '../../core/models/catalog.models';
import { UserDto } from '../../core/models/auth.models';

describe('CatalogComponent', () => {
  let component: CatalogComponent;
  let fixture: ComponentFixture<CatalogComponent>;
  let catalogServiceSpy: {
    getCategories: ReturnType<typeof vi.fn>;
    getIngredients: ReturnType<typeof vi.fn>;
    getDishes: ReturnType<typeof vi.fn>;
    getCombos: ReturnType<typeof vi.fn>;
    createCombo: ReturnType<typeof vi.fn>;
    updateCombo: ReturnType<typeof vi.fn>;
    deleteCombo: ReturnType<typeof vi.fn>;
    getModifierGroups: ReturnType<typeof vi.fn>;
    createModifierGroup: ReturnType<typeof vi.fn>;
    updateModifierGroup: ReturnType<typeof vi.fn>;
    deleteModifierGroup: ReturnType<typeof vi.fn>;
    getModifierGroupsForDish: ReturnType<typeof vi.fn>;
    assignModifierGroupsToDish: ReturnType<typeof vi.fn>;
    createDish: ReturnType<typeof vi.fn>;
    updateDish: ReturnType<typeof vi.fn>;
    updateDishInventoryStrategy: ReturnType<typeof vi.fn>;
    getDishRecipe: ReturnType<typeof vi.fn>;
    updateDishRecipe: ReturnType<typeof vi.fn>;
    setBranchOverride: ReturnType<typeof vi.fn>;
    cloneDish: ReturnType<typeof vi.fn>;
    createIngredient: ReturnType<typeof vi.fn>;
    updateIngredient: ReturnType<typeof vi.fn>;
    deleteIngredient: ReturnType<typeof vi.fn>;
    linkIngredientToInventory: ReturnType<typeof vi.fn>;
    createCategory: ReturnType<typeof vi.fn>;
    updateCategory: ReturnType<typeof vi.fn>;
    deleteCategory: ReturnType<typeof vi.fn>;
    uploadDishImage: ReturnType<typeof vi.fn>;
    suggestNextDishCode: ReturnType<typeof vi.fn>;
    suggestNextComboCode: ReturnType<typeof vi.fn>;
    getDailyMenus: ReturnType<typeof vi.fn>;
    getCurrentServiceSession: ReturnType<typeof vi.fn>;
    duplicateDailyMenu: ReturnType<typeof vi.fn>;
    getSuggestedMenu: ReturnType<typeof vi.fn>;
    createDailyMenu: ReturnType<typeof vi.fn>;
    updateDailyMenu: ReturnType<typeof vi.fn>;
    deleteDailyMenu: ReturnType<typeof vi.fn>;
    cloneDailyMenu: ReturnType<typeof vi.fn>;
    configureServiceSession: ReturnType<typeof vi.fn>;
    closeServiceSession: ReturnType<typeof vi.fn>;
    getLifecycleImpact: ReturnType<typeof vi.fn>;
    updateEntityStatus: ReturnType<typeof vi.fn>;
    deleteDish: ReturnType<typeof vi.fn>;
    getArchivedItems: ReturnType<typeof vi.fn>;
    restoreArchivedItem: ReturnType<typeof vi.fn>;
  };
  let authServiceSpy: {
    currentUser: WritableSignal<UserDto | null>;
    hasPermission: (perm: string) => boolean;
  };
  let branchesSignal: WritableSignal<BranchDto[]>;
  let activeBranchIdSignal: WritableSignal<string | null>;

  const mockUser: UserDto = {
    id: 'user-1',
    username: 'gerente',
    email: 'gerente@restaurant.com',
    role: 'ADMIN_TENANT',
    tenantId: 'tenant-1',
    branchId: 'branch-1',
  };

  const mockCategories: CategoryDto[] = [
    { id: 'cat-1', name: 'Platos Fuertes', codePrefix: 'PLA', icon: '🍲', sortOrder: 1 },
    { id: 'cat-2', name: 'Bebidas', codePrefix: 'BEB', icon: '🥤', sortOrder: 2 },
  ];

  const mockIngredients: IngredientDto[] = [
    {
      id: 'ing-1',
      name: 'Carne Molida',
      unitOfMeasure: 'KG',
      minStockAlert: 5,
      inventoryItemId: 'inv-1',
      linkedToInventory: true,
    },
    {
      id: 'ing-2',
      name: 'Pan Brioche',
      unitOfMeasure: 'UNIT',
      minStockAlert: 10,
      inventoryItemId: null,
      linkedToInventory: false,
    },
  ];

  const mockDishes: DishPriceDto[] = [
    {
      dishId: 'dish-1',
      code: 'PL01',
      name: 'Hamburguesa Doble',
      description: 'Doble carne y queso cheddar',
      categoryId: 'cat-1',
      categoryName: 'Platos Fuertes',
      basePrice: 40.0,
      effectivePrice: 45.0,
      hasOverride: true,
      isAvailable: true,
    },
    {
      dishId: 'dish-2',
      code: 'BEB01',
      name: 'Limonada Frozen',
      description: 'Limonada fresca con menta',
      categoryId: 'cat-2',
      categoryName: 'Bebidas',
      basePrice: 15.0,
      effectivePrice: 15.0,
      hasOverride: false,
      isAvailable: true,
    },
  ];

  const mockRecipe: DishRecipeDto = {
    dishId: 'dish-1',
    dishName: 'Hamburguesa Doble',
    items: [
      { ingredientId: 'ing-1', ingredientName: 'Carne Molida', unitOfMeasure: 'KG', quantity: 0.3 },
      { ingredientId: 'ing-2', ingredientName: 'Pan Brioche', unitOfMeasure: 'UNIT', quantity: 1 },
    ],
  };

  beforeEach(async () => {
    catalogServiceSpy = {
      getCategories: vi.fn().mockReturnValue(of(mockCategories)),
      getIngredients: vi.fn().mockReturnValue(of(mockIngredients)),
      getDishes: vi.fn().mockReturnValue(of(mockDishes)),
      getCombos: vi.fn().mockReturnValue(of([])),
      createCombo: vi.fn().mockReturnValue(of({ id: 'combo-1', name: 'Almuerzo Dinámico', code: 'CMB-1', categoryId: 'cat-1', basePrice: 25, isActive: true, items: [] })),
      updateCombo: vi.fn().mockReturnValue(of({ id: 'combo-1', name: 'Almuerzo Editado', code: 'CMB-1', categoryId: 'cat-1', basePrice: 30, isActive: true, items: [] })),
      deleteCombo: vi.fn().mockReturnValue(of(void 0)),
      getModifierGroups: vi.fn().mockReturnValue(of([{ id: 'mg-1', name: 'Extras', minSelectable: 0, maxSelectable: 2, isRequired: false, modifiers: [{ id: 'm-1', name: 'Queso', additionalPrice: 5, sortOrder: 1 }] }])),
      createModifierGroup: vi.fn().mockReturnValue(of({ id: 'mg-2', name: 'Salsas', minSelectable: 0, maxSelectable: 1, isRequired: false, modifiers: [] })),
      updateModifierGroup: vi.fn().mockReturnValue(of({ id: 'mg-1', name: 'Extras Edit', minSelectable: 0, maxSelectable: 2, isRequired: false, modifiers: [] })),
      deleteModifierGroup: vi.fn().mockReturnValue(of(void 0)),
      getModifierGroupsForDish: vi.fn().mockReturnValue(of([])),
      assignModifierGroupsToDish: vi.fn().mockReturnValue(of(void 0)),
      createDish: vi.fn().mockReturnValue(of({ id: 'dish-3', name: 'Nuevo' } as DishDto)),
      updateDish: vi.fn().mockReturnValue(of({ id: 'dish-1', name: 'Hamburguesa Editada' } as DishDto)),
      updateDishInventoryStrategy: vi.fn().mockReturnValue(of({ id: 'dish-1', name: 'Hamburguesa Doble', inventoryStrategy: 'COMMERCIAL_NO_INVENTORY' } as DishDto)),
      getDishRecipe: vi.fn().mockReturnValue(of(mockRecipe)),
      updateDishRecipe: vi.fn().mockReturnValue(of(mockRecipe)),
      setBranchOverride: vi.fn().mockReturnValue(of(void 0)),
      cloneDish: vi.fn().mockReturnValue(of({ id: 'dish-clone', name: 'Clonado' } as DishDto)),
      createIngredient: vi.fn().mockReturnValue(of(mockIngredients[0])),
      updateIngredient: vi.fn().mockReturnValue(of({ ...mockIngredients[0], name: 'Carne Selecta' })),
      deleteIngredient: vi.fn().mockReturnValue(of(void 0)),
      linkIngredientToInventory: vi.fn().mockReturnValue(
        of({
          ...mockIngredients[1],
          inventoryItemId: 'inv-2',
          linkedToInventory: true,
        })
      ),
      createCategory: vi.fn().mockReturnValue(of(mockCategories[0])),
      updateCategory: vi.fn().mockReturnValue(of({ ...mockCategories[0], name: 'Platos Editados' })),
      deleteCategory: vi.fn().mockReturnValue(of(void 0)),
      uploadDishImage: vi.fn().mockReturnValue(of({ id: 'dish-1', name: 'Hamburguesa Doble', imageUrl: '/uploads/dishes/hamb.webp' } as DishDto)),
      suggestNextDishCode: vi.fn().mockReturnValue(of({ nextCode: 'PLA-1', prefix: 'PLA', suggestedSequence: 1 })),
      suggestNextComboCode: vi.fn().mockReturnValue(of({ nextCode: 'CMB-PLA-1', prefix: 'CMB-PLA', suggestedSequence: 1 })),
      getDailyMenus: vi.fn().mockReturnValue(of([])),
      getCurrentServiceSession: vi.fn().mockReturnValue(of(null)),
      duplicateDailyMenu: vi.fn(),
      getSuggestedMenu: vi.fn().mockReturnValue(of(null)),
      createDailyMenu: vi.fn(),
      updateDailyMenu: vi.fn(),
      deleteDailyMenu: vi.fn(),
      cloneDailyMenu: vi.fn(),
      configureServiceSession: vi.fn(),
      closeServiceSession: vi.fn(),
      getLifecycleImpact: vi.fn().mockReturnValue(
        of({
          entityType: 'DISH',
          entityId: 'dish-1',
          entityName: 'Hamburguesa Doble',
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
      updateEntityStatus: vi.fn().mockReturnValue(of({ id: 'dish-1', isActive: false })),
      deleteDish: vi.fn().mockReturnValue(of(void 0)),
      getArchivedItems: vi.fn().mockReturnValue(of([])),
      restoreArchivedItem: vi.fn().mockReturnValue(of({ id: 'dish-1', isActive: false })),
    };

    const currentUserSignal = signal<UserDto | null>(mockUser);
    authServiceSpy = {
      currentUser: currentUserSignal,
      hasPermission: (perm: string) => {
        const u = currentUserSignal();
        if (!u) return true;
        if (u.role === 'ADMIN_TENANT' || u.role === 'SUPERADMIN') return true;
        return u.permissions?.includes(perm) ?? false;
      },
    };

    branchesSignal = signal<BranchDto[]>([
      { id: 'branch-1', tenantId: 'tenant-1', name: 'Sucursal Central', address: '', phone: '', timezone: 'America/La_Paz', isActive: true, createdAt: '' },
    ]);
    activeBranchIdSignal = signal<string | null>('branch-1');

    await TestBed.configureTestingModule({
      imports: [CatalogComponent],
      providers: [
        provideRouter([]),
        { provide: CatalogService, useValue: catalogServiceSpy },
        {
          provide: PosService,
          useValue: {
            pricingRules: signal([]),
            loadPricingRules: vi.fn().mockResolvedValue([]),
            createPricingRule: vi.fn(),
            updatePricingRule: vi.fn(),
            togglePricingRule: vi.fn(),
            deletePricingRule: vi.fn(),
          },
        },
        { provide: AuthService, useValue: authServiceSpy },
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

  it('debe crearse correctamente e inicializar datos de categorías, insumos y platos', () => {
    expect(component).toBeTruthy();
    expect(catalogServiceSpy.getCategories).toHaveBeenCalled();
    expect(catalogServiceSpy.getIngredients).toHaveBeenCalled();
    expect(catalogServiceSpy.getDishes).toHaveBeenCalledWith('branch-1', true);
    expect(component.dishes().length).toBe(2);
    expect(component.categories().length).toBe(2);
    expect(component.ingredients().length).toBe(2);
  });

  it('debe cambiar de pestañas correctamente', () => {
    expect(component.activeTab()).toBe('dishes');

    component.setTab('ingredients');
    fixture.detectChanges();
    expect(component.activeTab()).toBe('ingredients');

    component.setTab('categories');
    fixture.detectChanges();
    expect(component.activeTab()).toBe('categories');

    component.setTab('dishes');
    fixture.detectChanges();
    expect(component.activeTab()).toBe('dishes');
  });

  it('debe filtrar platos por texto de búsqueda en nombre o código', () => {
    component.searchDishQuery.set('PL01');
    fixture.detectChanges();
    expect(component.filteredDishes().length).toBe(1);
    expect(component.filteredDishes()[0].code).toBe('PL01');

    component.searchDishQuery.set('Limonada');
    fixture.detectChanges();
    expect(component.filteredDishes().length).toBe(1);
    expect(component.filteredDishes()[0].name).toBe('Limonada Frozen');

    component.searchDishQuery.set('Inexistente');
    fixture.detectChanges();
    expect(component.filteredDishes().length).toBe(0);
  });

  it('debe filtrar platos por categoría seleccionada', () => {
    component.selectedCategoryFilter.set('cat-2');
    fixture.detectChanges();
    expect(component.filteredDishes().length).toBe(1);
    expect(component.filteredDishes()[0].name).toBe('Limonada Frozen');
  });

  it('debe abrir y cargar el modal de receta BOM para un plato', () => {
    const dish = mockDishes[0];
    component.openRecipeModal(dish);
    fixture.detectChanges();

    expect(component.showRecipeModal()).toBe(true);
    expect(component.selectedDish()).toEqual(dish);
    expect(catalogServiceSpy.getDishRecipe).toHaveBeenCalledWith('dish-1');
    expect(component.currentRecipe()).toEqual(mockRecipe);
    expect(component.editingRecipeItems().length).toBe(2);
  });

  it('debe permitir agregar y quitar insumos en la receta y guardarla', () => {
    component.openRecipeModal(mockDishes[0]);
    component.newRecipeIngredientId = 'ing-2';
    component.newRecipeQuantity = 2;
    component.addRecipeItem();

    // Actualizó la cantidad del ingrediente existente ing-2
    expect(component.editingRecipeItems().find((i) => i.ingredientId === 'ing-2')?.quantity).toBe(2);

    component.saveRecipe();
    expect(catalogServiceSpy.updateDishRecipe).toHaveBeenCalledWith('dish-1', expect.any(Array));
    expect(component.showRecipeModal()).toBe(false);
    expect(component.successMessage()).toContain('Receta para');
  });

  it('debe abrir el modal de sobreescritura de sucursal y guardar los ajustes', () => {
    const dish = mockDishes[0];
    component.openOverrideModal(dish);
    expect(component.showOverrideModal()).toBe(true);
    expect(component.overrideForm.priceOverride).toBe(45);

    component.overrideForm.priceOverride = 48.0;
    component.overrideForm.isAvailable = false;
    component.saveBranchOverride();

    expect(catalogServiceSpy.setBranchOverride).toHaveBeenCalledWith('dish-1', {
      branchId: 'branch-1',
      isAvailable: false,
      priceOverride: 48.0,
    });
    expect(component.showOverrideModal()).toBe(false);
    expect(component.successMessage()).toContain('Sobreescritura de sucursal aplicada');
  });

  it('debe abrir el modal de clonación, permitir duplicar en la misma sucursal y clonar hacia otra sucursal (TASK-632)', () => {
    const dish = mockDishes[0];
    // Con 1 sucursal: duplica en la misma con sufijo -COPIA
    expect(component.isMultiBranchUser()).toBe(false);
    component.openCloneModal(dish);
    expect(component.showCloneModal()).toBe(true);
    expect(component.cloneForm.newCode).toBe('PL01-COPIA');

    component.cloneForm.newName = 'Hamburguesa Clon Especial';
    component.saveCloneDish();

    expect(catalogServiceSpy.cloneDish).toHaveBeenCalledWith('dish-1', {
      targetBranchId: 'branch-1',
      newCode: 'PL01-COPIA',
      newName: 'Hamburguesa Clon Especial',
      newSalePrice: 45.0,
    });
    expect(component.showCloneModal()).toBe(false);
    expect(component.successMessage()).toContain('clonado');

    // Con >=2 sucursales autorizadas: habilita selector de sucursal destino y sugiere otra sucursal con código original
    branchesSignal.set([
      { id: 'branch-1', tenantId: 'tenant-1', name: 'Sucursal Central', address: '', phone: '', timezone: 'America/La_Paz', isActive: true, createdAt: '' },
      { id: 'branch-2', tenantId: 'tenant-1', name: 'Sucursal Norte', address: '', phone: '', timezone: 'America/La_Paz', isActive: true, createdAt: '' },
    ]);
    expect(component.isMultiBranchUser()).toBe(true);

    component.openCloneModal(dish);
    expect(component.cloneForm.targetBranchId).toBe('branch-2');
    expect(component.cloneForm.newCode).toBe('PL01');
    component.saveCloneDish();

    expect(catalogServiceSpy.cloneDish).toHaveBeenCalledWith('dish-1', {
      targetBranchId: 'branch-2',
      newCode: 'PL01',
      newName: 'Hamburguesa Doble',
      newSalePrice: 45.0,
    });
    expect(component.successMessage()).toContain('Sucursal Norte');
  });

  it('debe registrar un nuevo plato desde el modal', () => {
    component.openCreateDishModal();
    expect(component.showCreateDishModal()).toBe(true);

    component.newDishForm = {
      code: 'PL03',
      name: 'Pique Macho',
      categoryId: 'cat-1',
      salePrice: 60.0,
      description: 'Tradicional cochabambino',
      isActive: true,
    };

    component.saveDish();

    expect(catalogServiceSpy.createDish).toHaveBeenCalledWith(component.newDishForm);
    expect(component.showCreateDishModal()).toBe(false);
    expect(component.successMessage()).toContain('registrado exitosamente');
  });

  it('debe registrar un nuevo insumo y actualizar la lista', () => {
    component.openCreateIngredientModal();
    expect(component.showCreateIngredientModal()).toBe(true);

    component.newIngredientForm = {
      name: 'Papas Fritas Congeladas',
      unitOfMeasure: 'KG',
      minStockAlert: 20,
    };

    component.saveIngredient();

    expect(catalogServiceSpy.createIngredient).toHaveBeenCalledWith(component.newIngredientForm);
    expect(component.showCreateIngredientModal()).toBe(false);
    expect(component.successMessage()).toContain('registrado correctamente');
  });

  it('debe registrar una nueva categoría', () => {
    component.openCreateCategoryModal();
    expect(component.showCreateCategoryModal()).toBe(true);

    component.newCategoryForm = {
      name: 'Postres y Cafés',
      codePrefix: 'POS',
      icon: '🍰',
      sortOrder: 3,
    };

    component.saveCategory();

    expect(catalogServiceSpy.createCategory).toHaveBeenCalledWith(component.newCategoryForm);
    expect(component.showCreateCategoryModal()).toBe(false);
    expect(component.successMessage()).toContain('creada exitosamente');
  });

  describe('Recorte y Carga de Fotografías de Platos (ADR-0021 / PB-036 / TASK-506)', () => {
    it('debe abrir el cropper al seleccionar archivo para un plato existente y subir la imagen al recortar', () => {
      const dish = mockDishes[0];
      const mockFile = new File(['dummy-bytes'], 'plato.jpg', { type: 'image/jpeg' });
      const mockEvent = { target: { files: [mockFile], value: 'fake-path' } } as unknown as Event;

      component.onImageFileSelected(mockEvent, dish);

      expect(component.isCropperOpen()).toBe(true);
      expect(component.selectedImageFileForCropper()).toBe(mockFile);
      expect(component.targetDishForCropper()).toEqual(dish);

      const croppedBlob = new Blob(['webp-data'], { type: 'image/webp' });
      component.onCroppedImage(croppedBlob);

      expect(catalogServiceSpy.uploadDishImage).toHaveBeenCalledWith('dish-1', croppedBlob);
      expect(component.isCropperOpen()).toBe(false);
      expect(component.successMessage()).toContain('actualizada exitosamente');
      expect(catalogServiceSpy.getDishes).toHaveBeenCalled();
    });

    it('debe permitir cancelar el cropper sin efectuar cambios', () => {
      component.isCropperOpen.set(true);
      component.targetDishForCropper.set(mockDishes[0]);
      component.selectedImageFileForCropper.set(new File([], 'test.jpg'));

      component.onCropperCancel();

      expect(component.isCropperOpen()).toBe(false);
      expect(component.targetDishForCropper()).toBeNull();
      expect(component.selectedImageFileForCropper()).toBeNull();
    });

    it('debe asociar y subir la imagen recortada al registrar un nuevo plato', () => {
      // 1. Abrir modal y seleccionar imagen
      component.openCreateDishModal();
      const mockFile = new File(['bytes'], 'nuevo.png', { type: 'image/png' });
      const mockEvent = { target: { files: [mockFile], value: 'fake' } } as unknown as Event;

      component.onImageFileSelected(mockEvent);
      expect(component.isCropperOpen()).toBe(true);
      expect(component.targetDishForCropper()).toBeNull();

      // 2. Simular recorte
      const croppedBlob = new Blob(['webp-blob'], { type: 'image/webp' });
      // Mock createObjectURL
      const origCreateObjUrl = URL.createObjectURL;
      const origRevokeObjUrl = URL.revokeObjectURL;
      URL.createObjectURL = vi.fn().mockReturnValue('blob:http://localhost/fake-blob');
      URL.revokeObjectURL = vi.fn();

      component.onCroppedImage(croppedBlob);

      expect(component.isCropperOpen()).toBe(false);
      expect(component.newDishImagePreview()).toBe('blob:http://localhost/fake-blob');
      expect(component.pendingNewDishImageBlob()).toBe(croppedBlob);

      // 3. Completar formulario y guardar
      component.newDishForm = {
        code: 'PL04',
        name: 'Silpancho',
        categoryId: 'cat-1',
        salePrice: 35.0,
        description: 'Con huevo y arroz',
        isActive: true,
      };

      component.saveDish();

      expect(catalogServiceSpy.createDish).toHaveBeenCalledWith(component.newDishForm);
      expect(catalogServiceSpy.uploadDishImage).toHaveBeenCalledWith('dish-3', croppedBlob);
      expect(component.showCreateDishModal()).toBe(false);
      expect(component.successMessage()).toContain('registrado con fotografía exitosamente');

      URL.createObjectURL = origCreateObjUrl;
      URL.revokeObjectURL = origRevokeObjUrl;
    });
  });

  describe('TASK-507: Asistente SKU, Selector de Emojis y Ordenamiento en Catálogo (PB-048)', () => {
    it('debe inicializar el orden de la nueva categoría en MAX + 1 al abrir el modal', () => {
      component.openCreateCategoryModal();
      expect(component.showCreateCategoryModal()).toBe(true);
      // mockCategories tiene sortOrder 1 y 2 -> siguiente debe ser 3
      expect(component.newCategoryForm.sortOrder).toBe(3);
      expect(component.newCategoryForm.icon).toBe('🍽️');
      expect(component.prefixConflictError()).toBeNull();
    });

    it('debe autoderivar el prefijo al escribir el nombre de la categoría si no fue editado manualmente', () => {
      component.openCreateCategoryModal();
      component.onCategoryNameChange('Hamburguesas Gourmet');
      expect(component.newCategoryForm.codePrefix).toBe('HAM');

      component.onCategoryNameChange('Pizzas');
      expect(component.newCategoryForm.codePrefix).toBe('PIZ');
    });

    it('debe detectar conflicto de prefijo si ya existe otra categoría con el mismo código', () => {
      component.openCreateCategoryModal();
      // 'PLA' ya existe en mockCategories (Platos Fuertes)
      component.onCategoryNameChange('Platos Especiales');
      expect(component.newCategoryForm.codePrefix).toBe('PLA');
      expect(component.prefixConflictError()).toContain('ya está en uso');

      // Si no existe, no hay conflicto
      component.onCategoryNameChange('Postres y Dulces');
      expect(component.newCategoryForm.codePrefix).toBe('POS');
      expect(component.prefixConflictError()).toBeNull();
    });

    it('no debe sobreescribir el prefijo si el usuario lo editó manualmente', () => {
      component.openCreateCategoryModal();
      component.newCategoryForm.codePrefix = 'CUSTOM';
      component.onCategoryPrefixManualInput();

      component.onCategoryNameChange('Bebidas Calientes');
      expect(component.newCategoryForm.codePrefix).toBe('CUSTOM');
    });

    it('debe actualizar el icono de la categoría al seleccionar un emoji', () => {
      component.openCreateCategoryModal();
      component.onEmojiSelected('🍕');
      expect(component.newCategoryForm.icon).toBe('🍕');
    });

    it('debe sugerir automáticamente el código de plato al abrir el modal de nuevo plato', () => {
      catalogServiceSpy.suggestNextDishCode.mockReturnValue(of({ nextCode: 'PLA-1', prefix: 'PLA', suggestedSequence: 1 }));

      component.openCreateDishModal();
      expect(component.showCreateDishModal()).toBe(true);
      expect(catalogServiceSpy.suggestNextDishCode).toHaveBeenCalledWith('cat-1');
      expect(component.newDishForm.code).toBe('PLA-1');
    });

    it('debe sugerir nuevo código al cambiar de categoría si el código no fue editado manualmente', () => {
      catalogServiceSpy.suggestNextDishCode.mockReturnValue(of({ nextCode: 'BEB-1', prefix: 'BEB', suggestedSequence: 1 }));

      component.openCreateDishModal();
      component.onDishCategoryChange('cat-2');

      expect(catalogServiceSpy.suggestNextDishCode).toHaveBeenCalledWith('cat-2');
      expect(component.newDishForm.code).toBe('BEB-1');
    });

    it('no debe sobreescribir el código al cambiar de categoría si el usuario lo ingresó manualmente', () => {
      catalogServiceSpy.suggestNextDishCode.mockReturnValue(of({ nextCode: 'BEB-1', prefix: 'BEB', suggestedSequence: 1 }));

      component.openCreateDishModal();
      component.newDishForm.code = 'MANUAL-99';
      component.onDishCodeManualInput();

      component.onDishCategoryChange('cat-2');
      // No debe sobreescribir MANUAL-99
      expect(component.newDishForm.code).toBe('MANUAL-99');
    });

    it('debe permitir forzar la sugerencia de código con el botón manual', () => {
      catalogServiceSpy.suggestNextDishCode.mockReturnValue(of({ nextCode: 'BEB-5', prefix: 'BEB', suggestedSequence: 5 }));

      component.openCreateDishModal();
      component.newDishForm.categoryId = 'cat-2';
      component.newDishForm.code = 'MANUAL-99';
      component.onDishCodeManualInput();

      component.suggestCodeManually();
      expect(catalogServiceSpy.suggestNextDishCode).toHaveBeenCalledWith('cat-2');
      expect(component.newDishForm.code).toBe('BEB-5');
    });
  });

  describe('Edición de platos y categorías (TASK-631)', () => {
    it('debe abrir el modal de edición de plato y guardar mediante updateDish()', () => {
      component.openEditDishModal(mockDishes[0]);

      expect(component.editingDishId()).toBe('dish-1');
      expect(component.newDishForm.name).toBe('Hamburguesa Doble');

      component.newDishForm.name = 'Hamburguesa Editada';
      component.saveDish();

      expect(catalogServiceSpy.updateDish).toHaveBeenCalledWith('dish-1', expect.objectContaining({
        name: 'Hamburguesa Editada',
      }));
    });

    it('debe abrir el modal de edición de categoría y guardar mediante updateCategory()', () => {
      component.openEditCategoryModal(mockCategories[0]);

      expect(component.editingCategoryId()).toBe('cat-1');
      component.newCategoryForm.name = 'Platos Editados';
      component.saveCategory();

      expect(catalogServiceSpy.updateCategory).toHaveBeenCalledWith('cat-1', expect.objectContaining({
        name: 'Platos Editados',
      }));
    });

    it('debe confirmar y eliminar una categoría sin platos mediante deleteCategory()', () => {
      component.requestDeleteCategory(mockCategories[1]);
      component.confirmDeleteCategory();

      expect(catalogServiceSpy.deleteCategory).toHaveBeenCalledWith('cat-2');
    });
  });

  describe('Combos Embebidos, Auto-código, Categorías Reales y Notificaciones (TASK-708 / TASK-709 / TASK-710)', () => {
    it('debe renderizar título Catálogo y las 6 pestañas incluyendo Menús integrado', () => {
      const heading = fixture.nativeElement.querySelector('h1');
      expect(heading?.textContent?.trim()).toContain('Catálogo');
      expect(heading?.textContent?.trim()).not.toContain('Recetas');

      const tabButtons = Array.from(
        fixture.nativeElement.querySelectorAll('[role="tab"]')
      ) as HTMLElement[];
      const labels = tabButtons.map((b) => b.textContent?.trim());
      expect(labels).toEqual(
        expect.arrayContaining([
          expect.stringContaining('Productos / Servicios'),
          expect.stringContaining('Listas de Venta'),
          expect.stringContaining('Categorías'),
          expect.stringContaining('Combos'),
          expect.stringContaining('Complementos'),
          expect.stringContaining('Materias Primas'),
        ])
      );

      component.activeTab.set('menus');
      fixture.detectChanges();
      expect(fixture.nativeElement.querySelector('app-daily-menus')).toBeTruthy();
    });

    it('debe abrir el editor de combo embebido (sin modal bloqueante), inferir código y permitir volver a Combos', () => {
      catalogServiceSpy.suggestNextComboCode
        .mockReturnValueOnce(of({ nextCode: 'CMB-PLA-01', prefix: 'CMB-PLA', suggestedSequence: 1 }))
        .mockReturnValueOnce(of({ nextCode: 'CMB-BEB-02', prefix: 'CMB-BEB', suggestedSequence: 2 }));

      component.activeTab.set('combos');
      component.openCreateComboModal();
      fixture.detectChanges();

      expect(component.isComboEditorOpen()).toBe(true);
      const editorPanel = fixture.nativeElement.querySelector('[data-testid="combo-editor-panel"]');
      expect(editorPanel).toBeTruthy();
      expect(editorPanel.classList.contains('fixed')).toBe(false);
      expect(catalogServiceSpy.suggestNextComboCode).toHaveBeenCalledWith('cat-1');
      expect(component.comboForm.code).toBe('CMB-PLA-01');

      // Al cambiar categoría de combo nuevo, vuelve a inferir código
      component.onComboCategoryChange('cat-2');
      expect(catalogServiceSpy.suggestNextComboCode).toHaveBeenCalledWith('cat-2');
      expect(component.comboForm.code).toBe('CMB-BEB-02');

      // Volver a lista con botón "Volver a Combos"
      const backBtn = fixture.nativeElement.querySelector('[data-testid="back-to-combos-btn"]') as HTMLButtonElement;
      expect(backBtn?.textContent).toContain('Volver a Combos');
      backBtn.click();
      fixture.detectChanges();
      expect(component.isComboEditorOpen()).toBe(false);
    });

    it('no debe sobreescribir el código del combo si fue editado manualmente', () => {
      catalogServiceSpy.suggestNextComboCode.mockReturnValue(
        of({ nextCode: 'CMB-PLA-01', prefix: 'CMB-PLA', suggestedSequence: 1 })
      );

      component.openCreateComboModal();
      component.comboForm.code = 'MI-COMBO-PROPIO';
      component.onComboCodeManualInput();

      component.onComboCategoryChange('cat-2');
      expect(component.comboForm.code).toBe('MI-COMBO-PROPIO');
    });

    it('debe crear un combo dinámico CATEGORY con cardinalidad 0..* y modifierGroupIds', () => {
      const notificationService = TestBed.inject(NotificationService);
      const notifySpy = vi.spyOn(notificationService, 'success');

      component.activeTab.set('combos');
      component.openCreateComboModal();
      component.comboForm.code = 'ALM-CAT-01';
      component.comboForm.name = 'Combo Familiar';
      component.comboForm.basePrice = 65;

      const slot = component.comboForm.items[0];
      component.onComboItemSourceChange(slot, 'CATEGORY');
      slot.categoryId = 'cat-2';
      component.onComboItemMinChange(slot, 0);
      slot.maxSelections = 3;
      component.toggleComboModifierGroup('mg-1');

      component.saveCombo();

      expect(catalogServiceSpy.createCombo).toHaveBeenCalledWith(
        expect.objectContaining({
          code: 'ALM-CAT-01',
          name: 'Combo Familiar',
          modifierGroupIds: ['mg-1'],
          items: expect.arrayContaining([
            expect.objectContaining({
              selectionSource: 'CATEGORY',
              categoryId: 'cat-2',
              minSelections: 0,
              maxSelections: 3,
              isRequired: false,
            }),
          ]),
        })
      );
      expect(notifySpy).toHaveBeenCalled();
      expect(component.isComboEditorOpen()).toBe(false);
    });

    it('debe enrutar errores de validación al NotificationService y mostrar feedback inline dentro del formulario activo', () => {
      const notificationService = TestBed.inject(NotificationService);
      const errorSpy = vi.spyOn(notificationService, 'error');

      component.activeTab.set('combos');
      component.openCreateComboModal();
      component.comboForm.name = '';
      component.comboForm.code = '';
      component.saveCombo();
      fixture.detectChanges();

      expect(errorSpy).toHaveBeenCalled();
      const inlineAlert = fixture.nativeElement.querySelector('[data-testid="active-form-error"]');
      expect(inlineAlert).toBeTruthy();
      expect(inlineAlert.textContent).toContain('Código, nombre y categoría son obligatorios');
    });

    it('debe crear un grupo de complementos y asignarlo al guardar un plato', () => {
      component.openCreateModifierGroupModal();
      component.modifierGroupForm.name = 'Salsas';
      component.modifierGroupForm.modifiers[0].name = 'Salsa Picante';
      component.saveModifierGroup();

      expect(catalogServiceSpy.createModifierGroup).toHaveBeenCalled();

      component.openCreateDishModal();
      component.newDishForm.code = 'PL-99';
      component.newDishForm.name = 'Pollo Dorado';
      component.toggleDishModifierGroup('mg-1');
      component.saveDish();

      expect(catalogServiceSpy.assignModifierGroupsToDish).toHaveBeenCalledWith('dish-3', ['mg-1']);
    });
  });

  describe('Edición y eliminación segura de insumos (TASK-635)', () => {
    it('debe editar y eliminar un insumo desde Catálogo', () => {
      component.openEditIngredientModal(mockIngredients[0]);
      expect(component.editingIngredientId()).toBe('ing-1');
      component.newIngredientForm.name = 'Carne Selecta';
      component.saveIngredient();

      expect(catalogServiceSpy.updateIngredient).toHaveBeenCalledWith(
        'ing-1',
        expect.objectContaining({ name: 'Carne Selecta' })
      );

      component.requestDeleteIngredient(mockIngredients[1]);
      component.confirmDeleteIngredient();
      expect(catalogServiceSpy.deleteIngredient).toHaveBeenCalledWith('ing-2');
    });
  });

  describe('Selector de InventoryStrategy por Vendible (ADR-0015 / TASK-711 / TASK-915)', () => {
    it('debe mostrar el tipado no redundante en el modal y enviar PATCH cuando cambia en edición', () => {
      component.openEditDishModal({ ...mockDishes[0], inventoryStrategy: 'RECIPE_BOM_STRICT' });
      fixture.detectChanges();

      const select = fixture.nativeElement.querySelector(
        '[data-testid="dish-item-type-select"]'
      ) as HTMLSelectElement | null;
      expect(select).toBeTruthy();

      component.onSellableArchetypeChange('PHYSICAL_DIRECT');
      component.saveDish();

      expect(catalogServiceSpy.updateDish).toHaveBeenCalledWith(
        'dish-1',
        expect.objectContaining({ inventoryStrategy: 'DISH_AS_INVENTORY_UNIT' })
      );
      expect(catalogServiceSpy.updateDishInventoryStrategy).toHaveBeenCalledWith(
        'dish-1',
        'DISH_AS_INVENTORY_UNIT'
      );
    });

    it('debe permitir cambiar la estrategia desde la fila de la tabla llamando a PATCH /inventory-strategy', () => {
      component.onRowInventoryStrategyChange(mockDishes[0], 'COMMERCIAL_NO_INVENTORY');

      expect(catalogServiceSpy.updateDishInventoryStrategy).toHaveBeenCalledWith(
        'dish-1',
        'COMMERCIAL_NO_INVENTORY'
      );
      const updatedDish = component.dishes().find((d) => d.dishId === 'dish-1');
      expect(updatedDish?.inventoryStrategy).toBe('COMMERCIAL_NO_INVENTORY');
    });
  });

  describe('Puente Insumos -> Inventario (TASK-712 / PB-071)', () => {
    it('debe mostrar badges Vinculado a Inventario vs Solo Catálogo y el botón Vincular a Inventario solo para insumos no vinculados', () => {
      component.setTab('ingredients');
      fixture.detectChanges();

      const badgeLinked = fixture.nativeElement.querySelector('[data-testid="ingredient-status-badge-ing-1"]') as HTMLElement;
      const badgeUnlinked = fixture.nativeElement.querySelector('[data-testid="ingredient-status-badge-ing-2"]') as HTMLElement;
      expect(badgeLinked.textContent).toContain('Vinculado a Inventario');
      expect(badgeUnlinked.textContent).toContain('Solo Catálogo');

      const linkBtnIng1 = fixture.nativeElement.querySelector('[data-testid="link-ingredient-btn-ing-1"]');
      const linkBtnIng2 = fixture.nativeElement.querySelector('[data-testid="link-ingredient-btn-ing-2"]');
      expect(linkBtnIng1).toBeFalsy();
      expect(linkBtnIng2).toBeTruthy();
    });

    it('debe vincular un insumo existente en 1 clic llamando a linkIngredientToInventory() y actualizar su badge', () => {
      component.setTab('ingredients');
      fixture.detectChanges();

      const linkBtn = fixture.nativeElement.querySelector('[data-testid="link-ingredient-btn-ing-2"] button') as HTMLButtonElement;
      expect(linkBtn).toBeTruthy();
      linkBtn.click();
      fixture.detectChanges();

      expect(catalogServiceSpy.linkIngredientToInventory).toHaveBeenCalledWith('ing-2');
      const updatedIng = component.ingredients().find((i) => i.id === 'ing-2');
      expect(updatedIng?.linkedToInventory).toBe(true);
      expect(updatedIng?.inventoryItemId).toBe('inv-2');

      const badgeNowLinked = fixture.nativeElement.querySelector('[data-testid="ingredient-status-badge-ing-2"]') as HTMLElement;
      expect(badgeNowLinked.textContent).toContain('Vinculado a Inventario');
      expect(fixture.nativeElement.querySelector('[data-testid="link-ingredient-btn-ing-2"]')).toBeFalsy();
    });

    it('debe inicializar el toggle de sincronización desde inventory.auto_sync_from_catalog y enviar syncToInventory e inventoryCode al crear insumo', () => {
      const configService = TestBed.inject(ConfigurationService);
      vi.spyOn(configService, 'loadParameters').mockReturnValue(
        of([
          {
            key: 'inventory.auto_sync_from_catalog',
            name: 'Auto sync',
            description: '',
            category: 'INVENTORY',
            type: 'BOOLEAN',
            effectiveValue: 'false',
            defaultValue: 'true',
            scope: 'BRANCH',
            inheritedFrom: 'BRANCH',
            isOverridden: true,
            criticality: 'MEDIUM',
            requiresRestart: false,
            options: [],
          },
        ])
      );

      component.loadInventoryAutoSyncParameter();
      expect(component.autoSyncFromCatalogDefault()).toBe(false);

      component.openCreateIngredientModal();
      fixture.detectChanges();

      const syncCheckbox = fixture.nativeElement.querySelector('[data-testid="ingredient-sync-checkbox"]') as HTMLInputElement;
      expect(syncCheckbox).toBeTruthy();
      expect(component.newIngredientForm.syncToInventory).toBe(false);

      // Activar manualmente mediante clic en el checkbox e ingresar SKU opcional
      syncCheckbox.click();
      fixture.detectChanges();

      expect(component.newIngredientForm.syncToInventory).toBe(true);
      const skuInput = fixture.nativeElement.querySelector('[data-testid="ingredient-inventory-code-input"]') as HTMLInputElement;
      expect(skuInput).toBeTruthy();

      component.newIngredientForm.name = 'Mantequilla';
      component.newIngredientForm.unitOfMeasure = 'KG';
      component.newIngredientForm.minStockAlert = 2;
      component.newIngredientForm.inventoryCode = 'MAN-01';
      component.saveIngredient();

      expect(catalogServiceSpy.createIngredient).toHaveBeenCalledWith(
        expect.objectContaining({
          name: 'Mantequilla',
          unitOfMeasure: 'KG',
          minStockAlert: 2,
          syncToInventory: true,
          inventoryCode: 'MAN-01',
        })
      );
    });

    it('debe autocalcular el precio base del combo sumando componentes fijos cuando no se editó manualmente (TASK-808)', () => {
      component.activeTab.set('combos');
      component.openCreateComboModal();
      fixture.detectChanges();

      // Primer plato seleccionado por defecto: dish-1 con effectivePrice 45.0
      expect(component.comboForm.basePrice).toBe(45);

      // Al agregar otro bloque fijo, suma automáticamente (45 + 45 = 90)
      component.addComboItem();
      expect(component.comboForm.basePrice).toBe(90);

      // Si el usuario fija un precio manual (> 0), añadir o cambiar componentes no lo sobreescribe
      component.onComboPriceManualInput(79);
      component.onComboFixedDishChange(component.comboForm.items[1], 'dish-2');
      expect(component.comboForm.basePrice).toBe(79);

      // Si regresa a 0, vuelve a recalcular desde componentes (45 + 15 = 60)
      component.onComboPriceManualInput(0);
      expect(component.comboForm.basePrice).toBe(60);
    });

    it('debe forzar COMMERCIAL_NO_INVENTORY al seleccionar itemType=SERVICE y ocultar el botón de receta en servicios (TASK-907)', () => {
      component.dishes.set([
        {
          dishId: 'srv-1',
          code: 'SRV-001',
          name: 'Mensualidad Full',
          categoryId: 'cat-1',
          categoryName: 'Platos Fuertes',
          basePrice: 220,
          effectivePrice: 220,
          hasOverride: false,
          isAvailable: true,
          inventoryStrategy: 'COMMERCIAL_NO_INVENTORY',
          itemType: 'SERVICE',
        },
      ]);
      fixture.detectChanges();

      expect(fixture.nativeElement.querySelector('[data-testid="dish-service-badge"]')).toBeTruthy();
      expect(fixture.nativeElement.querySelector('[data-testid="view-recipe-btn"]')).toBeFalsy();

      component.openCreateDishModal();
      fixture.detectChanges();
      expect(component.newDishForm.itemType).toBe('PHYSICAL_PRODUCT');

      component.onDishItemTypeChange('SERVICE');
      fixture.detectChanges();

      expect(component.newDishForm.itemType).toBe('SERVICE');
      expect(component.newDishForm.inventoryStrategy).toBe('COMMERCIAL_NO_INVENTORY');
      expect(fixture.nativeElement.querySelector('[data-testid="service-no-inventory-notice"]')).toBeTruthy();
      expect(fixture.nativeElement.querySelector('[data-testid="dish-inventory-strategy-select"]')).toBeFalsy();
    });
  });

  describe('Reconceptualización Multi-Rubro TASK-915 (Tipado, Alta 1-Clic, Materias Primas y Complementos)', () => {
    it('debe configurar alta 1-clic a Inventario en vendibles físicos directos y filtrar por arquetipo', () => {
      component.dishes.set([
        {
          dishId: 'd-prod',
          code: 'BEB-01',
          name: 'Agua 500ml',
          categoryId: 'cat-1',
          categoryName: 'Bebidas',
          basePrice: 8,
          effectivePrice: 8,
          hasOverride: false,
          isAvailable: true,
          inventoryStrategy: 'DISH_AS_INVENTORY_UNIT',
          itemType: 'PHYSICAL_PRODUCT',
        },
        {
          dishId: 'd-srv',
          code: 'MEM-01',
          name: 'Plan Mensual',
          categoryId: 'cat-1',
          categoryName: 'Membresías',
          basePrice: 180,
          effectivePrice: 180,
          hasOverride: false,
          isAvailable: true,
          inventoryStrategy: 'COMMERCIAL_NO_INVENTORY',
          itemType: 'SERVICE',
        },
      ]);
      component.selectedArchetypeFilter.set('SERVICE');
      fixture.detectChanges();
      expect(component.filteredDishes().map((d) => d.dishId)).toEqual(['d-srv']);

      component.openCreateDishModal();
      component.onSellableArchetypeChange('PHYSICAL_DIRECT');
      component.newDishForm.syncToInventory = true;
      component.newDishForm.initialStock = 24;
      component.newDishForm.inventoryUnit = 'UNIT';
      fixture.detectChanges();

      expect(component.newDishForm.itemType).toBe('PHYSICAL_PRODUCT');
      expect(component.newDishForm.inventoryStrategy).toBe('DISH_AS_INVENTORY_UNIT');
      expect(fixture.nativeElement.querySelector('[data-testid="dish-1click-inventory-box"]')).toBeTruthy();
    });

    it('debe mostrar stock en vivo en Materias Primas y desplegar ayuda contextual ¿Qué es esto? en Complementos', () => {
      component.ingredients.set([
        {
          id: 'ing-live-1',
          name: 'Proteína Whey',
          unitOfMeasure: 'KG',
          minStockAlert: 2,
          inventoryItemId: 'inv-live-1',
          linkedToInventory: true,
          inventoryCode: 'INV-0099',
          currentStock: 12.5,
          inventoryMinStock: 2,
          baseUnitCost: 145,
          lowStock: false,
        },
      ]);
      component.setTab('ingredients');
      fixture.detectChanges();

      const liveCell = fixture.nativeElement.querySelector('[data-testid="ingredient-live-stock-ing-live-1"]') as HTMLElement;
      expect(liveCell).toBeTruthy();
      expect(liveCell.textContent).toContain('12.50');

      component.setTab('modifiers');
      fixture.detectChanges();
      const helpBtn = fixture.nativeElement.querySelector('[data-testid="modifiers-help-btn"]') as HTMLButtonElement;
      expect(helpBtn).toBeTruthy();
      helpBtn.click();
      fixture.detectChanges();
      expect(fixture.nativeElement.querySelector('[data-testid="modifiers-help-panel"]')).toBeTruthy();
    });

    it('debe soportar vinculación a Inventario directo (INV:) en opciones de Complementos', () => {
      const modReq = { name: 'Agua Extra', additionalPrice: 5, ingredientId: null as string | null, inventoryItemId: null as string | null, quantityConsumed: 0, sortOrder: 1 };
      component.onModifierKardexChange(modReq, 'INV:inv-item-99');
      expect(modReq.inventoryItemId).toBe('inv-item-99');
      expect(modReq.ingredientId).toBeNull();
      expect(modReq.quantityConsumed).toBe(1);
    });
  });

  describe('Wave 1 Lifecycle: Pausado, Eliminación Suave con Impacto y Archivados (TASK-1028)', () => {
    it('filtra vendibles activos vs pausados y excluye pausados de activeDishes()', () => {
      component.dishes.set([
        {
          dishId: 'dish-active',
          code: 'PLA-1',
          name: 'Salchipapa',
          categoryId: 'cat-1',
          categoryName: 'Platos Fuertes',
          basePrice: 25,
          effectivePrice: 25,
          hasOverride: false,
          isAvailable: true,
          isActive: true,
        },
        {
          dishId: 'dish-paused',
          code: 'PLA-2',
          name: 'Silpancho Pausado',
          categoryId: 'cat-1',
          categoryName: 'Platos Fuertes',
          basePrice: 30,
          effectivePrice: 30,
          hasOverride: false,
          isAvailable: false,
          isActive: false,
        },
      ]);

      expect(component.activeDishes().map((d) => d.dishId)).toEqual(['dish-active']);

      component.selectedStatusFilter.set('PAUSED');
      expect(component.filteredDishes().map((d) => d.dishId)).toEqual(['dish-paused']);

      component.selectedStatusFilter.set('ACTIVE');
      expect(component.filteredDishes().map((d) => d.dishId)).toEqual(['dish-active']);
    });

    it('evalúa impacto previo antes de archivar un vendible y ejecuta deleteDish con la resolución elegida', () => {
      component.openLifecycleAction('DISH', 'dish-1', 'Hamburguesa Doble', 'DELETE');
      expect(catalogServiceSpy.getLifecycleImpact).toHaveBeenCalledWith('DISH', 'dish-1', 'DELETE');
      expect(component.showLifecycleModal()).toBe(true);

      component.onLifecycleConfirm({
        resolution: 'PAUSE_STRICT_DEPENDENTS',
        applyToLinkedInventory: true,
      });

      expect(catalogServiceSpy.deleteDish).toHaveBeenCalledWith('dish-1', {
        resolution: 'PAUSE_STRICT_DEPENDENTS',
        applyToLinkedInventory: true,
      });
      expect(component.showLifecycleModal()).toBe(false);
    });

    it('pausa mediante updateEntityStatus y delega Archivados a Papelera de Empresa respetando catalog:delete (TASK-1044)', () => {
      component.openLifecycleAction('DISH', 'dish-1', 'Hamburguesa Doble', 'DISABLE');
      component.onLifecycleConfirm({ resolution: 'PAUSE_STRICT_DEPENDENTS' });

      expect(catalogServiceSpy.updateEntityStatus).toHaveBeenCalledWith('DISH', 'dish-1', {
        isActive: false,
        execution: { resolution: 'PAUSE_STRICT_DEPENDENTS' },
      });

      expect(fixture.nativeElement.querySelector('[data-testid="open-archived-catalog-btn"]')).toBeFalsy();

      const authService = TestBed.inject(AuthService);
      authService.currentUser.set({
        id: 'u-mgr',
        tenantId: 'tenant-1',
        branchId: 'branch-1',
        username: 'gerente',
        role: 'BRANCH_MANAGER',
        permissions: ['catalog:read', 'catalog:write'],
      } as never);
      fixture.detectChanges();

      expect(component.canDeleteCatalog()).toBe(false);
      expect(fixture.nativeElement.querySelector('[data-testid^="delete-dish-"]')).toBeFalsy();

      authService.currentUser.set({
        id: 'u-mgr-del',
        tenantId: 'tenant-1',
        branchId: 'branch-1',
        username: 'gerente_del',
        role: 'BRANCH_MANAGER',
        permissions: ['catalog:read', 'catalog:write', 'catalog:delete'],
      } as never);
      fixture.detectChanges();

      expect(component.canDeleteCatalog()).toBe(true);
      expect(fixture.nativeElement.querySelector('[data-testid^="delete-dish-"]')).toBeTruthy();
    });
  });

  describe('Rediseño Sidebars Relativos, BOM Integrado, Orden POS, Paginación y Badges WCAG (TASK-1054)', () => {
    it('migra los modales de Producto, Categoría, Complemento, Materia Prima y Clonación a <app-drawer> relativo con stepper de 3 pasos y BOM integrado', async () => {
      component.openEditDishModal({
        ...mockDishes[0],
        inventoryStrategy: 'RECIPE_BOM_STRICT',
        sortOrder: 40,
      });
      fixture.detectChanges();
      await fixture.whenStable();
      fixture.detectChanges();

      const dishDrawer = fixture.nativeElement.querySelector('app-drawer[data-testid="dish-drawer"]');
      expect(dishDrawer).toBeTruthy();
      expect(dishDrawer?.hasAttribute('pageDrawer')).toBe(true);
      expect(fixture.nativeElement.querySelector('[data-testid="dish-step-1"]')).toBeTruthy();
      expect(fixture.nativeElement.querySelector('[data-testid="dish-step-2"]')).toBeTruthy();
      expect(fixture.nativeElement.querySelector('[data-testid="dish-step-3"]')).toBeTruthy();
      expect(catalogServiceSpy.getDishRecipe).toHaveBeenCalledWith('dish-1');
      expect(component.newDishForm.sortOrder).toBe(40);

      const sortOrderInput = fixture.nativeElement.querySelector('[data-testid="new-dish-sort-order"]') as HTMLInputElement;
      expect(sortOrderInput).toBeTruthy();
      expect(Number(sortOrderInput.value)).toBe(40);

      // Step 2 contiene la composición BOM embebida y guarda updateDishRecipe junto con saveDish()
      expect(fixture.nativeElement.querySelector('[data-testid="dish-bom-ingredient-select"]')).toBeTruthy();
      component.saveDish();
      expect(catalogServiceSpy.updateDishRecipe).toHaveBeenCalledWith('dish-1', [
        { ingredientId: 'ing-1', quantity: 0.3 },
        { ingredientId: 'ing-2', quantity: 1 },
      ]);

      // Categoría, Complementos, Materia Prima y Clonar también usan <app-drawer>
      component.openCreateCategoryModal();
      fixture.detectChanges();
      expect(fixture.nativeElement.querySelector('app-drawer[data-testid="category-drawer"]')).toBeTruthy();
      component.closeCreateCategoryModal();

      component.openCreateModifierGroupModal();
      fixture.detectChanges();
      expect(fixture.nativeElement.querySelector('app-drawer[data-testid="modifier-group-drawer"]')).toBeTruthy();
      component.closeModifierGroupModal();

      component.openCreateIngredientModal();
      fixture.detectChanges();
      expect(fixture.nativeElement.querySelector('app-drawer[data-testid="ingredient-drawer"]')).toBeTruthy();
      component.closeCreateIngredientModal();

      component.openCloneModal(mockDishes[0]);
      fixture.detectChanges();
      expect(fixture.nativeElement.querySelector('app-drawer[data-testid="clone-drawer"]')).toBeTruthy();
    });

    it('limpia botones de fila (sin Foto/Composición/Ajustar), usa Deshabilitar/Habilitar, <app-badge> y paginación en Productos y Servicios', () => {
      const manyDishes: DishPriceDto[] = Array.from({ length: 13 }, (_, idx) => ({
        dishId: `d-${idx + 1}`,
        code: `P-${String(idx + 1).padStart(2, '0')}`,
        name: `Producto ${idx + 1}`,
        categoryId: 'cat-1',
        categoryName: 'Platos Fuertes',
        basePrice: 10 + idx,
        effectivePrice: 10 + idx,
        hasOverride: false,
        isAvailable: true,
        isActive: idx !== 1,
        inventoryStrategy: 'RECIPE_BOM_STRICT',
      }));
      component.dishes.set(manyDishes);
      fixture.detectChanges();

      expect(fixture.nativeElement.querySelector('[data-testid="upload-image-label"]')).toBeFalsy();
      expect(fixture.nativeElement.querySelector('[data-testid="view-recipe-btn"]')).toBeFalsy();
      expect(fixture.nativeElement.querySelector('[data-testid="override-branch-btn"]')).toBeFalsy();

      const pauseBtn = fixture.nativeElement.querySelector('[data-testid="pause-dish-P-01"]') as HTMLButtonElement;
      const reactivateBtn = fixture.nativeElement.querySelector('[data-testid="reactivate-dish-P-02"]') as HTMLButtonElement;
      expect(pauseBtn?.textContent).toContain('Deshabilitar');
      expect(reactivateBtn?.textContent).toContain('Habilitar');

      const availBadge = fixture.nativeElement.querySelector('app-badge[data-testid="dish-available-badge"]');
      const disabledBadge = fixture.nativeElement.querySelector('app-badge[data-testid="dish-paused-badge"]');
      expect(availBadge).toBeTruthy();
      expect(disabledBadge?.textContent).toContain('Deshabilitado');

      const paginationEl = fixture.nativeElement.querySelector('[data-testid="dishes-pagination"]');
      expect(paginationEl).toBeTruthy();
      expect(fixture.nativeElement.querySelectorAll('[data-testid="edit-dish-btn"]').length).toBe(10);

      component.dishesPage.set(1);
      fixture.detectChanges();
      expect(fixture.nativeElement.querySelectorAll('[data-testid="edit-dish-btn"]').length).toBe(3);
    });

    it('soporta sortOrder (default 0) en combos y botón sugerido + Crear categoría "Combos" cuando falta en catálogo', () => {
      component.setTab('combos');
      component.openCreateComboModal();
      fixture.detectChanges();

      expect(component.comboForm.sortOrder).toBe(0);
      const comboSortInput = fixture.nativeElement.querySelector('[data-testid="combo-sort-order-input"]') as HTMLInputElement;
      expect(comboSortInput).toBeTruthy();
      expect(Number(comboSortInput.value)).toBe(0);

      const quickBtn = fixture.nativeElement.querySelector('[data-testid="quick-create-combo-category-btn"]') as HTMLButtonElement;
      expect(quickBtn).toBeTruthy();

      catalogServiceSpy.createCategory.mockReturnValueOnce(
        of({ id: 'cat-combos', name: 'Combos', codePrefix: 'COM', icon: '🎁', sortOrder: 3 })
      );
      quickBtn.click();
      fixture.detectChanges();

      expect(catalogServiceSpy.createCategory).toHaveBeenCalledWith(
        expect.objectContaining({ name: 'Combos', codePrefix: 'COM' })
      );
      expect(component.comboForm.categoryId).toBe('cat-combos');
      expect(fixture.nativeElement.querySelector('[data-testid="quick-create-combo-category-btn"]')).toBeFalsy();
    });
  });
});
