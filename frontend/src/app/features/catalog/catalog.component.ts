import { Component, OnInit, inject, signal, computed, effect } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { CatalogService } from '../../core/services/catalog.service';
import { AuthService } from '../../core/services/auth.service';
import { BranchContextService } from '../../core/services/branch-context.service';
import { ConfigurationService } from '../../core/services/configuration.service';
import { InventoryService } from '../../core/services/inventory.service';
import { NotificationService } from '../../core/services/notification.service';
import { NavigationRegistryService } from '../../core/services/navigation-registry.service';
import { VerticalProfileService } from '../../core/services/vertical-profile.service';
import { resolveMediaUrl } from '../../core/config/runtime-env';
import { resolveCategoryEmoji } from '../../shared/utils/category-icon.utils';
import {
  BadgeComponent,
  ButtonComponent,
  DrawerComponent,
  EmojiPickerComponent,
  IconComponent,
  ImageCropperModalComponent,
  LifecycleImpactModalComponent,
  PageWrapperComponent,
  SearchableSelectComponent,
  SearchableSelectOption,
  SellableFilterArchetype,
  SellableFilterComponent,
  StepSectionComponent,
  TablePaginationComponent,
} from '../../shared/components/ui';
import {
  LifecycleAction,
  LifecycleEntityType,
  LifecycleExecutionRequest,
  LifecycleImpactDto,
} from '../../core/models/lifecycle.models';
import { InventoryItemDto } from '../../core/models/inventory.models';
import { DailyMenusComponent } from './menus/daily-menus.component';
import {
  BranchOverrideRequest,
  CatalogItemType,
  CategoryDto,
  CloneDishRequest,
  ComboDto,
  ComboItemDto,
  ComboSelectionSource,
  CourseType,
  CreateCategoryRequest,
  CreateComboItemRequest,
  CreateComboRequest,
  CreateDishRequest,
  CreateIngredientRequest,
  CreateModifierGroupRequest,
  CreateModifierRequest,
  DishPriceDto,
  DishRecipeDto,
  DishRecipeItemRequest,
  IngredientDto,
  InventoryStrategy,
  ModifierGroupDto,
  UnitOfMeasure,
} from '../../core/models/catalog.models';
import { PricingRulesPanelComponent } from './pricing-rules/pricing-rules-panel.component';

export type CatalogTab = 'dishes' | 'menus' | 'categories' | 'combos' | 'modifiers' | 'ingredients' | 'rules';

@Component({
  selector: 'app-catalog',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    RouterLink,
    ImageCropperModalComponent,
    EmojiPickerComponent,
    DailyMenusComponent,
    BadgeComponent,
    ButtonComponent,
    DrawerComponent,
    IconComponent,
    LifecycleImpactModalComponent,
    PageWrapperComponent,
    PricingRulesPanelComponent,
    SearchableSelectComponent,
    SellableFilterComponent,
    StepSectionComponent,
    TablePaginationComponent,
  ],
  templateUrl: './catalog.component.html',
})
export class CatalogComponent implements OnInit {
  private readonly catalogService = inject(CatalogService);
  private readonly inventoryService = inject(InventoryService, { optional: true });
  private readonly notificationService = inject(NotificationService);
  private readonly configurationService = inject(ConfigurationService, { optional: true });
  private readonly route = inject(ActivatedRoute, { optional: true });
  readonly authService = inject(AuthService);
  readonly branchContextService = inject(BranchContextService);
  readonly verticalProfileService = inject(VerticalProfileService, { optional: true });
  private readonly navigationRegistry = inject(NavigationRegistryService, { optional: true });
  readonly resolveMediaUrl = resolveMediaUrl;
  readonly canDeleteCatalog = computed<boolean>(() => {
    const user = this.authService.currentUser();
    if (!user) {
      return true;
    }
    return typeof this.authService.hasPermission === 'function'
      ? this.authService.hasPermission('catalog:delete')
      : true;
  });

  private readonly defaultCatalogTabs: { tabKey: CatalogTab; label: string }[] = [
    { tabKey: 'dishes', label: 'Productos / Servicios' },
    { tabKey: 'menus', label: 'Listas de Venta' },
    { tabKey: 'categories', label: 'Categorías' },
    { tabKey: 'combos', label: 'Combos' },
    { tabKey: 'modifiers', label: 'Complementos' },
    { tabKey: 'ingredients', label: 'Materias Primas' },
    { tabKey: 'rules', label: 'Reglas' },
  ];

  readonly visibleTabs = computed<{ tabKey: CatalogTab; label: string }[]>(() => {
    const reg = this.navigationRegistry;
    if (reg && typeof reg.getModuleTabs === 'function') {
      const dynamicTabs = reg
        .getModuleTabs('/catalog')
        .filter((t): t is { tabKey: CatalogTab; label: string; testId: string; programCode?: string } =>
          this.isValidCatalogTab(t.tabKey)
        )
        .map((t) => ({ tabKey: t.tabKey, label: t.label }));
      if (dynamicTabs.length > 0) {
        return dynamicTabs;
      }
    }
    return this.defaultCatalogTabs;
  });

  readonly hasRecipesProgram = computed<boolean>(() => {
    const svc = this.verticalProfileService;
    if (!svc) return true;
    if (typeof svc.hasProgram === 'function') {
      return svc.hasProgram('CATALOG_RECIPES');
    }
    return svc.profile?.().capabilities?.hasRecipes ?? true;
  });

  readonly hasInventoryAccess = computed<boolean>(() => {
    const svc = this.verticalProfileService;
    const profileLoaded = !!svc?.profile?.()?.effectiveProgramCodes;
    const hasProgram = svc && typeof svc.hasProgram === 'function'
      ? svc.hasProgram('INVENTORY_STOCK') || svc.hasProgram('INVENTORY_KARDEX')
      : true;
    if (profileLoaded && !hasProgram) {
      return false;
    }
    const user = this.authService.currentUser();
    if (!user) return true;
    if (['ADMIN_TENANT', 'BRANCH_MANAGER', 'SUPERADMIN'].includes(user.role || '')) {
      return hasProgram;
    }
    return hasProgram && (
      typeof this.authService.hasPrivilege === 'function'
        ? this.authService.hasPrivilege(['inventory:read', 'inventory:write'])
        : true
    );
  });

  // Puente Materia Prima -> Inventario (TASK-712 / TASK-915)
  readonly autoSyncFromCatalogDefault = signal<boolean>(true);
  readonly linkingIngredientId = signal<string | null>(null);
  readonly inventoryItems = signal<InventoryItemDto[]>([]);
  readonly showModifiersHelp = signal<boolean>(false);

  // Contexto multi-sucursal (TASK-632)
  readonly branches = this.branchContextService.branches;
  readonly activeBranchId = computed(
    () => this.branchContextService.activeBranchId() || this.authService.currentUser()?.branchId || null
  );
  readonly activeBranchName = computed(
    () => this.branchContextService.activeBranch()?.name || 'Sucursal Activa'
  );
  readonly isMultiBranchUser = computed(() => this.branches().length >= 2);
  private lastLoadedBranchId: string | null | undefined = undefined;

  // Pestaña activa
  readonly activeTab = signal<CatalogTab>('dishes');

  // Estados de datos
  readonly dishes = signal<DishPriceDto[]>([]);
  readonly combos = signal<ComboDto[]>([]);
  readonly modifierGroups = signal<ModifierGroupDto[]>([]);
  readonly categories = signal<CategoryDto[]>([]);
  readonly ingredients = signal<IngredientDto[]>([]);

  // Filtros y búsqueda
  readonly searchDishQuery = signal<string>('');
  readonly selectedCategoryFilter = signal<string>('');
  readonly selectedArchetypeFilter = signal<SellableFilterArchetype>('ALL');
  readonly selectedStatusFilter = signal<'ALL' | 'ACTIVE' | 'PAUSED'>('ALL');
  readonly selectedDishIds = signal<Set<string>>(new Set());
  readonly dishesPage = signal<number>(0);
  readonly dishesPageSize = signal<number>(10);
  readonly activeDishes = computed(() => this.dishes().filter((d) => d.isActive !== false));
  readonly dishDrawerStep = signal<1 | 2 | 3>(1);
  readonly searchComboQuery = signal<string>('');
  readonly searchModifierQuery = signal<string>('');
  readonly searchIngredientQuery = signal<string>('');

  // Estados de carga y feedback
  readonly isLoading = signal<boolean>(false);
  readonly isActionLoading = signal<boolean>(false);
  readonly successMessage = signal<string | null>(null);
  readonly errorMessage = signal<string | null>(null);
  readonly formErrorMessage = signal<string | null>(null);

  // Estados para modales y panel embebido de Combos
  readonly showCreateDishModal = signal<boolean>(false);
  readonly isComboEditorOpen = signal<boolean>(false);
  readonly showModifierGroupModal = signal<boolean>(false);
  readonly showRecipeModal = signal<boolean>(false);
  readonly showOverrideModal = signal<boolean>(false);
  readonly showCloneModal = signal<boolean>(false);
  readonly showCreateIngredientModal = signal<boolean>(false);
  readonly showCreateCategoryModal = signal<boolean>(false);

  // Ciclo de vida y pre-flight de impacto (TASK-1028 / ADR-0039)
  readonly showLifecycleModal = signal<boolean>(false);
  readonly lifecycleImpact = signal<LifecycleImpactDto | null>(null);
  readonly isLoadingLifecycleImpact = signal<boolean>(false);
  readonly pendingLifecycleTarget = signal<{
    entityType: Exclude<LifecycleEntityType, 'INVENTORY_ITEM'>;
    entityId: string;
    entityName: string;
    action: LifecycleAction;
  } | null>(null);

  // Asistente SKU y auto-precio para Combos (PB-078 / TASK-808)
  readonly isComboCodeManuallyEdited = signal<boolean>(false);
  readonly isSuggestingComboCode = signal<boolean>(false);
  readonly comboPriceManuallySet = signal<boolean>(false);

  // Opciones para selectores buscables (<app-searchable-select>, TASK-809)
  readonly ingredientSelectOptions = computed<SearchableSelectOption[]>(() =>
    this.ingredients().map((ing) => ({
      value: ing.id,
      label: ing.name,
      code: null,
      sublabel: `Unidad: ${ing.unitOfMeasure} · Min: ${ing.minStockAlert}`,
    }))
  );

  readonly dishSelectOptions = computed<SearchableSelectOption[]>(() =>
    this.activeDishes().map((d) => ({
      value: d.dishId,
      label: d.name,
      code: d.code,
      sublabel: `${d.categoryName || 'Catálogo'} · Bs ${Number(d.effectivePrice ?? d.basePrice ?? 0).toFixed(2)}`,
    }))
  );

  // Complementos asignados al plato en modal Crear/Editar Plato
  readonly selectedDishModifierGroupIds = signal<string[]>([]);

  // Estados de Recorte Nativo WebP (ADR-0021 / PB-036 / TASK-506)
  readonly isCropperOpen = signal<boolean>(false);
  readonly selectedImageFileForCropper = signal<File | null>(null);
  readonly targetDishForCropper = signal<DishPriceDto | null>(null);
  readonly newDishImagePreview = signal<string | null>(null);
  readonly pendingNewDishImageBlob = signal<Blob | null>(null);

  // Estados de Asistente SKU y Prefijos de Categoría (ADR-0022 / PB-048 / TASK-507)
  readonly isCodeManuallyEdited = signal<boolean>(false);
  readonly isPrefixManuallyEdited = signal<boolean>(false);
  readonly isSuggestingCode = signal<boolean>(false);
  readonly prefixConflictError = signal<string | null>(null);

  // Datos contextuales de modales
  readonly selectedDish = signal<DishPriceDto | null>(null);
  readonly currentRecipe = signal<DishRecipeDto | null>(null);
  readonly editingRecipeItems = signal<{ ingredientId: string; quantity: number }[]>([]);
  readonly initialDishInventoryStrategy = signal<InventoryStrategy>('RECIPE_BOM_STRICT');
  readonly updatingStrategyDishId = signal<string | null>(null);

  readonly inventoryStrategyOptions: {
    value: InventoryStrategy;
    label: string;
    shortLabel: string;
    badgeClass: string;
    description: string;
  }[] = [
    {
      value: 'RECIPE_BOM_STRICT',
      label: 'Composición / Materias Primas (BOM)',
      shortLabel: 'BOM Mat. Prima',
      badgeClass: 'bg-lightprimary text-primary',
      description: 'Descuenta materias primas de inventario según la composición configurada.',
    },
    {
      value: 'DISH_AS_INVENTORY_UNIT',
      label: 'Producto por Unidad de Inventario',
      shortLabel: 'Unidad Stock',
      badgeClass: 'bg-lightwarning text-warning',
      description: 'Controla stock terminado directamente por unidad en Inventario.',
    },
    {
      value: 'COMMERCIAL_NO_INVENTORY',
      label: 'Solo Comercial (Sin Inventario)',
      shortLabel: 'Sin Inv.',
      badgeClass: 'bg-lightgray text-bodytext',
      description: 'Solo venta comercial; no valida ni descuenta existencias de inventario.',
    },
  ];

  // Formularios para creación de entidades
  newDishForm: CreateDishRequest = {
    code: '',
    name: '',
    categoryId: '',
    salePrice: 0,
    description: '',
    isActive: true,
    inventoryStrategy: 'DISH_AS_INVENTORY_UNIT',
    itemType: 'PHYSICAL_PRODUCT',
    syncToInventory: false,
    inventoryUnit: 'UNIT',
    initialStock: 0,
    minStock: 1,
    baseUnitCost: 0,
    sortOrder: 100,
  };

  newIngredientForm: CreateIngredientRequest = {
    name: '',
    unitOfMeasure: 'KG',
    minStockAlert: 1,
  };

  newCategoryForm: CreateCategoryRequest = {
    name: '',
    codePrefix: '',
    icon: '🍽️',
    sortOrder: 1,
  };

  overrideForm: { isAvailable: boolean; priceOverride: number | null } = {
    isAvailable: true,
    priceOverride: null,
  };

  cloneForm: {
    targetBranchId: string;
    newCode: string;
    newName: string;
    newSalePrice: number | null;
  } = {
    targetBranchId: '',
    newCode: '',
    newName: '',
    newSalePrice: null,
  };

  constructor() {
    effect(() => {
      const branchId = this.activeBranchId();
      if (this.lastLoadedBranchId !== undefined && branchId !== this.lastLoadedBranchId) {
        this.lastLoadedBranchId = branchId;
        this.refreshDishes();
        this.refreshCombos();
        this.loadInventoryAutoSyncParameter();
      }
    });
    effect(() => {
      const tabs = this.visibleTabs();
      if (tabs.length > 0 && !tabs.some((t) => t.tabKey === this.activeTab())) {
        this.activeTab.set(tabs[0].tabKey);
      }
    });
    effect(() => {
      this.searchDishQuery();
      this.selectedCategoryFilter();
      this.selectedArchetypeFilter();
      this.selectedStatusFilter();
      this.dishesPage.set(0);
    });
  }

  readonly hasComboCategory = computed<boolean>(() =>
    this.categories().some((c) => (c.name || '').toLowerCase().includes('combo'))
  );

  getTabEmoji(tabKey: CatalogTab): string {
    switch (tabKey) {
      case 'dishes':
        return '🍲';
      case 'menus':
        return '📋';
      case 'categories':
        return '🏷️';
      case 'combos':
        return '🍱';
      case 'modifiers':
        return '🧂';
      case 'ingredients':
        return '📦';
      case 'rules':
        return '⚡';
    }
  }

  getTabBadgeCount(tabKey: CatalogTab): number | null {
    switch (tabKey) {
      case 'dishes':
        return this.dishes().length;
      case 'categories':
        return this.categories().length;
      case 'combos':
        return this.combos().length;
      case 'modifiers':
        return this.modifierGroups().length;
      case 'ingredients':
        return this.ingredients().length;
      default:
        return null;
    }
  }

  getTabBadgeClass(tabKey: CatalogTab): string {
    switch (tabKey) {
      case 'categories':
        return 'bg-lightgray text-bodytext';
      case 'modifiers':
        return 'bg-lightwarning text-warning';
      case 'ingredients':
        return 'bg-lightsecondary text-secondary';
      default:
        return 'bg-lightprimary text-primary';
    }
  }

  newRecipeIngredientId = '';
  newRecipeQuantity = 1;

  readonly availableUnits: UnitOfMeasure[] = ['KG', 'GRAM', 'LITER', 'ML', 'UNIT'];

  readonly courseTypes: { value: CourseType; label: string }[] = [
    { value: 'STARTER', label: 'Entrada / Sopa' },
    { value: 'MAIN', label: 'Principal' },
    { value: 'DESSERT', label: 'Postre' },
    { value: 'BEVERAGE', label: 'Bebida' },
    { value: 'GENERAL', label: 'General' },
  ];

  readonly editingComboId = signal<string | null>(null);
  readonly comboPendingDelete = signal<ComboDto | null>(null);
  comboForm: {
    code: string;
    name: string;
    categoryId: string;
    branchId: string | null;
    description: string;
    basePrice: number;
    sortOrder: number;
    items: CreateComboItemRequest[];
    modifierGroupIds: string[];
  } = {
    code: '',
    name: '',
    categoryId: '',
    branchId: null,
    description: '',
    basePrice: 0,
    sortOrder: 0,
    items: [],
    modifierGroupIds: [],
  };

  readonly editingModifierGroupId = signal<string | null>(null);
  readonly modifierGroupPendingDelete = signal<ModifierGroupDto | null>(null);
  modifierGroupForm: {
    name: string;
    minSelectable: number;
    maxSelectable: number;
    isRequired: boolean;
    modifiers: CreateModifierRequest[];
  } = {
    name: '',
    minSelectable: 0,
    maxSelectable: 3,
    isRequired: false,
    modifiers: [],
  };

  readonly filteredCombos = computed(() => {
    const query = this.searchComboQuery().toLowerCase().trim();
    return this.combos().filter(
      (c) => !query || c.name.toLowerCase().includes(query) || c.code.toLowerCase().includes(query)
    );
  });

  readonly filteredModifierGroups = computed(() => {
    const query = this.searchModifierQuery().toLowerCase().trim();
    return this.modifierGroups().filter(
      (g) =>
        !query ||
        g.name.toLowerCase().includes(query) ||
        g.modifiers.some((m) => m.name.toLowerCase().includes(query))
    );
  });

  readonly availableRowStrategyOptions = computed(() => {
    if (this.hasRecipesProgram()) {
      return this.inventoryStrategyOptions;
    }
    return this.inventoryStrategyOptions.filter((opt) => opt.value !== 'RECIPE_BOM_STRICT');
  });

  // Vendibles filtrados computados reactivamente
  readonly filteredDishes = computed(() => {
    const query = this.searchDishQuery().toLowerCase().trim();
    const catFilter = this.selectedCategoryFilter();
    const archetypeFilter = this.selectedArchetypeFilter();
    const statusFilter = this.selectedStatusFilter();

    return this.dishes().filter((dish) => {
      const matchesQuery =
        !query ||
        dish.name.toLowerCase().includes(query) ||
        dish.code.toLowerCase().includes(query);
      const matchesCategory = !catFilter || dish.categoryId === catFilter;
      const matchesArchetype =
        archetypeFilter === 'ALL' || this.resolveDishArchetype(dish) === archetypeFilter;
      const isPaused = dish.isActive === false;
      const matchesStatus =
        statusFilter === 'ALL' ||
        (statusFilter === 'ACTIVE' && !isPaused) ||
        (statusFilter === 'PAUSED' && isPaused);
      return matchesQuery && matchesCategory && matchesArchetype && matchesStatus;
    });
  });

  readonly paginatedDishes = computed<DishPriceDto[]>(() => {
    const all = this.filteredDishes();
    const size = Math.max(1, this.dishesPageSize());
    const maxPage = Math.max(0, Math.ceil(all.length / size) - 1);
    const safePage = Math.min(this.dishesPage(), maxPage);
    const start = safePage * size;
    return all.slice(start, start + size);
  });

  dishStep1Summary(): string {
    const code = this.newDishForm.code || 'Sin código';
    const name = this.newDishForm.name || 'Sin nombre';
    const price = Number(this.newDishForm.salePrice || 0).toFixed(2);
    return `${code} · ${name} · Bs. ${price}`;
  }

  dishStep2Summary(): string {
    const arch = this.selectedSellableArchetype();
    if (arch === 'SERVICE') {
      return 'Servicio intangible (sin stock)';
    }
    if (arch === 'PHYSICAL_PREPARED') {
      return this.trackPreparedBom()
        ? `Elaborado BOM (${this.editingRecipeItems().length} insumos)`
        : 'Elaborado sin descuento Kardex';
    }
    return this.trackDirectUnitStock() ? 'Stock físico directo' : 'Comercial sin inventario';
  }

  dishStep3Summary(): string {
    const modCount = this.selectedDishModifierGroupIds().length;
    const hasImg = Boolean(this.newDishImagePreview());
    return `${modCount} grupo(s) extra · ${hasImg ? 'Con foto WebP' : 'Sin fotografía nueva'}`;
  }

  resolveDishArchetype(dish: DishPriceDto): 'PHYSICAL_DIRECT' | 'PHYSICAL_PREPARED' | 'SERVICE' {
    if (dish.itemType === 'SERVICE') {
      return 'SERVICE';
    }
    if (dish.inventoryStrategy === 'RECIPE_BOM_STRICT') {
      return 'PHYSICAL_PREPARED';
    }
    return 'PHYSICAL_DIRECT';
  }

  isDishSelected(dishId: string): boolean {
    return this.selectedDishIds().has(dishId);
  }

  toggleDishSelection(dishId: string): void {
    this.selectedDishIds.update((prev) => {
      const next = new Set(prev);
      if (next.has(dishId)) {
        next.delete(dishId);
      } else {
        next.add(dishId);
      }
      return next;
    });
  }

  selectAllVisibleDishes(): void {
    const next = new Set(this.selectedDishIds());
    for (const d of this.filteredDishes()) {
      next.add(d.dishId);
    }
    this.selectedDishIds.set(next);
  }

  clearDishSelection(): void {
    this.selectedDishIds.set(new Set());
  }

  // Materias primas filtradas reactivamente
  readonly filteredIngredients = computed(() => {
    const query = this.searchIngredientQuery().toLowerCase().trim();
    return this.ingredients().filter((ing) => {
      return (
        !query ||
        ing.name.toLowerCase().includes(query) ||
        ing.unitOfMeasure.toLowerCase().includes(query) ||
        (ing.inventoryCode || '').toLowerCase().includes(query)
      );
    });
  });

  ngOnInit(): void {
    const initialTab = this.route?.snapshot?.data?.['initialTab'] as CatalogTab | undefined;
    if (initialTab && this.isValidCatalogTab(initialTab)) {
      this.activeTab.set(initialTab);
    }
    this.route?.queryParamMap?.subscribe((params) => {
      const tab = params.get('tab') as CatalogTab | null;
      if (tab && this.isValidCatalogTab(tab)) {
        this.activeTab.set(tab);
      }
    });
    this.loadInitialData();
  }

  private isValidCatalogTab(tab: string): tab is CatalogTab {
    return ['dishes', 'menus', 'categories', 'combos', 'modifiers', 'ingredients', 'rules'].includes(tab);
  }

  setTab(tab: CatalogTab): void {
    this.activeTab.set(tab);
    this.closeAllDrawers();
    if (tab !== 'combos') {
      this.isComboEditorOpen.set(false);
      this.editingComboId.set(null);
    }
    this.clearAlerts();
  }

  private closeAllDrawers(): void {
    this.showCreateDishModal.set(false);
    this.showCreateCategoryModal.set(false);
    this.showModifierGroupModal.set(false);
    this.showCreateIngredientModal.set(false);
    this.showCloneModal.set(false);
  }

  loadInitialData(): void {
    this.isLoading.set(true);
    this.clearAlerts();

    // Cargar categorías e insumos para poblar selectores
    this.catalogService.getCategories().subscribe({
      next: (cats) => {
        this.categories.set(cats);
        if (cats.length > 0 && !this.newDishForm.categoryId) {
          this.newDishForm.categoryId = cats[0].id;
        }
      },
      error: (err) => this.showError('Error al cargar las categorías', err),
    });

    this.catalogService.getIngredients().subscribe({
      next: (ings) => this.ingredients.set(ings),
      error: (err) => this.showError('Error al cargar los ingredientes', err),
    });

    this.refreshDishes();
    this.refreshCombos();
    this.refreshModifierGroups();
    this.loadInventoryAutoSyncParameter();
    this.refreshInventoryItemsForSelectors();
  }

  refreshInventoryItemsForSelectors(): void {
    if (!this.hasInventoryAccess() || !this.inventoryService || typeof this.inventoryService.loadItems !== 'function') {
      this.inventoryItems.set([]);
      return;
    }
    const branchId = this.activeBranchId() || undefined;
    this.inventoryService.loadItems({ branchId, activeOnly: true }).subscribe({
      next: (items) => this.inventoryItems.set(items || []),
      error: () => this.inventoryItems.set([]),
    });
  }

  loadInventoryAutoSyncParameter(): void {
    const user = this.authService.currentUser();
    const canReadSettings =
      (typeof this.authService.hasPermission === 'function' &&
        this.authService.hasPermission('settings:read')) ||
      user?.role === 'ADMIN_TENANT' ||
      user?.role === 'BRANCH_MANAGER' ||
      user?.role === 'SUPERADMIN';

    if (!canReadSettings || !this.configurationService) {
      this.autoSyncFromCatalogDefault.set(true);
      return;
    }

    const branchId = this.activeBranchId();
    this.configurationService.loadParameters('BRANCH', 'INVENTORY', branchId).subscribe({
      next: (params) => {
        const param = (params || []).find((p) => p.key === 'inventory.auto_sync_from_catalog');
        if (param) {
          const rawVal = param.effectiveValue ?? param.defaultValue;
          this.autoSyncFromCatalogDefault.set(String(rawVal).toLowerCase() !== 'false');
        }
      },
      error: () => {
        // Fallback silencioso manteniendo el valor por defecto vigente
      },
    });
  }

  refreshCombos(): void {
    const branchId = this.activeBranchId() || undefined;
    this.catalogService.getCombos(branchId, true).subscribe({
      next: (list) => this.combos.set(list || []),
      error: () => this.combos.set([]),
    });
  }

  refreshModifierGroups(): void {
    this.catalogService.getModifierGroups().subscribe({
      next: (list) => this.modifierGroups.set(list || []),
      error: () => this.modifierGroups.set([]),
    });
  }

  refreshDishes(): void {
    this.isLoading.set(true);
    const branchId = this.activeBranchId() || undefined;
    this.lastLoadedBranchId = branchId ?? null;

    this.catalogService.getDishes(branchId, true).subscribe({
      next: (dishes) => {
        this.dishes.set(dishes);
        this.isLoading.set(false);
      },
      error: (err) => {
        this.showError('Error al consultar el catálogo', err);
        this.isLoading.set(false);
      },
    });
  }

  refreshIngredients(): void {
    this.catalogService.getIngredients().subscribe({
      next: (ings) => this.ingredients.set(ings),
      error: (err) => this.showError('Error al actualizar ingredientes', err),
    });
  }

  refreshCategories(): void {
    this.catalogService.getCategories().subscribe({
      next: (cats) => this.categories.set(cats),
      error: (err) => this.showError('Error al actualizar categorías', err),
    });
  }

  // ---------------------------------------------------------------------------
  // Modal Crear / Editar Plato & Recorte de Imágenes (ADR-0021 / PB-036)
  // ---------------------------------------------------------------------------
  readonly editingDishId = signal<string | null>(null);
  readonly selectedDishItemType = signal<CatalogItemType>('PHYSICAL_PRODUCT');
  readonly selectedSellableArchetype = signal<'PHYSICAL_DIRECT' | 'PHYSICAL_PREPARED' | 'SERVICE'>('PHYSICAL_DIRECT');
  readonly trackDirectUnitStock = signal<boolean>(true);
  readonly trackPreparedBom = signal<boolean>(true);
  readonly editingIngredientId = signal<string | null>(null);
  readonly ingredientPendingDelete = signal<IngredientDto | null>(null);
  readonly editingCategoryId = signal<string | null>(null);
  readonly categoryPendingDelete = signal<CategoryDto | null>(null);

  openCreateDishModal(): void {
    this.closeAllDrawers();
    this.clearAlerts();
    this.removeNewDishImage();
    this.editingDishId.set(null);
    this.dishDrawerStep.set(1);
    this.editingRecipeItems.set([]);
    this.currentRecipe.set(null);
    const initialCatId = this.categories()[0]?.id || '';
    const canRecipes = this.hasRecipesProgram();
    const defaultArchetype: 'PHYSICAL_DIRECT' | 'PHYSICAL_PREPARED' = canRecipes ? 'PHYSICAL_PREPARED' : 'PHYSICAL_DIRECT';
    const defaultStrategy: InventoryStrategy = canRecipes
      ? 'RECIPE_BOM_STRICT'
      : this.hasInventoryAccess()
        ? 'DISH_AS_INVENTORY_UNIT'
        : 'COMMERCIAL_NO_INVENTORY';
    this.newDishForm = {
      code: '',
      name: '',
      categoryId: initialCatId,
      branchId: this.activeBranchId(),
      salePrice: 0,
      description: '',
      isActive: true,
      inventoryStrategy: defaultStrategy,
      itemType: 'PHYSICAL_PRODUCT',
      syncToInventory: false,
      inventoryUnit: 'UNIT',
      initialStock: 0,
      minStock: 1,
      baseUnitCost: 0,
      sortOrder: 100,
    };
    this.selectedDishItemType.set('PHYSICAL_PRODUCT');
    this.selectedSellableArchetype.set(defaultArchetype);
    this.trackDirectUnitStock.set(defaultStrategy === 'DISH_AS_INVENTORY_UNIT');
    this.trackPreparedBom.set(defaultStrategy === 'RECIPE_BOM_STRICT');
    this.initialDishInventoryStrategy.set(defaultStrategy);
    this.isCodeManuallyEdited.set(false);
    this.selectedDishModifierGroupIds.set([]);
    this.showCreateDishModal.set(true);
    if (initialCatId) {
      this.suggestCodeForCategory(initialCatId);
    }
  }

  openEditDishModal(dish: DishPriceDto): void {
    this.closeAllDrawers();
    this.clearAlerts();
    this.removeNewDishImage();
    this.editingDishId.set(dish.dishId);
    this.dishDrawerStep.set(1);
    this.editingRecipeItems.set([]);
    const matchedCategory = this.categories().find((c) => c.name === dish.categoryName);
    const itemType: CatalogItemType = (dish.itemType as CatalogItemType) || 'PHYSICAL_PRODUCT';
    const currentStrategy: InventoryStrategy =
      itemType === 'SERVICE'
        ? 'COMMERCIAL_NO_INVENTORY'
        : (dish.inventoryStrategy as InventoryStrategy) || 'DISH_AS_INVENTORY_UNIT';
    const archetype = this.resolveDishArchetype({ ...dish, itemType, inventoryStrategy: currentStrategy });

    this.newDishForm = {
      code: dish.code || '',
      name: dish.name || '',
      categoryId: matchedCategory?.id || dish.categoryId || this.categories()[0]?.id || '',
      branchId: dish.branchId !== undefined ? dish.branchId : this.activeBranchId(),
      salePrice: dish.basePrice ?? 0,
      description: dish.description ?? '',
      isActive: dish.isAvailable ?? true,
      inventoryStrategy: currentStrategy,
      itemType,
      syncToInventory: false,
      inventoryUnit: 'UNIT',
      initialStock: 0,
      minStock: 1,
      baseUnitCost: 0,
      sortOrder: dish.sortOrder ?? 100,
    };
    this.selectedDishItemType.set(itemType);
    this.selectedSellableArchetype.set(archetype);
    this.trackDirectUnitStock.set(currentStrategy === 'DISH_AS_INVENTORY_UNIT');
    this.trackPreparedBom.set(currentStrategy === 'RECIPE_BOM_STRICT');
    this.initialDishInventoryStrategy.set(currentStrategy);
    this.isCodeManuallyEdited.set(true);
    this.selectedDishModifierGroupIds.set((dish.modifierGroups || []).map((g) => g.id));
    this.showCreateDishModal.set(true);

    this.catalogService.getModifierGroupsForDish(dish.dishId).subscribe({
      next: (groups) => {
        if (groups) {
          this.selectedDishModifierGroupIds.set(groups.map((g) => g.id));
        }
      },
      error: () => {
        // Fallback silencioso con modifierGroups del DTO actual
      },
    });

    if (currentStrategy === 'RECIPE_BOM_STRICT' && typeof this.catalogService.getDishRecipe === 'function') {
      this.catalogService.getDishRecipe(dish.dishId).subscribe({
        next: (recipe) => {
          this.currentRecipe.set(recipe);
          this.editingRecipeItems.set(
            (recipe?.items || []).map((it) => ({
              ingredientId: it.ingredientId,
              quantity: it.quantity,
            }))
          );
        },
        error: () => {
          this.editingRecipeItems.set([]);
        },
      });
    }
  }

  onDishItemTypeChange(itemType: CatalogItemType): void {
    this.onSellableArchetypeChange(itemType === 'SERVICE' ? 'SERVICE' : 'PHYSICAL_DIRECT');
  }

  onSellableArchetypeChange(archetype: 'PHYSICAL_DIRECT' | 'PHYSICAL_PREPARED' | 'SERVICE'): void {
    this.selectedSellableArchetype.set(archetype);
    if (archetype === 'SERVICE') {
      this.selectedDishItemType.set('SERVICE');
      this.newDishForm.itemType = 'SERVICE';
      this.newDishForm.inventoryStrategy = 'COMMERCIAL_NO_INVENTORY';
      this.newDishForm.syncToInventory = false;
      this.trackDirectUnitStock.set(false);
      this.trackPreparedBom.set(false);
      return;
    }

    this.selectedDishItemType.set('PHYSICAL_PRODUCT');
    this.newDishForm.itemType = 'PHYSICAL_PRODUCT';
    if (archetype === 'PHYSICAL_PREPARED') {
      this.trackPreparedBom.set(true);
      this.newDishForm.inventoryStrategy = 'RECIPE_BOM_STRICT';
      this.newDishForm.syncToInventory = false;
    } else {
      const canStock = this.hasInventoryAccess();
      this.trackDirectUnitStock.set(canStock);
      this.newDishForm.inventoryStrategy = canStock ? 'DISH_AS_INVENTORY_UNIT' : 'COMMERCIAL_NO_INVENTORY';
    }
  }

  onToggleDirectUnitStock(enabled: boolean): void {
    this.trackDirectUnitStock.set(enabled);
    if (this.selectedSellableArchetype() === 'PHYSICAL_DIRECT') {
      this.newDishForm.inventoryStrategy = enabled ? 'DISH_AS_INVENTORY_UNIT' : 'COMMERCIAL_NO_INVENTORY';
      if (!enabled) {
        this.newDishForm.syncToInventory = false;
      }
    }
  }

  onTogglePreparedBom(enabled: boolean): void {
    this.trackPreparedBom.set(enabled);
    if (this.selectedSellableArchetype() === 'PHYSICAL_PREPARED') {
      this.newDishForm.inventoryStrategy = enabled ? 'RECIPE_BOM_STRICT' : 'COMMERCIAL_NO_INVENTORY';
    }
  }

  getInventoryStrategyMeta(strategy?: InventoryStrategy | string | null) {
    const resolved = strategy || 'RECIPE_BOM_STRICT';
    return (
      this.inventoryStrategyOptions.find((opt) => opt.value === resolved) ??
      this.inventoryStrategyOptions[0]
    );
  }

  onRowInventoryStrategyChange(dish: DishPriceDto, nextStrategy: InventoryStrategy): void {
    const current = (dish.inventoryStrategy as InventoryStrategy) || 'RECIPE_BOM_STRICT';
    if (!nextStrategy || nextStrategy === current) {
      return;
    }

    this.updatingStrategyDishId.set(dish.dishId);
    this.catalogService.updateDishInventoryStrategy(dish.dishId, nextStrategy).subscribe({
      next: (updated) => {
        const applied = (updated?.inventoryStrategy as InventoryStrategy) || nextStrategy;
        this.dishes.update((list) =>
          list.map((d) => (d.dishId === dish.dishId ? { ...d, inventoryStrategy: applied } : d))
        );
        this.updatingStrategyDishId.set(null);
        const meta = this.getInventoryStrategyMeta(applied);
        this.showSuccess(`Estrategia de "${dish.name}" actualizada a ${meta.label}.`);
      },
      error: (err) => {
        this.updatingStrategyDishId.set(null);
        const detail =
          err?.problemDetail?.detail ||
          err?.error?.detail ||
          'No se pudo actualizar la estrategia de inventario del ítem.';
        this.showError(detail, err);
      },
    });
  }

  isDishModifierGroupSelected(groupId: string): boolean {
    return this.selectedDishModifierGroupIds().includes(groupId);
  }

  toggleDishModifierGroup(groupId: string): void {
    this.selectedDishModifierGroupIds.update((curr) =>
      curr.includes(groupId) ? curr.filter((id) => id !== groupId) : [...curr, groupId]
    );
  }

  onDishCategoryChange(categoryId: string): void {
    if (!this.isCodeManuallyEdited() || !this.newDishForm.code.trim()) {
      this.suggestCodeForCategory(categoryId);
    }
  }

  onDishCodeManualInput(): void {
    this.isCodeManuallyEdited.set(true);
  }

  suggestCodeManually(): void {
    if (this.newDishForm.categoryId) {
      this.suggestCodeForCategory(this.newDishForm.categoryId, true);
    }
  }

  suggestCodeForCategory(categoryId: string, force = false): void {
    if (!categoryId) return;
    this.isSuggestingCode.set(true);
    this.catalogService.suggestNextDishCode(categoryId).subscribe({
      next: (res) => {
        this.isSuggestingCode.set(false);
        if (force || !this.isCodeManuallyEdited() || !this.newDishForm.code.trim()) {
          this.newDishForm.code = res.nextCode;
        }
      },
      error: () => {
        this.isSuggestingCode.set(false);
      },
    });
  }

  closeCreateDishModal(): void {
    this.removeNewDishImage();
    this.editingDishId.set(null);
    this.showCreateDishModal.set(false);
    this.formErrorMessage.set(null);
  }

  onImageFileSelected(event: Event, dish?: DishPriceDto): void {
    const input = event.target as HTMLInputElement;
    if (input.files && input.files.length > 0) {
      const file = input.files[0];
      if (dish) {
        this.targetDishForCropper.set(dish);
      } else {
        this.targetDishForCropper.set(null);
      }
      this.selectedImageFileForCropper.set(file);
      this.isCropperOpen.set(true);
      input.value = '';
    }
  }

  onCroppedImage(blob: Blob): void {
    const target = this.targetDishForCropper();
    if (target) {
      // Subida directa al plato existente
      this.isActionLoading.set(true);
      this.catalogService.uploadDishImage(target.dishId, blob).subscribe({
        next: () => {
          this.isActionLoading.set(false);
          this.isCropperOpen.set(false);
          this.selectedImageFileForCropper.set(null);
          this.targetDishForCropper.set(null);
          this.showSuccess(`Fotografía de "${target.name}" actualizada exitosamente.`);
          this.refreshDishes();
        },
        error: (err) => {
          this.isActionLoading.set(false);
          const detail = err?.problemDetail?.detail || err?.error?.detail || 'Error al subir la imagen del ítem.';
          this.showError(detail, err);
        },
      });
    } else {
      // Imagen asociada al formulario de nuevo plato
      if (this.newDishImagePreview()) {
        URL.revokeObjectURL(this.newDishImagePreview()!);
      }
      const previewUrl = URL.createObjectURL(blob);
      this.newDishImagePreview.set(previewUrl);
      this.pendingNewDishImageBlob.set(blob);
      this.isCropperOpen.set(false);
      this.selectedImageFileForCropper.set(null);
    }
  }

  onCropperCancel(): void {
    this.isCropperOpen.set(false);
    this.selectedImageFileForCropper.set(null);
    this.targetDishForCropper.set(null);
  }

  removeNewDishImage(): void {
    if (this.newDishImagePreview()) {
      URL.revokeObjectURL(this.newDishImagePreview()!);
    }
    this.newDishImagePreview.set(null);
    this.pendingNewDishImageBlob.set(null);
  }

  saveDish(): void {
    if (!this.newDishForm.code.trim() || !this.newDishForm.name.trim() || !this.newDishForm.categoryId) {
      this.showError('Complete el código, nombre y categoría del producto o servicio.');
      return;
    }
    if (this.newDishForm.salePrice < 0) {
      this.showError('El precio de venta no puede ser negativo.');
      return;
    }

    const editId = this.editingDishId();
    const bomItemsToPersist: DishRecipeItemRequest[] = this.editingRecipeItems().map((it) => ({
      ingredientId: it.ingredientId,
      quantity: Number(it.quantity),
    }));
    if (!editId && this.newDishForm.inventoryStrategy === 'RECIPE_BOM_STRICT' && bomItemsToPersist.length > 0) {
      this.newDishForm.recipeItems = bomItemsToPersist;
    }

    this.isActionLoading.set(true);
    const request$ = editId
      ? this.catalogService.updateDish(editId, this.newDishForm)
      : this.catalogService.createDish(this.newDishForm);
    const verb = editId ? 'actualizado' : 'registrado';

    request$.subscribe({
      next: (saved) => {
        const finalizeSave = (withImage: boolean, imageError = false) => {
          this.isActionLoading.set(false);
          this.closeCreateDishModal();
          if (imageError) {
            this.showSuccess(`Ítem "${saved.name}" ${verb}, pero ocurrió un error al subir la foto.`);
          } else if (withImage) {
            this.showSuccess(`Ítem "${saved.name}" ${verb} con fotografía exitosamente.`);
          } else {
            this.showSuccess(`Ítem "${saved.name}" ${verb} exitosamente.`);
          }
          this.refreshDishes();
          if (this.newDishForm.syncToInventory) {
            this.refreshInventoryItemsForSelectors();
          }
        };

        const assignModifiersThenFinish = (withImage: boolean, imageError = false) => {
          const finalizeWithBomAndStrategy = () => {
            const desiredStrategy = this.newDishForm.inventoryStrategy;
            const persistRecipeIfNeeded = () => {
              if (
                editId &&
                desiredStrategy === 'RECIPE_BOM_STRICT' &&
                this.hasRecipesProgram() &&
                typeof this.catalogService.updateDishRecipe === 'function'
              ) {
                this.catalogService.updateDishRecipe(saved.id, bomItemsToPersist).subscribe({
                  next: () => finalizeSave(withImage, imageError),
                  error: () => finalizeSave(withImage, imageError),
                });
              } else {
                finalizeSave(withImage, imageError);
              }
            };

            const strategyChanged =
              editId &&
              desiredStrategy &&
              desiredStrategy !== this.initialDishInventoryStrategy();

            if (
              strategyChanged &&
              typeof this.catalogService.updateDishInventoryStrategy === 'function'
            ) {
              this.catalogService
                .updateDishInventoryStrategy(saved.id, desiredStrategy as InventoryStrategy)
                .subscribe({
                  next: () => persistRecipeIfNeeded(),
                  error: () => persistRecipeIfNeeded(),
                });
            } else {
              persistRecipeIfNeeded();
            }
          };

          const groupIds = this.selectedDishModifierGroupIds();
          if (groupIds.length > 0 || editId) {
            this.catalogService.assignModifierGroupsToDish(saved.id, groupIds).subscribe({
              next: () => finalizeWithBomAndStrategy(),
              error: () => finalizeWithBomAndStrategy(),
            });
          } else {
            finalizeWithBomAndStrategy();
          }
        };

        const pendingBlob = this.pendingNewDishImageBlob();
        if (pendingBlob) {
          this.catalogService.uploadDishImage(saved.id, pendingBlob).subscribe({
            next: () => assignModifiersThenFinish(true, false),
            error: () => assignModifiersThenFinish(false, true),
          });
        } else {
          assignModifiersThenFinish(false, false);
        }
      },
      error: (err) => {
        this.isActionLoading.set(false);
        const detail =
          err?.problemDetail?.detail ||
          err?.error?.detail ||
          (editId ? 'No se pudo actualizar el ítem.' : 'No se pudo crear el ítem.');
        this.showError(detail, err);
      },
    });
  }

  // ---------------------------------------------------------------------------
  // Receta BOM (Bill of Materials)
  // ---------------------------------------------------------------------------
  openRecipeModal(dish: DishPriceDto): void {
    this.clearAlerts();
    this.selectedDish.set(dish);
    this.isActionLoading.set(true);
    this.currentRecipe.set(null);
    this.showRecipeModal.set(true);

    this.catalogService.getDishRecipe(dish.dishId).subscribe({
      next: (recipe) => {
        this.currentRecipe.set(recipe);
        this.editingRecipeItems.set(
          recipe.items.map((it) => ({
            ingredientId: it.ingredientId,
            quantity: it.quantity,
          }))
        );
        this.isActionLoading.set(false);
      },
      error: () => {
        // Puede que no tenga receta aún
        this.currentRecipe.set({
          dishId: dish.dishId,
          dishName: dish.name,
          items: [],
        });
        this.editingRecipeItems.set([]);
        this.isActionLoading.set(false);
      },
    });
  }

  closeRecipeModal(): void {
    this.showRecipeModal.set(false);
    this.selectedDish.set(null);
    this.currentRecipe.set(null);
    this.formErrorMessage.set(null);
  }

  addRecipeItem(): void {
    if (!this.newRecipeIngredientId || this.newRecipeQuantity <= 0) {
      this.showError('Seleccione un ingrediente y cantidad válida');
      return;
    }
    this.formErrorMessage.set(null);

    const current = [...this.editingRecipeItems()];
    const existingIndex = current.findIndex((i) => i.ingredientId === this.newRecipeIngredientId);

    if (existingIndex >= 0) {
      current[existingIndex].quantity = this.newRecipeQuantity;
    } else {
      current.push({
        ingredientId: this.newRecipeIngredientId,
        quantity: this.newRecipeQuantity,
      });
    }

    this.editingRecipeItems.set(current);
    this.newRecipeQuantity = 1;
  }

  removeRecipeItem(index: number): void {
    const current = [...this.editingRecipeItems()];
    current.splice(index, 1);
    this.editingRecipeItems.set(current);
  }

  saveRecipe(): void {
    const dish = this.selectedDish();
    if (!dish) return;

    this.isActionLoading.set(true);
    const items: DishRecipeItemRequest[] = this.editingRecipeItems().map((it) => ({
      ingredientId: it.ingredientId,
      quantity: Number(it.quantity),
    }));

    this.catalogService.updateDishRecipe(dish.dishId, items).subscribe({
      next: (updated) => {
        this.isActionLoading.set(false);
        this.closeRecipeModal();
        this.showSuccess(`Receta para "${dish.name}" actualizada con ${updated.items.length} insumos.`);
      },
      error: (err) => {
        this.isActionLoading.set(false);
        const detail = err?.problemDetail?.detail || err?.error?.detail || 'Error al actualizar la receta técnica.';
        this.showError(detail, err);
      },
    });
  }

  // ---------------------------------------------------------------------------
  // Sobreescritura por Sucursal (Branch Override)
  // ---------------------------------------------------------------------------
  openOverrideModal(dish: DishPriceDto): void {
    this.clearAlerts();
    this.selectedDish.set(dish);
    this.overrideForm = {
      isAvailable: dish.isAvailable,
      priceOverride: dish.hasOverride ? dish.effectivePrice : null,
    };
    this.showOverrideModal.set(true);
  }

  closeOverrideModal(): void {
    this.showOverrideModal.set(false);
    this.selectedDish.set(null);
    this.formErrorMessage.set(null);
  }

  saveBranchOverride(): void {
    const dish = this.selectedDish();
    const branchId = this.activeBranchId();

    if (!dish) return;
    if (!branchId) {
      this.showError('No se encontró una sucursal activa en la sesión del usuario.');
      return;
    }

    this.isActionLoading.set(true);
    const req: BranchOverrideRequest = {
      branchId,
      isAvailable: this.overrideForm.isAvailable,
      priceOverride: this.overrideForm.priceOverride !== null ? Number(this.overrideForm.priceOverride) : null,
    };

    this.catalogService.setBranchOverride(dish.dishId, req).subscribe({
      next: () => {
        this.isActionLoading.set(false);
        this.closeOverrideModal();
        this.showSuccess(`Sobreescritura de sucursal aplicada para "${dish.name}".`);
        this.refreshDishes();
      },
      error: (err) => {
        this.isActionLoading.set(false);
        const detail = err?.problemDetail?.detail || err?.error?.detail || 'Error al aplicar sobreescritura de sucursal.';
        this.showError(detail, err);
      },
    });
  }

  // ---------------------------------------------------------------------------
  // Clonación de Plato (Hacia Otra Sucursal o Duplicado en la Misma)
  // ---------------------------------------------------------------------------
  openCloneModal(dish: DishPriceDto): void {
    this.closeAllDrawers();
    this.clearAlerts();
    this.selectedDish.set(dish);
    const currentBranchId = this.activeBranchId() || '';
    const otherBranch = this.branches().find((b) => b.id !== currentBranchId);
    const defaultTarget = otherBranch ? otherBranch.id : currentBranchId;
    const isSameBranch = defaultTarget === currentBranchId;

    this.cloneForm = {
      targetBranchId: defaultTarget,
      newCode: isSameBranch ? `${dish.code}-COPIA` : dish.code,
      newName: isSameBranch ? `${dish.name} (Copia)` : dish.name,
      newSalePrice: dish.effectivePrice,
    };
    this.showCloneModal.set(true);
  }

  onCloneTargetBranchChange(targetBranchId: string): void {
    const dish = this.selectedDish();
    if (!dish) return;
    const currentBranchId = this.activeBranchId() || '';
    const isSameBranch = targetBranchId === currentBranchId;
    this.cloneForm.newCode = isSameBranch ? `${dish.code}-COPIA` : dish.code;
    this.cloneForm.newName = isSameBranch ? `${dish.name} (Copia)` : dish.name;
  }

  closeCloneModal(): void {
    this.showCloneModal.set(false);
    this.selectedDish.set(null);
    this.formErrorMessage.set(null);
  }

  saveCloneDish(): void {
    const dish = this.selectedDish();
    const currentBranchId = this.activeBranchId() || null;
    const targetBranchId = this.cloneForm.targetBranchId || currentBranchId;

    if (!dish) return;
    if (!this.cloneForm.newCode.trim() || !this.cloneForm.newName.trim()) {
      this.showError('Código y nombre del ítem clonado son obligatorios.');
      return;
    }

    this.isActionLoading.set(true);
    const req: CloneDishRequest = {
      targetBranchId,
      newCode: this.cloneForm.newCode.trim(),
      newName: this.cloneForm.newName.trim(),
      newSalePrice: this.cloneForm.newSalePrice !== null ? Number(this.cloneForm.newSalePrice) : null,
    };

    this.catalogService.cloneDish(dish.dishId, req).subscribe({
      next: (cloned) => {
        this.isActionLoading.set(false);
        this.closeCloneModal();
        const targetBranchName = this.branches().find((b) => b.id === targetBranchId)?.name;
        const suffix = targetBranchName && targetBranchId !== currentBranchId
          ? ` hacia "${targetBranchName}"`
          : '';
        this.showSuccess(`Ítem "${cloned.name}" clonado${suffix} exitosamente.`);
        this.refreshDishes();
      },
      error: (err) => {
        this.isActionLoading.set(false);
        const detail = err?.problemDetail?.detail || err?.error?.detail || 'Error al clonar el ítem.';
        this.showError(detail, err);
      },
    });
  }

  // ---------------------------------------------------------------------------
  // Insumos y Categorías
  // ---------------------------------------------------------------------------
  isIngredientLinked(ing: IngredientDto): boolean {
    return Boolean(ing.linkedToInventory || ing.inventoryItemId);
  }

  linkIngredientToInventory(ing: IngredientDto): void {
    if (this.isIngredientLinked(ing)) return;
    this.clearAlerts();
    this.linkingIngredientId.set(ing.id);

    this.catalogService.linkIngredientToInventory(ing.id).subscribe({
      next: (updated) => {
        this.linkingIngredientId.set(null);
        this.ingredients.update((list) =>
          list.map((item) => (item.id === updated.id ? updated : item))
        );
        this.showSuccess(`Insumo "${updated.name}" vinculado a Inventario correctamente.`);
      },
      error: (err) => {
        this.linkingIngredientId.set(null);
        const detail =
          err?.problemDetail?.detail ||
          err?.error?.detail ||
          'No se pudo vincular el insumo con Inventario.';
        this.showError(detail, err);
      },
    });
  }

  openCreateIngredientModal(): void {
    this.closeAllDrawers();
    this.clearAlerts();
    this.editingIngredientId.set(null);
    this.newIngredientForm = {
      name: '',
      unitOfMeasure: 'KG',
      minStockAlert: 1,
      syncToInventory: this.autoSyncFromCatalogDefault(),
      inventoryCode: '',
    };
    this.showCreateIngredientModal.set(true);
  }

  openEditIngredientModal(ing: IngredientDto): void {
    this.closeAllDrawers();
    this.clearAlerts();
    this.editingIngredientId.set(ing.id);
    this.newIngredientForm = {
      name: ing.name,
      unitOfMeasure: ing.unitOfMeasure,
      minStockAlert: ing.minStockAlert,
    };
    this.showCreateIngredientModal.set(true);
  }

  closeCreateIngredientModal(): void {
    this.editingIngredientId.set(null);
    this.showCreateIngredientModal.set(false);
    this.formErrorMessage.set(null);
  }

  saveIngredient(): void {
    if (!this.newIngredientForm.name.trim()) {
      this.showError('El nombre del insumo es obligatorio.');
      return;
    }
    if (this.newIngredientForm.minStockAlert < 0) {
      this.showError('El stock de alerta no puede ser negativo.');
      return;
    }

    if (this.newIngredientForm.syncToInventory === false) {
      this.newIngredientForm.inventoryCode = null;
    } else if (typeof this.newIngredientForm.inventoryCode === 'string') {
      const trimmedCode = this.newIngredientForm.inventoryCode.trim();
      this.newIngredientForm.inventoryCode = trimmedCode ? trimmedCode : null;
    }

    this.isActionLoading.set(true);
    const editId = this.editingIngredientId();
    const req$ = editId
      ? this.catalogService.updateIngredient(editId, this.newIngredientForm)
      : this.catalogService.createIngredient(this.newIngredientForm);
    const verb = editId ? 'actualizado' : 'registrado';

    req$.subscribe({
      next: (saved) => {
        this.isActionLoading.set(false);
        this.closeCreateIngredientModal();
        this.showSuccess(`Insumo "${saved.name}" ${verb} correctamente.`);
        this.refreshIngredients();
      },
      error: (err) => {
        this.isActionLoading.set(false);
        const detail =
          err?.problemDetail?.detail ||
          err?.error?.detail ||
          (editId ? 'Error al actualizar insumo.' : 'Error al registrar insumo.');
        this.showError(detail, err);
      },
    });
  }

  requestDeleteDish(dish: DishPriceDto): void {
    this.openLifecycleAction('DISH', dish.dishId, dish.name, 'DELETE');
  }

  requestDeleteIngredient(ing: IngredientDto): void {
    this.openLifecycleAction('INGREDIENT', ing.id, ing.name, 'DELETE');
  }

  cancelDeleteIngredient(): void {
    this.ingredientPendingDelete.set(null);
  }

  confirmDeleteIngredient(): void {
    if (this.pendingLifecycleTarget()?.entityType === 'INGREDIENT') {
      this.onLifecycleConfirm({});
      return;
    }
    const ing = this.ingredientPendingDelete();
    if (!ing) return;

    this.isActionLoading.set(true);
    this.catalogService.deleteIngredient(ing.id).subscribe({
      next: () => {
        this.isActionLoading.set(false);
        this.ingredientPendingDelete.set(null);
        this.showSuccess(`Insumo "${ing.name}" eliminado correctamente.`);
        this.refreshIngredients();
      },
      error: (err) => {
        this.isActionLoading.set(false);
        this.ingredientPendingDelete.set(null);
        this.showError(err?.problemDetail?.detail || err?.error?.detail || 'No se pudo eliminar el insumo.', err);
      },
    });
  }

  openCreateCategoryModal(): void {
    this.closeAllDrawers();
    this.clearAlerts();
    this.editingCategoryId.set(null);
    const maxOrder = this.categories().length > 0
      ? Math.max(...this.categories().map((c) => c.sortOrder || 0))
      : 0;
    this.newCategoryForm = {
      name: '',
      codePrefix: '',
      icon: '🍽️',
      sortOrder: maxOrder + 1,
    };
    this.isPrefixManuallyEdited.set(false);
    this.prefixConflictError.set(null);
    this.showCreateCategoryModal.set(true);
  }

  readonly categoryEmoji = resolveCategoryEmoji;

  openEditCategoryModal(cat: CategoryDto): void {
    this.closeAllDrawers();
    this.clearAlerts();
    this.editingCategoryId.set(cat.id);
    this.newCategoryForm = {
      name: cat.name,
      codePrefix: cat.codePrefix || '',
      icon: resolveCategoryEmoji(cat.icon),
      sortOrder: cat.sortOrder || 1,
    };
    this.isPrefixManuallyEdited.set(true);
    this.prefixConflictError.set(null);
    this.showCreateCategoryModal.set(true);
  }

  closeCreateCategoryModal(): void {
    this.editingCategoryId.set(null);
    this.showCreateCategoryModal.set(false);
    this.prefixConflictError.set(null);
    this.formErrorMessage.set(null);
  }

  onCategoryNameChange(name: string): void {
    if (!this.isPrefixManuallyEdited()) {
      const cleaned = (name || '').replace(/[^a-zA-Z0-9]/g, '').toUpperCase();
      const prefix = cleaned.length >= 3 ? cleaned.substring(0, 3) : (cleaned || '');
      this.newCategoryForm.codePrefix = prefix;
      if (prefix) {
        this.validateCategoryPrefix(prefix);
      } else {
        this.prefixConflictError.set(null);
      }
    }
  }

  onCategoryPrefixManualInput(): void {
    this.isPrefixManuallyEdited.set(true);
    if (this.newCategoryForm.codePrefix) {
      this.newCategoryForm.codePrefix = this.newCategoryForm.codePrefix.toUpperCase();
    }
    this.validateCategoryPrefix(this.newCategoryForm.codePrefix);
  }

  validateCategoryPrefix(prefix?: string): boolean {
    if (!prefix || !prefix.trim()) {
      this.prefixConflictError.set('El prefijo de código es obligatorio.');
      return false;
    }
    const trimmed = prefix.trim().toUpperCase();
    const editingId = this.editingCategoryId();
    const exists = this.categories().some(
      (c) => c.id !== editingId && (c.codePrefix || '').toUpperCase() === trimmed
    );
    if (exists) {
      this.prefixConflictError.set(`El prefijo "${trimmed}" ya está en uso por otra categoría.`);
      return false;
    }
    this.prefixConflictError.set(null);
    return true;
  }

  onEmojiSelected(emoji: string): void {
    this.newCategoryForm.icon = emoji;
  }

  saveCategory(): void {
    if (!this.newCategoryForm.name.trim()) {
      this.showError('El nombre de la categoría es obligatorio.');
      return;
    }

    if (!this.newCategoryForm.codePrefix?.trim()) {
      this.onCategoryNameChange(this.newCategoryForm.name);
    }

    if (!this.validateCategoryPrefix(this.newCategoryForm.codePrefix)) {
      this.showError(this.prefixConflictError() || 'El prefijo de código es obligatorio.');
      return;
    }

    this.isActionLoading.set(true);
    const editId = this.editingCategoryId();
    const request$ = editId
      ? this.catalogService.updateCategory(editId, this.newCategoryForm)
      : this.catalogService.createCategory(this.newCategoryForm);
    const verb = editId ? 'actualizada' : 'creada';

    request$.subscribe({
      next: (saved) => {
        this.isActionLoading.set(false);
        this.closeCreateCategoryModal();
        this.showSuccess(`Categoría "${saved.name}" ${verb} exitosamente.`);
        this.refreshCategories();
        if (editId) {
          this.refreshDishes();
        }
      },
      error: (err) => {
        this.isActionLoading.set(false);
        const detail =
          err?.problemDetail?.detail ||
          err?.error?.detail ||
          (editId ? 'Error al actualizar la categoría.' : 'Error al crear la categoría.');
        this.showError(detail, err);
      },
    });
  }

  requestDeleteCategory(cat: CategoryDto): void {
    this.openLifecycleAction('CATEGORY', cat.id, cat.name, 'DELETE');
  }

  cancelDeleteCategory(): void {
    this.categoryPendingDelete.set(null);
  }

  confirmDeleteCategory(): void {
    if (this.pendingLifecycleTarget()?.entityType === 'CATEGORY') {
      this.onLifecycleConfirm({});
      return;
    }
    const cat = this.categoryPendingDelete();
    if (!cat) return;

    this.isActionLoading.set(true);
    this.catalogService.deleteCategory(cat.id).subscribe({
      next: () => {
        this.isActionLoading.set(false);
        this.categoryPendingDelete.set(null);
        this.showSuccess(`Categoría "${cat.name}" eliminada exitosamente.`);
        this.refreshCategories();
      },
      error: (err) => {
        this.isActionLoading.set(false);
        this.categoryPendingDelete.set(null);
        const detail = err?.problemDetail?.detail || err?.error?.detail || 'No se pudo eliminar la categoría.';
        this.showError(detail, err);
      },
    });
  }

  // ---------------------------------------------------------------------------
  // Combos y Packs (Panel Dinámico Embebido, Categorías 0..* y Complementos)
  // ---------------------------------------------------------------------------
  openCreateComboModal(): void {
    this.clearAlerts();
    this.editingComboId.set(null);
    const defaultCat = this.categories()[0]?.id || '';
    const defaultDish = this.dishes()[0]?.dishId || null;
    this.comboForm = {
      code: '',
      name: '',
      categoryId: defaultCat,
      branchId: this.activeBranchId(),
      description: '',
      basePrice: 0,
      sortOrder: 0,
      items: [
        {
          name: 'Ítem Principal',
          selectionSource: 'FIXED',
          selectionMode: 'FIXED',
          isRequired: true,
          defaultDishId: defaultDish,
          quantity: 1,
          sortOrder: 1,
          options: [],
          courseType: null,
          categoryId: null,
          minSelections: 1,
          maxSelections: 1,
        },
      ],
      modifierGroupIds: [],
    };
    this.isComboCodeManuallyEdited.set(false);
    this.comboPriceManuallySet.set(false);
    this.recalculateComboAutoPrice();
    this.isComboEditorOpen.set(true);
    if (defaultCat) {
      this.suggestComboCodeForCategory(defaultCat);
    }
  }

  openEditComboModal(combo: ComboDto): void {
    this.clearAlerts();
    this.editingComboId.set(combo.id);
    this.isComboCodeManuallyEdited.set(true);
    this.comboPriceManuallySet.set(Number(combo.basePrice ?? 0) > 0);
    this.comboForm = {
      code: combo.code,
      name: combo.name,
      categoryId: combo.categoryId,
      branchId: combo.branchId ?? this.activeBranchId(),
      description: combo.description || '',
      basePrice: combo.basePrice,
      sortOrder: combo.sortOrder ?? 0,
      items: (combo.items || []).map((it, idx) => ({
        name: it.name,
        selectionMode: it.selectionMode,
        selectionSource: it.selectionSource || (it.selectionMode === 'CHOICE' ? 'SPECIFIC_OPTIONS' : 'FIXED'),
        courseType: it.courseType || null,
        categoryId: it.categoryId || null,
        minSelections: it.minSelections ?? (it.isRequired ? 1 : 0),
        maxSelections: it.maxSelections ?? 1,
        isRequired: it.isRequired,
        defaultDishId: it.defaultDishId || null,
        quantity: it.quantity || 1,
        sortOrder: it.sortOrder ?? idx + 1,
        options: (it.options || []).map((opt) => ({
          dishId: opt.dishId,
          priceAdjustment: opt.priceAdjustment ?? 0,
          isDefault: opt.isDefault,
        })),
      })),
      modifierGroupIds: (combo.modifierGroups || []).map((g) => g.id),
    };
    this.isComboEditorOpen.set(true);
  }

  computeComboComponentsPrice(): number {
    const dishMap = new Map(
      this.dishes().map((d) => [d.dishId, Number(d.effectivePrice ?? d.basePrice ?? 0)])
    );
    let total = 0;
    for (const item of this.comboForm.items) {
      if ((item.selectionSource || 'FIXED') === 'FIXED' && item.defaultDishId) {
        const qty = Math.max(1, Number(item.quantity) || 1);
        total += (dishMap.get(item.defaultDishId) ?? 0) * qty;
      }
    }
    return Number(total.toFixed(2));
  }

  recalculateComboAutoPrice(force = false): void {
    if (!force && this.comboPriceManuallySet() && Number(this.comboForm.basePrice) > 0) {
      return;
    }
    const autoSum = this.computeComboComponentsPrice();
    if (force || autoSum > 0) {
      this.comboForm.basePrice = autoSum;
      if (force) {
        this.comboPriceManuallySet.set(false);
      }
    }
  }

  onComboPriceManualInput(value: number | string | null): void {
    const parsed = Math.max(0, Number(value) || 0);
    this.comboForm.basePrice = parsed;
    this.comboPriceManuallySet.set(parsed > 0);
    if (parsed === 0) {
      this.recalculateComboAutoPrice();
    }
  }

  onComboFixedDishChange(item: CreateComboItemRequest, dishId: string): void {
    item.defaultDishId = dishId || null;
    this.recalculateComboAutoPrice();
  }

  onComboFixedQtyChange(item: CreateComboItemRequest, qty: number | string | null): void {
    item.quantity = Math.max(1, Number(qty) || 1);
    this.recalculateComboAutoPrice();
  }

  closeComboModal(): void {
    this.editingComboId.set(null);
    this.isComboEditorOpen.set(false);
    this.formErrorMessage.set(null);
  }

  onComboCategoryChange(categoryId: string): void {
    this.comboForm.categoryId = categoryId;
    if (!this.editingComboId() && (!this.isComboCodeManuallyEdited() || !this.comboForm.code.trim())) {
      this.suggestComboCodeForCategory(categoryId);
    }
  }

  onComboCodeManualInput(): void {
    this.isComboCodeManuallyEdited.set(true);
  }

  suggestComboCodeManually(): void {
    if (this.comboForm.categoryId) {
      this.suggestComboCodeForCategory(this.comboForm.categoryId, true);
    }
  }

  suggestComboCodeForCategory(categoryId: string, force = false): void {
    if (!categoryId || !this.catalogService.suggestNextComboCode) return;
    this.isSuggestingComboCode.set(true);
    this.catalogService.suggestNextComboCode(categoryId).subscribe({
      next: (res) => {
        this.isSuggestingComboCode.set(false);
        if (force || !this.isComboCodeManuallyEdited() || !this.comboForm.code.trim()) {
          this.comboForm.code = res.nextCode;
        }
      },
      error: () => {
        this.isSuggestingComboCode.set(false);
      },
    });
  }

  isComboModifierGroupSelected(groupId: string): boolean {
    return this.comboForm.modifierGroupIds.includes(groupId);
  }

  toggleComboModifierGroup(groupId: string): void {
    const current = this.comboForm.modifierGroupIds;
    this.comboForm.modifierGroupIds = current.includes(groupId)
      ? current.filter((id) => id !== groupId)
      : [...current, groupId];
  }

  addComboItem(): void {
    const defaultDish = this.dishes()[0]?.dishId || null;
    this.comboForm.items = [
      ...this.comboForm.items,
      {
        name: `Componente ${this.comboForm.items.length + 1}`,
        selectionSource: 'FIXED',
        selectionMode: 'FIXED',
        isRequired: true,
        defaultDishId: defaultDish,
        quantity: 1,
        sortOrder: this.comboForm.items.length + 1,
        options: [],
        courseType: null,
        categoryId: null,
        minSelections: 1,
        maxSelections: 1,
      },
    ];
    this.recalculateComboAutoPrice();
  }

  removeComboItem(index: number): void {
    this.comboForm.items = this.comboForm.items.filter((_, idx) => idx !== index);
    this.recalculateComboAutoPrice();
  }

  onComboItemSourceChange(item: CreateComboItemRequest, source: ComboSelectionSource | string): void {
    item.selectionSource = source;
    item.selectionMode = source === 'FIXED' ? 'FIXED' : 'CHOICE';
    if (source === 'CATEGORY') {
      item.courseType = null;
      item.defaultDishId = null;
      item.options = [];
      item.categoryId = item.categoryId || this.categories()[0]?.id || null;
      item.minSelections = item.minSelections ?? 1;
      item.maxSelections = Math.max(1, item.minSelections, item.maxSelections ?? 1);
      item.isRequired = item.minSelections > 0;
      item.quantity = 1;
    } else if (source === 'MENU_COURSE') {
      item.courseType = item.courseType || 'MAIN';
      item.categoryId = null;
      item.defaultDishId = null;
      item.options = [];
    } else if (source === 'SPECIFIC_OPTIONS') {
      item.courseType = null;
      item.categoryId = null;
      if (!item.options || item.options.length === 0) {
        const firstDish = this.dishes()[0]?.dishId;
        item.options = firstDish ? [{ dishId: firstDish, priceAdjustment: 0, isDefault: true }] : [];
      }
    } else {
      item.courseType = null;
      item.categoryId = null;
      item.options = [];
      item.defaultDishId = item.defaultDishId || this.dishes()[0]?.dishId || null;
    }
    this.recalculateComboAutoPrice();
  }

  onComboItemMinChange(item: CreateComboItemRequest, minVal: number | string | null): void {
    const parsedMin = Math.max(0, Number(minVal) || 0);
    item.minSelections = parsedMin;
    item.isRequired = parsedMin > 0;
    if ((item.maxSelections ?? 1) < Math.max(1, parsedMin)) {
      item.maxSelections = Math.max(1, parsedMin);
    }
  }

  addComboItemOption(item: CreateComboItemRequest): void {
    const firstDish = this.dishes()[0]?.dishId || '';
    item.options = [...(item.options || []), { dishId: firstDish, priceAdjustment: 0, isDefault: false }];
  }

  removeComboItemOption(item: CreateComboItemRequest, optIndex: number): void {
    item.options = (item.options || []).filter((_, idx) => idx !== optIndex);
  }

  saveCombo(): void {
    if (!this.comboForm.code.trim() || !this.comboForm.name.trim() || !this.comboForm.categoryId) {
      this.showError('Código, nombre y categoría son obligatorios para el combo.');
      return;
    }
    if (this.comboForm.basePrice < 0) {
      this.showError('El precio base del combo no puede ser negativo.');
      return;
    }
    if (this.comboForm.items.length === 0) {
      this.showError('El combo debe incluir al menos un componente.');
      return;
    }

    for (let i = 0; i < this.comboForm.items.length; i++) {
      const it = this.comboForm.items[i];
      if (it.selectionSource === 'CATEGORY') {
        if (!it.categoryId) {
          this.showError(`El bloque "${it.name || 'Componente ' + (i + 1)}" requiere seleccionar una categoría.`);
          return;
        }
        const minSel = Math.max(0, Number(it.minSelections ?? 0));
        const maxSel = Math.max(0, Number(it.maxSelections ?? 1));
        if (maxSel < 1) {
          this.showError(`El máximo de selecciones para "${it.name || 'Componente ' + (i + 1)}" debe ser al menos 1.`);
          return;
        }
        if (maxSel < minSel) {
          this.showError(`En "${it.name || 'Componente ' + (i + 1)}", el máximo (${maxSel}) no puede ser menor al mínimo (${minSel}).`);
          return;
        }
      }
    }

    const req: CreateComboRequest = {
      branchId: this.comboForm.branchId ?? this.activeBranchId(),
      categoryId: this.comboForm.categoryId,
      code: this.comboForm.code.trim(),
      name: this.comboForm.name.trim(),
      description: this.comboForm.description.trim() || null,
      basePrice: Number(this.comboForm.basePrice),
      sortOrder: Number(this.comboForm.sortOrder ?? 0),
      modifierGroupIds: [...this.comboForm.modifierGroupIds],
      items: this.comboForm.items.map((it, idx) => {
        const isCat = it.selectionSource === 'CATEGORY';
        const minSel = isCat ? Math.max(0, Number(it.minSelections ?? 0)) : it.isRequired !== false ? 1 : 0;
        const maxSel = isCat ? Math.max(1, minSel, Number(it.maxSelections ?? 1)) : 1;
        return {
          ...it,
          name: it.name.trim() || `Componente ${idx + 1}`,
          sortOrder: idx + 1,
          quantity: isCat ? 1 : Math.max(1, Number(it.quantity) || 1),
          selectionMode: it.selectionSource === 'FIXED' ? 'FIXED' : 'CHOICE',
          minSelections: minSel,
          maxSelections: maxSel,
          isRequired: minSel > 0,
        };
      }),
    };

    this.isActionLoading.set(true);
    const editId = this.editingComboId();
    const obs$ = editId ? this.catalogService.updateCombo(editId, req) : this.catalogService.createCombo(req);
    const verb = editId ? 'actualizado' : 'creado';

    obs$.subscribe({
      next: (saved) => {
        this.isActionLoading.set(false);
        this.closeComboModal();
        this.showSuccess(`Combo "${saved.name}" ${verb} exitosamente.`);
        this.refreshCombos();
      },
      error: (err) => {
        this.isActionLoading.set(false);
        const detail = err?.problemDetail?.detail || err?.error?.detail || 'No se pudo guardar el combo.';
        this.showError(detail, err);
      },
    });
  }

  requestDeleteCombo(combo: ComboDto): void {
    this.openLifecycleAction('COMBO', combo.id, combo.name, 'DELETE');
  }

  cancelDeleteCombo(): void {
    this.comboPendingDelete.set(null);
  }

  confirmDeleteCombo(): void {
    if (this.pendingLifecycleTarget()?.entityType === 'COMBO') {
      this.onLifecycleConfirm({});
      return;
    }
    const combo = this.comboPendingDelete();
    if (!combo) return;
    this.isActionLoading.set(true);
    this.catalogService.deleteCombo(combo.id).subscribe({
      next: () => {
        this.isActionLoading.set(false);
        this.comboPendingDelete.set(null);
        this.showSuccess(`Combo "${combo.name}" eliminado exitosamente.`);
        this.refreshCombos();
      },
      error: (err) => {
        this.isActionLoading.set(false);
        this.comboPendingDelete.set(null);
        this.showError(err?.problemDetail?.detail || err?.error?.detail || 'No se pudo eliminar el combo.', err);
      },
    });
  }

  getComboSourceLabel(
    sourceOrItem?: ComboItemDto | string | null,
    courseType?: CourseType | null
  ): string {
    if (sourceOrItem && typeof sourceOrItem === 'object') {
      const it = sourceOrItem;
      if (it.selectionSource === 'CATEGORY') {
        const catName =
          it.categoryName ||
          this.categories().find((c) => c.id === it.categoryId)?.name ||
          'Categoría';
        const min = it.minSelections ?? (it.isRequired ? 1 : 0);
        const max = it.maxSelections ?? 1;
        return `Categoría: ${catName} (${min}..${max})`;
      }
      return this.getComboSourceLabel(it.selectionSource, it.courseType);
    }
    if (sourceOrItem === 'CATEGORY') {
      return 'Categoría del Catálogo';
    }
    if (sourceOrItem === 'MENU_COURSE') {
      const label = this.courseTypes.find((c) => c.value === courseType)?.label || courseType || 'Tiempo';
      return `Menú (Legado): ${label}`;
    }
    if (sourceOrItem === 'SPECIFIC_OPTIONS') {
      return 'Opciones a elegir';
    }
    return 'Ítem fijo';
  }

  // ---------------------------------------------------------------------------
  // Grupos de Complementos y Extras (ModifierGroups)
  // ---------------------------------------------------------------------------
  createQuickComboCategory(): void {
    this.isActionLoading.set(true);
    const nextOrder =
      this.categories().reduce((max, c) => Math.max(max, c.sortOrder || 0), 0) + 1;
    this.catalogService
      .createCategory({
        name: 'Combos',
        codePrefix: 'COM',
        icon: '🎁',
        sortOrder: nextOrder,
      })
      .subscribe({
        next: (created) => {
          this.isActionLoading.set(false);
          this.categories.update((list) => [...list, created]);
          this.comboForm.categoryId = created.id;
          if (!this.isComboCodeManuallyEdited()) {
            this.suggestComboCodeForCategory(created.id);
          }
          this.showSuccess(`Categoría "${created.name}" creada y seleccionada.`);
        },
        error: (err) => {
          this.isActionLoading.set(false);
          const detail = err?.problemDetail?.detail || err?.error?.detail || 'No se pudo crear la categoría Combos.';
          this.showError(detail, err);
        },
      });
  }

  openCreateModifierGroupModal(): void {
    this.closeAllDrawers();
    this.clearAlerts();
    this.editingModifierGroupId.set(null);
    this.modifierGroupForm = {
      name: '',
      minSelectable: 0,
      maxSelectable: 3,
      isRequired: false,
      modifiers: [{ name: '', additionalPrice: 0, ingredientId: null, inventoryItemId: null, quantityConsumed: 0, sortOrder: 1 }],
    };
    this.showModifierGroupModal.set(true);
  }

  openEditModifierGroupModal(group: ModifierGroupDto): void {
    this.closeAllDrawers();
    this.clearAlerts();
    this.editingModifierGroupId.set(group.id);
    this.modifierGroupForm = {
      name: group.name,
      minSelectable: group.minSelectable,
      maxSelectable: group.maxSelectable,
      isRequired: group.isRequired,
      modifiers: (group.modifiers || []).map((m, idx) => ({
        name: m.name,
        additionalPrice: m.additionalPrice,
        ingredientId: m.ingredientId ?? null,
        inventoryItemId: null,
        quantityConsumed: m.quantityConsumed ?? 0,
        sortOrder: m.sortOrder ?? idx + 1,
      })),
    };
    this.showModifierGroupModal.set(true);
  }

  closeModifierGroupModal(): void {
    this.editingModifierGroupId.set(null);
    this.showModifierGroupModal.set(false);
    this.formErrorMessage.set(null);
  }

  addModifierRow(): void {
    this.modifierGroupForm.modifiers = [
      ...this.modifierGroupForm.modifiers,
      {
        name: '',
        additionalPrice: 0,
        ingredientId: null,
        inventoryItemId: null,
        quantityConsumed: 0,
        sortOrder: this.modifierGroupForm.modifiers.length + 1,
      },
    ];
  }

  getModifierKardexValue(mod: CreateModifierRequest): string {
    if (mod.ingredientId) return `ING:${mod.ingredientId}`;
    if (mod.inventoryItemId) return `INV:${mod.inventoryItemId}`;
    return '';
  }

  onModifierKardexChange(mod: CreateModifierRequest, rawValue: string): void {
    if (!rawValue) {
      mod.ingredientId = null;
      mod.inventoryItemId = null;
      mod.quantityConsumed = 0;
      return;
    }
    if (rawValue.startsWith('INV:')) {
      mod.ingredientId = null;
      mod.inventoryItemId = rawValue.slice(4);
      if (!mod.quantityConsumed || mod.quantityConsumed <= 0) {
        mod.quantityConsumed = 1;
      }
      return;
    }
    if (rawValue.startsWith('ING:')) {
      mod.inventoryItemId = null;
      mod.ingredientId = rawValue.slice(4);
      if (!mod.quantityConsumed || mod.quantityConsumed <= 0) {
        mod.quantityConsumed = 1;
      }
    }
  }

  removeModifierRow(index: number): void {
    this.modifierGroupForm.modifiers = this.modifierGroupForm.modifiers.filter((_, idx) => idx !== index);
  }

  saveModifierGroup(): void {
    if (!this.modifierGroupForm.name.trim()) {
      this.showError('El nombre del grupo de complementos es obligatorio.');
      return;
    }
    const validMods = this.modifierGroupForm.modifiers.filter((m) => m.name.trim());
    if (validMods.length === 0) {
      this.showError('Debe agregar al menos un complemento o extra con nombre.');
      return;
    }

    const req: CreateModifierGroupRequest = {
      name: this.modifierGroupForm.name.trim(),
      minSelectable: Math.max(0, Number(this.modifierGroupForm.minSelectable) || 0),
      maxSelectable: Math.max(1, Number(this.modifierGroupForm.maxSelectable) || 1),
      isRequired: Boolean(this.modifierGroupForm.isRequired),
      modifiers: validMods.map((m, idx) => {
        const hasKardexLink = Boolean(m.ingredientId || m.inventoryItemId);
        return {
          name: m.name.trim(),
          additionalPrice: Math.max(0, Number(m.additionalPrice) || 0),
          ingredientId: m.ingredientId || null,
          inventoryItemId: m.ingredientId ? null : (m.inventoryItemId || null),
          quantityConsumed: hasKardexLink ? Math.max(0, Number(m.quantityConsumed) || 0) : 0,
          sortOrder: idx + 1,
        };
      }),
    };

    this.isActionLoading.set(true);
    const editId = this.editingModifierGroupId();
    const obs$ = editId
      ? this.catalogService.updateModifierGroup(editId, req)
      : this.catalogService.createModifierGroup(req);
    const verb = editId ? 'actualizado' : 'creado';

    obs$.subscribe({
      next: (saved) => {
        this.isActionLoading.set(false);
        this.closeModifierGroupModal();
        this.showSuccess(`Grupo "${saved.name}" ${verb} exitosamente.`);
        this.refreshModifierGroups();
      },
      error: (err) => {
        this.isActionLoading.set(false);
        this.showError(err?.problemDetail?.detail || err?.error?.detail || 'No se pudo guardar el grupo de complementos.', err);
      },
    });
  }

  requestDeleteModifierGroup(group: ModifierGroupDto): void {
    this.openLifecycleAction('MODIFIER_GROUP', group.id, group.name, 'DELETE');
  }

  cancelDeleteModifierGroup(): void {
    this.modifierGroupPendingDelete.set(null);
  }

  confirmDeleteModifierGroup(): void {
    if (this.pendingLifecycleTarget()?.entityType === 'MODIFIER_GROUP') {
      this.onLifecycleConfirm({});
      return;
    }
    const group = this.modifierGroupPendingDelete();
    if (!group) return;
    this.isActionLoading.set(true);
    this.catalogService.deleteModifierGroup(group.id).subscribe({
      next: () => {
        this.isActionLoading.set(false);
        this.modifierGroupPendingDelete.set(null);
        this.showSuccess(`Grupo "${group.name}" eliminado exitosamente.`);
        this.refreshModifierGroups();
      },
      error: (err) => {
        this.isActionLoading.set(false);
        this.modifierGroupPendingDelete.set(null);
        this.showError(err?.problemDetail?.detail || err?.error?.detail || 'No se pudo eliminar el grupo.', err);
      },
    });
  }

  // ---------------------------------------------------------------------------
  // Ciclo de vida: Pre-flight Impact, Pausa/Reactivación, Archivados (TASK-1028)
  // ---------------------------------------------------------------------------
  openLifecycleAction(
    entityType: Exclude<LifecycleEntityType, 'INVENTORY_ITEM'>,
    entityId: string,
    entityName: string,
    action: LifecycleAction
  ): void {
    this.clearAlerts();
    this.pendingLifecycleTarget.set({ entityType, entityId, entityName, action });
    this.lifecycleImpact.set(null);
    this.showLifecycleModal.set(true);

    if (typeof this.catalogService.getLifecycleImpact !== 'function') {
      this.isLoadingLifecycleImpact.set(false);
      this.lifecycleImpact.set({
        entityType,
        entityId,
        entityName,
        action,
        canProceed: true,
        blockers: [],
        strictDependents: [],
        compatibleDependents: [],
        warnings: [],
        availableResolutions: [],
        hasLinkedInventory: false,
      });
      return;
    }

    this.isLoadingLifecycleImpact.set(true);
    this.catalogService.getLifecycleImpact(entityType, entityId, action).subscribe({
      next: (impact) => {
        this.isLoadingLifecycleImpact.set(false);
        this.lifecycleImpact.set(impact);
      },
      error: (err) => {
        this.isLoadingLifecycleImpact.set(false);
        this.closeLifecycleModal();
        this.showError(
          err?.problemDetail?.detail || err?.error?.detail || 'No se pudo evaluar el impacto previo.',
          err
        );
      },
    });
  }

  closeLifecycleModal(): void {
    this.showLifecycleModal.set(false);
    this.lifecycleImpact.set(null);
    this.pendingLifecycleTarget.set(null);
    this.isLoadingLifecycleImpact.set(false);
  }

  onLifecycleConfirm(request: LifecycleExecutionRequest): void {
    const target = this.pendingLifecycleTarget();
    if (!target) return;

    this.isActionLoading.set(true);
    if (target.action === 'DISABLE') {
      this.catalogService
        .updateEntityStatus(target.entityType, target.entityId, {
          isActive: false,
          execution: request,
        })
        .subscribe({
          next: () => {
            this.isActionLoading.set(false);
            this.closeLifecycleModal();
            this.showSuccess(`"${target.entityName}" pausado correctamente.`);
            this.refreshAllCatalogLists();
          },
          error: (err) => {
            this.isActionLoading.set(false);
            this.showError(
              err?.problemDetail?.detail || err?.error?.detail || 'No se pudo pausar el elemento.',
              err
            );
          },
        });
      return;
    }

    const hasOptions = Boolean(
      request.resolution ||
        request.targetCategoryId ||
        request.targetIngredientId ||
        request.applyToLinkedInventory
    );
    const reqArg = hasOptions ? request : undefined;

    const delete$ = (() => {
      switch (target.entityType) {
        case 'DISH':
          return reqArg
            ? this.catalogService.deleteDish(target.entityId, reqArg)
            : this.catalogService.deleteDish(target.entityId);
        case 'COMBO':
          return reqArg
            ? this.catalogService.deleteCombo(target.entityId, reqArg)
            : this.catalogService.deleteCombo(target.entityId);
        case 'CATEGORY':
          return reqArg
            ? this.catalogService.deleteCategory(target.entityId, reqArg)
            : this.catalogService.deleteCategory(target.entityId);
        case 'INGREDIENT':
          return reqArg
            ? this.catalogService.deleteIngredient(target.entityId, reqArg)
            : this.catalogService.deleteIngredient(target.entityId);
        case 'MODIFIER_GROUP':
          return reqArg
            ? this.catalogService.deleteModifierGroup(target.entityId, reqArg)
            : this.catalogService.deleteModifierGroup(target.entityId);
        case 'DAILY_MENU':
          return reqArg
            ? this.catalogService.deleteDailyMenu(target.entityId, reqArg)
            : this.catalogService.deleteDailyMenu(target.entityId);
        default:
          return null;
      }
    })();

    if (!delete$) {
      this.isActionLoading.set(false);
      return;
    }

    delete$.subscribe({
      next: () => {
        this.isActionLoading.set(false);
        this.closeLifecycleModal();
        this.showSuccess(`"${target.entityName}" archivado correctamente.`);
        this.refreshAllCatalogLists();
      },
      error: (err) => {
        this.isActionLoading.set(false);
        this.showError(
          err?.problemDetail?.detail || err?.error?.detail || 'No se pudo archivar el elemento.',
          err
        );
      },
    });
  }

  reactivateEntity(
    entityType: Exclude<LifecycleEntityType, 'INVENTORY_ITEM'>,
    entityId: string,
    entityName: string
  ): void {
    this.isActionLoading.set(true);
    this.catalogService
      .updateEntityStatus(entityType, entityId, { isActive: true })
      .subscribe({
        next: () => {
          this.isActionLoading.set(false);
          this.showSuccess(`"${entityName}" reactivado correctamente.`);
          this.refreshAllCatalogLists();
        },
        error: (err) => {
          this.isActionLoading.set(false);
          this.showError(
            err?.problemDetail?.detail || err?.error?.detail || 'No se pudo reactivar el elemento.',
            err
          );
        },
      });
  }

  private refreshAllCatalogLists(): void {
    this.refreshDishes();
    this.refreshCombos();
    this.refreshCategories();
    this.refreshIngredients();
    this.refreshModifierGroups();
  }

  // Helpers de búsqueda y formato
  getIngredientName(id: string): string {
    const ing = this.ingredients().find((i) => i.id === id);
    return ing ? ing.name : 'Insumo desconocido';
  }

  getIngredientUnit(id: string): string {
    const ing = this.ingredients().find((i) => i.id === id);
    return ing ? ing.unitOfMeasure : '';
  }

  showSuccess(msg: string): void {
    this.errorMessage.set(null);
    this.formErrorMessage.set(null);
    this.successMessage.set(msg);
    this.notificationService.success(msg);
  }

  showError(msg: string, err?: { problemDetail?: unknown }): void {
    this.successMessage.set(null);
    this.errorMessage.set(msg);
    this.formErrorMessage.set(msg);
    if (!err?.problemDetail) {
      this.notificationService.error(msg);
    }
  }

  clearAlerts(): void {
    this.successMessage.set(null);
    this.errorMessage.set(null);
    this.formErrorMessage.set(null);
  }
}
