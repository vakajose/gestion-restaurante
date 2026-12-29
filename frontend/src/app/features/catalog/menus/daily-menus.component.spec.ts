import { ComponentFixture, TestBed } from '@angular/core/testing';
import { signal, WritableSignal } from '@angular/core';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { DailyMenusComponent } from './daily-menus.component';
import { CatalogService } from '../../../core/services/catalog.service';
import { AuthService } from '../../../core/services/auth.service';
import { BranchContextService } from '../../../core/services/branch-context.service';
import { NotificationService } from '../../../core/services/notification.service';
import { VerticalProfileService } from '../../../core/services/vertical-profile.service';
import { CategoryDto, ComboDto, DailyMenuDto, DishPriceDto } from '../../../core/models/catalog.models';

describe('DailyMenusComponent', () => {
  let component: DailyMenusComponent;
  let fixture: ComponentFixture<DailyMenusComponent>;

  const mockCategories: CategoryDto[] = [
    { id: 'cat-0', name: 'General', codePrefix: 'GEN', icon: '🍽️', sortOrder: 0 },
    { id: 'cat-1', name: 'Platos Fuertes', codePrefix: 'PLA', icon: '🍲', sortOrder: 1 },
  ];

  const mockMenus: DailyMenuDto[] = [
    {
      id: 'menu-1',
      tenantId: 'tenant-1',
      branchId: 'branch-1',
      name: 'Menú Ejecutivo Lunes',
      description: 'Sopas y segundos',
      dayOfWeek: 'LUNES',
      defaultDayOfWeek: 'MONDAY',
      defaultDaysOfWeek: ['MONDAY'],
      priceMode: 'INDIVIDUAL_ITEMS',
      packagePrice: null,
      isActive: true,
      isTemplate: true,
      items: [
        {
          id: 'item-1',
          dishId: 'dish-1',
          dishName: 'Sopa de Verduras',
          dishCode: 'SOP-01',
          courseType: null,
          suggestedQuota: 30,
          overridePrice: null,
          isMandatoryInPackage: false,
          sortOrder: 1,
          allowIndividualSale: true,
          isUnlimited: false,
        },
        {
          id: 'item-2',
          dishId: 'dish-2',
          dishName: 'Milanesa con Papas',
          dishCode: 'MIL-01',
          courseType: null,
          suggestedQuota: 25,
          overridePrice: null,
          isMandatoryInPackage: false,
          sortOrder: 2,
          allowIndividualSale: true,
          isUnlimited: false,
        },
      ],
      comboIds: [],
    },
    {
      id: 'menu-2',
      tenantId: 'tenant-1',
      branchId: 'branch-1',
      name: 'Menú Especial Fin de Semana',
      description: 'Platos premium',
      dayOfWeek: 'DOMINGO',
      priceMode: 'INDIVIDUAL_ITEMS',
      packagePrice: null,
      isActive: true,
      isTemplate: true,
      items: [],
      comboIds: [],
    },
  ];

  const mockDishes: DishPriceDto[] = [
    {
      dishId: 'dish-1',
      code: 'SOP-01',
      name: 'Sopa de Verduras',
      categoryId: 'cat-0',
      categoryName: 'General',
      basePrice: 15.0,
      effectivePrice: 15.0,
      hasOverride: false,
      isAvailable: true,
    },
    {
      dishId: 'dish-2',
      code: 'MIL-01',
      name: 'Milanesa con Papas',
      categoryId: 'cat-1',
      categoryName: 'Platos Fuertes',
      basePrice: 25.0,
      effectivePrice: 25.0,
      hasOverride: false,
      isAvailable: true,
    },
  ];

  const mockCombos: ComboDto[] = [
    {
      id: 'combo-1',
      categoryId: 'cat-1',
      code: 'ALM-01',
      name: 'Almuerzo Completo',
      basePrice: 25,
      isActive: true,
      items: [],
    },
  ];

  let catalogServiceSpy: {
    getDailyMenus: ReturnType<typeof vi.fn>;
    getCategories: ReturnType<typeof vi.fn>;
    getDishes: ReturnType<typeof vi.fn>;
    getCombos: ReturnType<typeof vi.fn>;
    createDailyMenu: ReturnType<typeof vi.fn>;
    updateDailyMenu: ReturnType<typeof vi.fn>;
    deleteDailyMenu: ReturnType<typeof vi.fn>;
    cloneDailyMenu: ReturnType<typeof vi.fn>;
    duplicateDailyMenu: ReturnType<typeof vi.fn>;
    getLifecycleImpact: ReturnType<typeof vi.fn>;
    updateEntityStatus: ReturnType<typeof vi.fn>;
  };

  let authServiceSpy: {
    currentUser: WritableSignal<{ id: string; username: string; branchId: string; role: string; permissions?: string[] } | null>;
    hasPermission: (perm: string) => boolean;
  };

  beforeEach(async () => {
    catalogServiceSpy = {
      getDailyMenus: vi.fn().mockReturnValue(of(mockMenus)),
      getCategories: vi.fn().mockReturnValue(of(mockCategories)),
      getDishes: vi.fn().mockReturnValue(of(mockDishes)),
      getCombos: vi.fn().mockReturnValue(of(mockCombos)),
      createDailyMenu: vi.fn(),
      updateDailyMenu: vi.fn(),
      deleteDailyMenu: vi.fn(),
      cloneDailyMenu: vi.fn(),
      duplicateDailyMenu: vi.fn(),
      getLifecycleImpact: vi.fn().mockReturnValue(
        of({
          entityType: 'DAILY_MENU',
          entityId: 'menu-2',
          entityName: 'Menú Especial Fin de Semana',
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
      updateEntityStatus: vi.fn().mockReturnValue(of({ ...mockMenus[1], isActive: false })),
    };

    const currentUserSignal = signal<{ id: string; username: string; branchId: string; role: string; permissions?: string[] } | null>({
      id: 'user-1',
      username: 'admin',
      branchId: 'branch-1',
      role: 'ADMIN_TENANT',
    });
    authServiceSpy = {
      currentUser: currentUserSignal,
      hasPermission: (perm: string) => {
        const u = currentUserSignal();
        if (!u) return true;
        if (u.role === 'ADMIN_TENANT' || u.role === 'SUPERADMIN') return true;
        return u.permissions?.includes(perm) ?? false;
      },
    };

    await TestBed.configureTestingModule({
      imports: [DailyMenusComponent],
      providers: [
        provideRouter([]),
        { provide: CatalogService, useValue: catalogServiceSpy },
        { provide: AuthService, useValue: authServiceSpy },
        {
          provide: BranchContextService,
          useValue: {
            activeBranchId: vi.fn().mockReturnValue('branch-1'),
            branches: vi.fn().mockReturnValue([]),
          },
        },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(DailyMenusComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('debe crearse e inicializar menús, categorías, combos y enlace hacia Finanzas Jornadas (TASK-811)', () => {
    expect(component).toBeTruthy();
    expect(component.menus().length).toBe(2);
    expect(catalogServiceSpy.getDailyMenus).toHaveBeenCalledWith('branch-1', false);
    expect(catalogServiceSpy.getCategories).toHaveBeenCalled();
    expect(catalogServiceSpy.getDishes).toHaveBeenCalledWith('branch-1');
    expect(catalogServiceSpy.getCombos).toHaveBeenCalledWith('branch-1');
    expect(fixture.nativeElement.querySelector('[data-testid="goto-finance-sessions-link"]')).toBeTruthy();
    expect(fixture.nativeElement.querySelector('[data-testid="btn-configure-session"]')).toBeFalsy();
  });

  it('debe filtrar plantillas por término de búsqueda y día', () => {
    component.searchQuery.set('Ejecutivo');
    expect(component.filteredMenus().length).toBe(1);

    component.searchQuery.set('');
    component.selectedDayFilter.set('DOMINGO');
    expect(component.filteredMenus().length).toBe(1);
    expect(component.filteredMenus()[0].id).toBe('menu-2');
  });

  it('debe filtrar platos por categoría real y agregar platos o combos al menú sin modalidad paquete ni venta suelta', () => {
    component.openCreateModal();
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('[data-testid="select-menu-pricemode"]')).toBeFalsy();
    expect(fixture.nativeElement.querySelector('[data-testid="select-item-course"]')).toBeFalsy();

    component.onDishCategoryFilterChange('cat-1');
    expect(component.filteredDishesForSelect().map((d) => d.dishId)).toEqual(['dish-2']);
    expect(component.selectedDishId()).toBe('dish-2');

    component.formName.set('Menú Miércoles');
    component.formDayOfWeek.set('MIERCOLES');
    component.selectedSuggestedQuota.set(20);
    component.selectedIsUnlimited.set(true);
    component.addItemToForm();
    component.selectedComboToAddId.set('combo-1');
    component.addComboToForm();

    const createdMock: DailyMenuDto = {
      id: 'menu-new',
      name: 'Menú Miércoles',
      dayOfWeek: 'MIERCOLES',
      priceMode: 'INDIVIDUAL_ITEMS',
      packagePrice: null,
      isActive: true,
      isTemplate: true,
      items: [],
      comboIds: ['combo-1'],
    };
    catalogServiceSpy.createDailyMenu.mockReturnValue(of(createdMock));

    component.saveMenu();

    expect(catalogServiceSpy.createDailyMenu).toHaveBeenCalledWith(
      expect.objectContaining({
        name: 'Menú Miércoles',
        priceMode: 'INDIVIDUAL_ITEMS',
        packagePrice: null,
        comboIds: ['combo-1'],
        items: expect.arrayContaining([
          expect.objectContaining({
            dishId: 'dish-2',
            allowIndividualSale: true,
            isUnlimited: true,
          }),
        ]),
      })
    );
    expect(component.showCreateModal()).toBe(false);
  });

  it('debe asignar múltiples días predeterminados, detectar días ocupados y reasignarlos al guardar', () => {
    component.openCreateModal();
    fixture.detectChanges();

    // Lunes ya está ocupado por menu-1
    expect(component.getOccupiedOwnerName('MONDAY')).toBe('Menú Ejecutivo Lunes');

    component.formName.set('Menú Ejecutivo Extendido');
    component.toggleDefaultDayChip('MONDAY');
    component.toggleDefaultDayChip('FRIDAY');
    fixture.detectChanges();

    expect(component.conflictingDefaultDayReassignments()).toEqual([
      { dayLabel: 'Lun', menuName: 'Menú Ejecutivo Lunes' },
    ]);
    const warning = fixture.nativeElement.querySelector('[data-testid="default-day-conflict-warning"]');
    expect(warning?.textContent).toContain('Menú Ejecutivo Lunes');

    component.selectedDishId.set('dish-1');
    component.addItemToForm();
    catalogServiceSpy.createDailyMenu.mockReturnValue(
      of({
        ...mockMenus[0],
        id: 'menu-multi',
        name: 'Menú Ejecutivo Extendido',
        defaultDayOfWeek: 'MONDAY',
        defaultDaysOfWeek: ['MONDAY', 'FRIDAY'],
      })
    );
    component.saveMenu();

    expect(catalogServiceSpy.createDailyMenu).toHaveBeenCalledWith(
      expect.objectContaining({
        defaultDayOfWeek: 'MONDAY',
        defaultDaysOfWeek: ['MONDAY', 'FRIDAY'],
        replaceDefaultDayConflicts: true,
      })
    );
  });

  it('debe editar, clonar y eliminar una plantilla de menú existente', () => {
    component.openEditModal(mockMenus[0]);
    expect(component.editingMenuId()).toBe('menu-1');
    expect(component.formDefaultDaysOfWeek()).toEqual(['MONDAY']);
    component.formName.set('Menú Lunes Actualizado');
    catalogServiceSpy.updateDailyMenu.mockReturnValue(of({ ...mockMenus[0], name: 'Menú Lunes Actualizado' }));
    component.saveMenu();
    expect(catalogServiceSpy.updateDailyMenu).toHaveBeenCalledWith(
      'menu-1',
      expect.objectContaining({ name: 'Menú Lunes Actualizado' })
    );

    component.openCloneModal(mockMenus[0]);
    catalogServiceSpy.cloneDailyMenu.mockReturnValue(
      of({ ...mockMenus[0], id: 'menu-clone', name: 'Menú Lunes (Copia)' })
    );
    component.confirmCloneMenu();
    expect(catalogServiceSpy.cloneDailyMenu).toHaveBeenCalled();

    component.requestDeleteMenu(mockMenus[1]);
    catalogServiceSpy.deleteDailyMenu.mockReturnValue(of(void 0));
    component.confirmDeleteMenu();
    expect(catalogServiceSpy.deleteDailyMenu).toHaveBeenCalledWith('menu-2');
  });

  it('debe manejar errores del servidor al crear plantilla', () => {
    component.openCreateModal();
    component.formName.set('Menú Falla');
    component.selectedDishId.set('dish-1');
    component.addItemToForm();

    catalogServiceSpy.createDailyMenu.mockReturnValue(
      throwError(() => ({ error: { detail: 'Error de prueba en base de datos' } }))
    );

    component.saveMenu();

    expect(component.isSaving()).toBe(false);
    expect(component.errorMessage()).toBe('Error de prueba en base de datos');
  });

  it('debe soportar precio específico por menú (overridePrice) y duplicación directa (TASK-710)', () => {
    const notificationService = TestBed.inject(NotificationService);
    const successSpy = vi.spyOn(notificationService, 'success');

    component.openCreateModal();
    component.formName.set('Menú Viernes Especial');
    component.toggleDefaultDayChip('FRIDAY');
    component.selectedDishId.set('dish-1');
    component.selectedOverridePrice.set(19.5);
    component.selectedIsUnlimited.set(false);
    component.selectedSuggestedQuota.set(15);
    component.addItemToForm();

    component.updateFormItemOverridePrice(0, 21.0);
    expect(component.formItems()[0].overridePrice).toBe(21.0);

    catalogServiceSpy.createDailyMenu.mockReturnValue(
      of({
        ...mockMenus[0],
        id: 'menu-fri',
        name: 'Menú Viernes Especial',
        defaultDayOfWeek: 'FRIDAY',
        defaultDaysOfWeek: ['FRIDAY'],
      })
    );
    component.saveMenu();

    expect(catalogServiceSpy.createDailyMenu).toHaveBeenCalledWith(
      expect.objectContaining({
        name: 'Menú Viernes Especial',
        defaultDayOfWeek: 'FRIDAY',
        defaultDaysOfWeek: ['FRIDAY'],
        items: expect.arrayContaining([
          expect.objectContaining({
            dishId: 'dish-1',
            overridePrice: 21.0,
            suggestedQuota: 15,
            isUnlimited: false,
          }),
        ]),
      })
    );
    expect(successSpy).toHaveBeenCalled();

    catalogServiceSpy.duplicateDailyMenu.mockReturnValue(
      of({ ...mockMenus[0], id: 'menu-dup', name: 'Menú Ejecutivo Lunes (Copia)' })
    );
    component.duplicateMenu(mockMenus[0]);
    expect(catalogServiceSpy.duplicateDailyMenu).toHaveBeenCalledWith('menu-1', {
      targetBranchId: 'branch-1',
    });
  });

  it('debe omitir header duplicado en modo embedded y proteger menús del sistema isFullCatalog', () => {
    expect(fixture.nativeElement.querySelector('h1')?.textContent).toContain('Menús');

    fixture.componentRef.setInput('embedded', true);
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('h1')).toBeFalsy();

    const errorSpy = vi.spyOn(TestBed.inject(NotificationService), 'error');
    const systemMenu: DailyMenuDto = {
      ...mockMenus[0],
      id: 'sys-full',
      name: 'Catálogo Completo',
      isFullCatalog: true,
    };
    component.requestDeleteMenu(systemMenu);
    expect(component.menuPendingDelete()).toBeNull();
    expect(errorSpy).toHaveBeenCalled();
  });

  it('debe soportar reglas por lote (INCLUDE) y modo EXCLUDE declarativo sin precios especiales (TASK-916)', () => {
    const verticalService = TestBed.inject(VerticalProfileService);
    verticalService.profile.set({
      ...verticalService.profile(),
      code: 'GYM',
      displayName: 'Gimnasio y Fitness',
    });
    fixture.detectChanges();
    expect(component.entityPlural()).toBe('Listas de Venta');

    component.openCreateModal();
    fixture.detectChanges();
    component.formName.set('Solo Membresías y Tienda');
    component.toggleRule('CATEGORY', 'cat-1');
    component.toggleRule('ITEM_TYPE', 'SERVICE');
    expect(component.liveResolvedPreviewCount()).toBe(1);

    catalogServiceSpy.createDailyMenu.mockReturnValue(
      of({
        ...mockMenus[0],
        id: 'list-acl',
        name: 'Solo Membresías y Tienda',
        selectionMode: 'INCLUDE',
        rules: [
          { ruleType: 'CATEGORY', targetValue: 'cat-1' },
          { ruleType: 'ITEM_TYPE', targetValue: 'SERVICE' },
        ],
        resolvedItemCount: 1,
      })
    );
    component.saveMenu();
    expect(catalogServiceSpy.createDailyMenu).toHaveBeenCalledWith(
      expect.objectContaining({
        selectionMode: 'INCLUDE',
        rules: [
          { ruleType: 'CATEGORY', targetValue: 'cat-1' },
          { ruleType: 'ITEM_TYPE', targetValue: 'SERVICE' },
        ],
      })
    );

    // Probar modo EXCLUDE
    component.openCreateModal();
    fixture.detectChanges();
    component.formName.set('Catálogo General sin Categoría 1');
    component.setSelectionMode('EXCLUDE');
    component.toggleRule('CATEGORY', 'cat-1');
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('[data-testid="input-item-override-price"]')).toBeFalsy();
    expect(component.liveResolvedPreviewCount()).toBe(1); // dish-1 de cat-0 permanece activo

    catalogServiceSpy.createDailyMenu.mockReturnValue(
      of({
        ...mockMenus[0],
        id: 'list-exclude',
        name: 'Catálogo General sin Categoría 1',
        selectionMode: 'EXCLUDE',
        rules: [{ ruleType: 'CATEGORY', targetValue: 'cat-1' }],
        resolvedItemCount: 1,
      })
    );
    component.saveMenu();
    expect(catalogServiceSpy.createDailyMenu).toHaveBeenCalledWith(
      expect.objectContaining({
        selectionMode: 'EXCLUDE',
        rules: [{ ruleType: 'CATEGORY', targetValue: 'cat-1' }],
      })
    );
  });

  it('evalúa impacto previo antes de pausar o archivar una lista/menú (TASK-1028)', () => {
    component.openMenuLifecycleAction(mockMenus[1], 'DISABLE');
    expect(catalogServiceSpy.getLifecycleImpact).toHaveBeenCalledWith('DAILY_MENU', 'menu-2', 'DISABLE');
    expect(component.showLifecycleModal()).toBe(true);

    component.onLifecycleConfirm({ resolution: 'KEEP_DEPENDENTS' });
    expect(catalogServiceSpy.updateEntityStatus).toHaveBeenCalledWith('DAILY_MENU', 'menu-2', {
      isActive: false,
      execution: { resolution: 'KEEP_DEPENDENTS' },
    });
    expect(component.showLifecycleModal()).toBe(false);

    catalogServiceSpy.deleteDailyMenu.mockReturnValue(of(void 0));
    component.requestDeleteMenu(mockMenus[1]);
    expect(catalogServiceSpy.getLifecycleImpact).toHaveBeenCalledWith('DAILY_MENU', 'menu-2', 'DELETE');
    component.onLifecycleConfirm({ resolution: 'KEEP_DEPENDENTS' });
    expect(catalogServiceSpy.deleteDailyMenu).toHaveBeenCalledWith('menu-2', {
      resolution: 'KEEP_DEPENDENTS',
    });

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
    expect(fixture.nativeElement.querySelector('[data-testid="btn-delete-menu-menu-2"]')).toBeFalsy();

    authService.currentUser.set({
      id: 'u-mgr-del',
      tenantId: 'tenant-1',
      branchId: 'branch-1',
      username: 'gerente_del',
      role: 'BRANCH_MANAGER',
      permissions: ['catalog:read', 'catalog:write', 'catalog:delete'],
    } as never);
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('[data-testid="btn-delete-menu-menu-2"]')).toBeTruthy();
  });

  it('usa <app-drawer> relativo con stepper de 2 pasos, elimina el selector redundante y sincroniza dayOfWeek desde defaultDaysOfWeek (TASK-1054)', () => {
    component.openCreateModal();
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('app-drawer[data-testid="daily-menu-drawer"]')).toBeTruthy();
    expect(fixture.nativeElement.querySelector('[data-testid="menu-step-1"]')).toBeTruthy();
    expect(fixture.nativeElement.querySelector('[data-testid="menu-step-2"]')).toBeTruthy();
    expect(fixture.nativeElement.querySelector('[data-testid="multi-day-selector"]')).toBeFalsy();
    expect(fixture.nativeElement.querySelector('[data-testid="default-days-chips"]')).toBeTruthy();

    component.formName.set('Lista Lunes-Viernes');
    component.toggleDefaultDayChip('MONDAY');
    component.toggleDefaultDayChip('FRIDAY');
    component.selectedDishId.set('dish-1');
    component.addItemToForm();
    catalogServiceSpy.createDailyMenu.mockReturnValue(
      of({
        ...mockMenus[0],
        id: 'menu-sync',
        name: 'Lista Lunes-Viernes',
        dayOfWeek: 'LUNES,VIERNES',
        defaultDayOfWeek: 'MONDAY',
        defaultDaysOfWeek: ['MONDAY', 'FRIDAY'],
      })
    );
    component.saveMenu();

    expect(catalogServiceSpy.createDailyMenu).toHaveBeenCalledWith(
      expect.objectContaining({
        dayOfWeek: 'LUNES,VIERNES',
        defaultDayOfWeek: 'MONDAY',
        defaultDaysOfWeek: ['MONDAY', 'FRIDAY'],
      })
    );
  });
});
