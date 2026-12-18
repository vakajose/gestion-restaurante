import { Component, OnInit, inject, input, signal, computed, effect } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { CatalogService } from '../../../core/services/catalog.service';
import { AuthService } from '../../../core/services/auth.service';
import { BranchContextService } from '../../../core/services/branch-context.service';
import { NotificationService } from '../../../core/services/notification.service';
import { VerticalProfileService } from '../../../core/services/vertical-profile.service';
import { resolveCategoryEmoji } from '../../../shared/utils/category-icon.utils';
import {
  CategoryDto,
  ComboDto,
  CourseType,
  CreateDailyMenuItemRequest,
  CreateDailyMenuRequest,
  DailyMenuDto,
  DishPriceDto,
  SalesListRuleDto,
  SalesListRuleType,
  SalesListSelectionMode,
} from '../../../core/models/catalog.models';
import {
  BadgeComponent,
  ButtonComponent,
  CardComponent,
  DrawerComponent,
  IconComponent,
  LifecycleImpactModalComponent,
  ModalComponent,
  PageWrapperComponent,
  SearchableSelectComponent,
  SearchableSelectOption,
  SellableFilterArchetype,
  StepSectionComponent,
  UiBadgeColor,
} from '../../../shared/components/ui';

const DEFAULT_TO_SPANISH_DAY: Record<string, string> = {
  MONDAY: 'LUNES',
  TUESDAY: 'MARTES',
  WEDNESDAY: 'MIERCOLES',
  THURSDAY: 'JUEVES',
  FRIDAY: 'VIERNES',
  SATURDAY: 'SABADO',
  SUNDAY: 'DOMINGO',
};
import {
  LifecycleAction,
  LifecycleExecutionRequest,
  LifecycleImpactDto,
} from '../../../core/models/lifecycle.models';

@Component({
  selector: 'app-daily-menus',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    RouterLink,
    PageWrapperComponent,
    CardComponent,
    ButtonComponent,
    BadgeComponent,
    DrawerComponent,
    IconComponent,
    ModalComponent,
    LifecycleImpactModalComponent,
    SearchableSelectComponent,
    StepSectionComponent,
  ],
  templateUrl: './daily-menus.component.html',
})
export class DailyMenusComponent implements OnInit {
  readonly categoryEmoji = resolveCategoryEmoji;
  private readonly catalogService = inject(CatalogService);
  private readonly notificationService = inject(NotificationService);
  private readonly route = inject(ActivatedRoute, { optional: true });
  private readonly router = inject(Router, { optional: true });
  readonly branchContextService = inject(BranchContextService);
  readonly authService = inject(AuthService);
  private readonly verticalProfileService = inject(VerticalProfileService, { optional: true });
  readonly canDeleteCatalog = computed<boolean>(() => {
    const user = this.authService.currentUser();
    if (!user) {
      return true;
    }
    return typeof this.authService.hasPermission === 'function'
      ? this.authService.hasPermission('catalog:delete')
      : true;
  });

  readonly isRestaurantVertical = computed(() => this.verticalProfileService?.profile()?.code === 'RESTAURANT');
  readonly showPreparedArchetype = computed(() => this.verticalProfileService?.capabilities()?.hasRecipes !== false);
  readonly entitySingular = computed(() => (this.isRestaurantVertical() ? 'Menú' : 'Lista de Ventas'));
  readonly entityPlural = computed(() => (this.isRestaurantVertical() ? 'Menús' : 'Listas de Venta'));
  readonly itemSingular = computed(() => this.verticalProfileService?.label('sellableSingular', 'Ítem') || 'Ítem');
  readonly itemPlural = computed(() => this.verticalProfileService?.label('sellablePlural', 'Ítems') || 'Ítems');

  /** Cuando se embebe en la pestaña Listas de Venta / Menús de Catálogo, omite el wrapper duplicado. */
  readonly embedded = input<boolean>(false);

  readonly activeBranchId = computed(
    () => this.branchContextService.activeBranchId() || this.authService.currentUser()?.branchId || null
  );
  readonly branches = this.branchContextService.branches;
  private lastLoadedBranchId: string | null | undefined = undefined;

  // Flujo de retorno fluido hacia Apertura de Turno en POS
  readonly returnToPosOpenShift = signal<boolean>(false);
  readonly lastCreatedMenuId = signal<string | null>(null);

  // Estados de Datos
  readonly menus = signal<DailyMenuDto[]>([]);
  readonly dishes = signal<DishPriceDto[]>([]);
  readonly combos = signal<ComboDto[]>([]);
  readonly categories = signal<CategoryDto[]>([]);
  readonly isLoading = signal<boolean>(false);
  readonly isSaving = signal<boolean>(false);
  readonly successMessage = signal<string | null>(null);
  readonly errorMessage = signal<string | null>(null);

  // Filtros
  readonly searchQuery = signal<string>('');
  readonly selectedDayFilter = signal<string>('ALL');
  readonly expandedMenuId = signal<string | null>(null);

  // Modal Crear / Editar Menú
  readonly showCreateModal = signal<boolean>(false);
  readonly editingMenuId = signal<string | null>(null);
  readonly editingMenuIsFullCatalog = signal<boolean>(false);
  readonly formName = signal<string>('');
  readonly formDescription = signal<string>('');
  readonly formDayOfWeek = signal<string>('ALL');
  readonly formDaysOfWeek = signal<string[]>(['LUNES', 'MARTES', 'MIERCOLES', 'JUEVES', 'VIERNES']);
  readonly formDefaultDaysOfWeek = signal<string[]>([]);
  readonly formSelectionMode = signal<SalesListSelectionMode>('INCLUDE');
  readonly formRules = signal<SalesListRuleDto[]>([]);
  readonly formItems = signal<CreateDailyMenuItemRequest[]>([]);
  readonly formComboIds = signal<string[]>([]);
  readonly menuDrawerStep = signal<1 | 2>(1);

  // Campos para agregar nuevo ítem/combo al formulario
  readonly selectedCategoryFilter = signal<string>('ALL');
  readonly selectedArchetypeFilter = signal<SellableFilterArchetype>('ALL');
  readonly selectedDishId = signal<string>('');
  readonly selectedComboToAddId = signal<string>('');
  readonly selectedSuggestedQuota = signal<number>(20);
  readonly selectedOverridePrice = signal<number | null>(null);
  readonly selectedIsUnlimited = signal<boolean>(false);

  readonly itemTypeRuleOptions = computed<{ value: string; label: string; badge: string }[]>(() => {
    const base = [
      { value: 'PHYSICAL_DIRECT', label: 'Producto Físico Directo', badge: '📦' },
      ...(this.showPreparedArchetype()
        ? [{ value: 'PHYSICAL_PREPARED', label: 'Elaborado (Materias Primas)', badge: '🍲' }]
        : []),
      { value: 'SERVICE', label: 'Servicio / Intangible', badge: '🪪' },
    ];
    return base;
  });

  // Modal Clonar / Eliminar Menú
  readonly menuPendingClone = signal<DailyMenuDto | null>(null);
  readonly cloneNewName = signal<string>('');
  readonly cloneTargetBranchId = signal<string>('');
  readonly menuPendingDelete = signal<DailyMenuDto | null>(null);
  readonly showLifecycleModal = signal<boolean>(false);
  readonly lifecycleImpact = signal<LifecycleImpactDto | null>(null);
  readonly isLoadingLifecycleImpact = signal<boolean>(false);
  readonly pendingLifecycleMenu = signal<{ menu: DailyMenuDto; action: LifecycleAction } | null>(null);

  readonly weekDays = [
    { value: 'LUNES', short: 'Lun' },
    { value: 'MARTES', short: 'Mar' },
    { value: 'MIERCOLES', short: 'Mié' },
    { value: 'JUEVES', short: 'Jue' },
    { value: 'VIERNES', short: 'Vie' },
    { value: 'SABADO', short: 'Sáb' },
    { value: 'DOMINGO', short: 'Dom' },
  ];

  readonly defaultDayChips = [
    { value: 'MONDAY', short: 'L', label: 'Lun' },
    { value: 'TUESDAY', short: 'M', label: 'Mar' },
    { value: 'WEDNESDAY', short: 'X', label: 'Mié' },
    { value: 'THURSDAY', short: 'J', label: 'Jue' },
    { value: 'FRIDAY', short: 'V', label: 'Vie' },
    { value: 'SATURDAY', short: 'S', label: 'Sáb' },
    { value: 'SUNDAY', short: 'D', label: 'Dom' },
  ];

  readonly daysOfWeekList = [
    { value: 'ALL', label: 'Todos los Días' },
    { value: 'LUNES', label: 'Lunes' },
    { value: 'MARTES', label: 'Martes' },
    { value: 'MIERCOLES', label: 'Miércoles' },
    { value: 'JUEVES', label: 'Jueves' },
    { value: 'VIERNES', label: 'Viernes' },
    { value: 'SABADO', label: 'Sábado' },
    { value: 'DOMINGO', label: 'Domingo' },
  ];

  readonly filteredMenus = computed(() => {
    const query = this.searchQuery().toLowerCase().trim();
    const day = this.selectedDayFilter();
    return this.menus().filter((m) => {
      const matchesDay =
        day === 'ALL' || (m.dayOfWeek && m.dayOfWeek.includes(day)) || m.dayOfWeek === 'ALL' || !m.dayOfWeek;
      const matchesQuery =
        !query ||
        m.name.toLowerCase().includes(query) ||
        (m.description && m.description.toLowerCase().includes(query));
      return matchesDay && matchesQuery;
    });
  });

  readonly filteredDishesForSelect = computed(() => {
    const catId = this.selectedCategoryFilter();
    const arch = this.selectedArchetypeFilter();
    return this.dishes().filter((d) => {
      const matchesCat = catId === 'ALL' || d.categoryId === catId;
      const matchesArch = arch === 'ALL' || this.resolveDishArchetype(d) === arch;
      return matchesCat && matchesArch;
    });
  });

  readonly liveResolvedPreviewCount = computed(() => {
    const availableDishes = this.dishes();
    if (this.editingMenuIsFullCatalog()) {
      return availableDishes.length;
    }
    const mode = this.formSelectionMode();
    const rules = this.formRules();
    const explicitIds = new Set(this.formItems().map((it) => it.dishId));

    if (mode === 'EXCLUDE') {
      return availableDishes.filter((d) => !explicitIds.has(d.dishId) && !this.dishMatchesAnyRule(d, rules)).length;
    }

    const matchedIds = new Set<string>(explicitIds);
    if (rules.length > 0) {
      for (const d of availableDishes) {
        if (this.dishMatchesAnyRule(d, rules)) {
          matchedIds.add(d.dishId);
        }
      }
    }
    return matchedIds.size;
  });

  readonly dishSelectOptions = computed<SearchableSelectOption[]>(() =>
    this.filteredDishesForSelect().map((d) => ({
      value: d.dishId,
      label: d.name,
      code: d.code,
      sublabel: `${d.categoryName || 'Catálogo'} · Bs ${Number(d.effectivePrice ?? d.basePrice ?? 0).toFixed(2)}`,
    }))
  );

  readonly comboSelectOptions = computed<SearchableSelectOption[]>(() => {
    const alreadyAdded = new Set(this.formComboIds());
    return this.combos()
      .filter((c) => !alreadyAdded.has(c.id))
      .map((c) => ({
        value: c.id,
        label: c.name,
        code: c.code,
        sublabel: `Bs ${Number(c.basePrice ?? 0).toFixed(2)} · Combo sin ajuste de precio`,
      }));
  });

  readonly occupiedDefaultDaysMap = computed<Record<string, DailyMenuDto>>(() => {
    const editingId = this.editingMenuId();
    const occupied: Record<string, DailyMenuDto> = {};
    for (const m of this.menus()) {
      if (!m.isActive || m.id === editingId) continue;
      const days =
        m.defaultDaysOfWeek && m.defaultDaysOfWeek.length > 0
          ? m.defaultDaysOfWeek
          : m.defaultDayOfWeek
            ? [m.defaultDayOfWeek]
            : [];
      for (const d of days) {
        const key = d.toUpperCase();
        if (!occupied[key]) {
          occupied[key] = m;
        }
      }
    }
    return occupied;
  });

  readonly conflictingDefaultDayReassignments = computed(() => {
    const selected = this.formDefaultDaysOfWeek();
    const map = this.occupiedDefaultDaysMap();
    const list: { dayLabel: string; menuName: string }[] = [];
    for (const dayKey of selected) {
      const owner = map[dayKey];
      if (owner) {
        list.push({ dayLabel: this.getDefaultDayLabel(dayKey), menuName: owner.name });
      }
    }
    return list;
  });

  constructor() {
    effect(() => {
      const branchId = this.activeBranchId();
      if (this.lastLoadedBranchId !== undefined && branchId !== this.lastLoadedBranchId) {
        this.lastLoadedBranchId = branchId;
        this.loadData();
      }
    });
  }

  ngOnInit(): void {
    const params = this.route?.snapshot?.queryParamMap;
    if (params?.get('returnTo') === '/pos') {
      this.returnToPosOpenShift.set(true);
    }
    this.loadData();
    if (params?.get('create') === '1') {
      this.openCreateModal();
    }
  }

  returnToPosShiftOpening(): void {
    const menuId = this.lastCreatedMenuId();
    this.router?.navigate(['/pos'], {
      queryParams: {
        openShift: '1',
        ...(menuId ? { menuId } : {}),
      },
    });
  }

  loadData(): void {
    const branchId = this.activeBranchId() || undefined;
    this.lastLoadedBranchId = branchId ?? null;
    this.isLoading.set(true);

    this.catalogService.getDailyMenus(branchId, false).subscribe({
      next: (data) => {
        this.menus.set(data || []);
        this.isLoading.set(false);
      },
      error: (err) => {
        this.notifyError('Error al cargar los menús.', err);
        this.isLoading.set(false);
      },
    });

    if (typeof this.catalogService.getCategories === 'function') {
      this.catalogService.getCategories().subscribe({
        next: (cats) => this.categories.set(cats || []),
        error: () => this.categories.set([]),
      });
    }

    this.catalogService.getDishes(branchId).subscribe({
      next: (dishList) => {
        const available = (dishList || []).filter((d) => d.isAvailable);
        this.dishes.set(available);
        if (available.length > 0 && !this.selectedDishId()) {
          this.selectedDishId.set(available[0].dishId);
        }
      },
    });

    this.catalogService.getCombos(branchId).subscribe({
      next: (comboList) => this.combos.set(comboList || []),
      error: () => this.combos.set([]),
    });
  }

  toggleExpand(menuId: string): void {
    this.expandedMenuId.update((curr) => (curr === menuId ? null : menuId));
  }

  // ---------------------------------------------------------------------------
  // Crear / Editar Menú
  // ---------------------------------------------------------------------------
  openCreateModal(): void {
    this.editingMenuId.set(null);
    this.editingMenuIsFullCatalog.set(false);
    this.menuDrawerStep.set(1);
    this.formName.set('');
    this.formDescription.set('');
    this.formDaysOfWeek.set([]);
    this.formDayOfWeek.set('ALL');
    this.formDefaultDaysOfWeek.set([]);
    this.formSelectionMode.set('INCLUDE');
    this.formRules.set([]);
    this.formItems.set([]);
    this.formComboIds.set([]);
    this.selectedCategoryFilter.set('ALL');
    this.selectedArchetypeFilter.set('ALL');
    if (this.dishes().length > 0) {
      this.selectedDishId.set(this.dishes()[0].dishId);
    }
    this.selectedComboToAddId.set('');
    this.selectedSuggestedQuota.set(20);
    this.selectedOverridePrice.set(null);
    this.selectedIsUnlimited.set(false);
    this.errorMessage.set(null);
    this.showCreateModal.set(true);
  }

  openEditModal(menu: DailyMenuDto): void {
    this.editingMenuId.set(menu.id);
    this.editingMenuIsFullCatalog.set(Boolean(menu.isFullCatalog));
    this.menuDrawerStep.set(1);
    this.formName.set(menu.name);
    this.formDescription.set(menu.description || '');
    const days =
      menu.dayOfWeek && menu.dayOfWeek !== 'ALL'
        ? menu.dayOfWeek.split(',').map((d) => d.trim()).filter(Boolean)
        : [];
    this.formDaysOfWeek.set(days);
    this.formDayOfWeek.set(menu.dayOfWeek || 'ALL');
    const defDays =
      menu.defaultDaysOfWeek && menu.defaultDaysOfWeek.length > 0
        ? menu.defaultDaysOfWeek.map((d) => d.toUpperCase())
        : menu.defaultDayOfWeek
          ? [menu.defaultDayOfWeek.toUpperCase()]
          : [];
    this.formDefaultDaysOfWeek.set(defDays);
    this.formSelectionMode.set(menu.selectionMode ?? 'INCLUDE');
    this.formRules.set([...(menu.rules || [])]);
    this.formItems.set(
      (menu.items || []).map((it, idx) => ({
        dishId: it.dishId,
        courseType: it.courseType ?? null,
        suggestedQuota: it.suggestedQuota,
        overridePrice: menu.selectionMode === 'EXCLUDE' ? null : (it.overridePrice ?? null),
        isMandatoryInPackage: it.isMandatoryInPackage ?? false,
        sortOrder: it.sortOrder ?? idx + 1,
        allowIndividualSale: true,
        isUnlimited: menu.selectionMode === 'EXCLUDE' ? true : (it.isUnlimited ?? false),
      }))
    );
    this.formComboIds.set([...(menu.comboIds || [])]);
    this.selectedCategoryFilter.set('ALL');
    this.selectedArchetypeFilter.set('ALL');
    if (this.dishes().length > 0) {
      this.selectedDishId.set(this.dishes()[0].dishId);
    }
    this.selectedComboToAddId.set('');
    this.selectedSuggestedQuota.set(20);
    this.selectedOverridePrice.set(null);
    this.selectedIsUnlimited.set(false);
    this.errorMessage.set(null);
    this.showCreateModal.set(true);
  }

  onDishCategoryFilterChange(catId: string): void {
    this.selectedCategoryFilter.set(catId);
    this.syncSelectedDishWithFilters();
  }

  onDishArchetypeFilterChange(arch: SellableFilterArchetype): void {
    this.selectedArchetypeFilter.set(arch);
    this.syncSelectedDishWithFilters();
  }

  private syncSelectedDishWithFilters(): void {
    const filtered = this.filteredDishesForSelect();
    if (filtered.length > 0 && !filtered.some((d) => d.dishId === this.selectedDishId())) {
      this.selectedDishId.set(filtered[0].dishId);
    } else if (filtered.length === 0) {
      this.selectedDishId.set('');
    }
  }

  setSelectionMode(mode: SalesListSelectionMode): void {
    this.formSelectionMode.set(mode);
    if (mode === 'EXCLUDE') {
      this.selectedOverridePrice.set(null);
      this.selectedIsUnlimited.set(true);
      this.formItems.update((list) =>
        list.map((it) => ({
          ...it,
          overridePrice: null,
          suggestedQuota: 0,
          isUnlimited: true,
        }))
      );
    }
  }

  toggleRule(ruleType: SalesListRuleType, targetValue: string): void {
    this.formRules.update((rules) => {
      const exists = rules.some((r) => r.ruleType === ruleType && r.targetValue === targetValue);
      if (exists) {
        return rules.filter((r) => !(r.ruleType === ruleType && r.targetValue === targetValue));
      }
      return [...rules, { ruleType, targetValue }];
    });
  }

  isRuleSelected(ruleType: SalesListRuleType, targetValue: string): boolean {
    return this.formRules().some((r) => r.ruleType === ruleType && r.targetValue === targetValue);
  }

  getRuleDisplayLabel(rule: SalesListRuleDto): string {
    if (rule.ruleType === 'CATEGORY') {
      return this.categories().find((c) => c.id === rule.targetValue)?.name || 'Categoría';
    }
    return this.itemTypeRuleOptions().find((opt) => opt.value === rule.targetValue)?.label || rule.targetValue;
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

  private dishMatchesAnyRule(dish: DishPriceDto, rules: SalesListRuleDto[]): boolean {
    if (!rules || rules.length === 0) return false;
    return rules.some((rule) => {
      if (rule.ruleType === 'CATEGORY') {
        return dish.categoryId === rule.targetValue;
      }
      if (rule.ruleType === 'ITEM_TYPE') {
        const arch = this.resolveDishArchetype(dish);
        if (rule.targetValue === 'PHYSICAL_PRODUCT') {
          return arch !== 'SERVICE';
        }
        return arch === rule.targetValue;
      }
      return false;
    });
  }

  toggleDefaultDayChip(dayKey: string): void {
    const key = dayKey.toUpperCase();
    this.formDefaultDaysOfWeek.update((curr) =>
      curr.includes(key) ? curr.filter((d) => d !== key) : [...curr, key]
    );
    const mapped = this.formDefaultDaysOfWeek().map((d) => DEFAULT_TO_SPANISH_DAY[d] || d);
    this.formDaysOfWeek.set(mapped);
    this.formDayOfWeek.set(mapped.length === 0 ? 'ALL' : mapped.join(','));
  }

  menuStep1Summary(): string {
    const name = this.formName().trim() || 'Sin nombre';
    const days = this.formDefaultDaysOfWeek();
    const dayText =
      days.length > 0 ? days.map((d) => this.getDefaultDayLabel(d)).join(', ') : 'Manual / Todos los días';
    return `${name} · ${dayText}`;
  }

  menuStep2Summary(): string {
    if (this.editingMenuIsFullCatalog()) {
      return 'Catálogo Completo automático';
    }
    const modeLabel = this.formSelectionMode() === 'EXCLUDE' ? 'Exclusión' : 'Inclusión';
    return `${modeLabel} · ${this.liveResolvedPreviewCount()} vendible(s)`;
  }

  isDefaultDaySelected(dayKey: string): boolean {
    return this.formDefaultDaysOfWeek().includes(dayKey.toUpperCase());
  }

  getOccupiedOwnerName(dayKey: string): string | null {
    return this.occupiedDefaultDaysMap()[dayKey.toUpperCase()]?.name ?? null;
  }

  toggleDayOfWeek(dayValue: string): void {
    this.formDaysOfWeek.update((current) =>
      current.includes(dayValue) ? current.filter((d) => d !== dayValue) : [...current, dayValue]
    );
    const days = this.formDaysOfWeek();
    this.formDayOfWeek.set(days.length === 0 ? 'ALL' : days.join(','));
  }

  isDaySelected(dayValue: string): boolean {
    return this.formDaysOfWeek().includes(dayValue);
  }

  getDefaultDayLabel(day?: string | null): string {
    if (!day) return '';
    return this.defaultDayChips.find((o) => o.value === day.toUpperCase())?.label || day;
  }

  getMenuDefaultDays(menu: DailyMenuDto): string[] {
    if (menu.defaultDaysOfWeek && menu.defaultDaysOfWeek.length > 0) {
      return menu.defaultDaysOfWeek;
    }
    return menu.defaultDayOfWeek ? [menu.defaultDayOfWeek] : [];
  }

  formatDayBadges(dayOfWeek?: string | null): string[] {
    if (!dayOfWeek || dayOfWeek === 'ALL') {
      return ['Todos los días'];
    }
    const shortMap: Record<string, string> = {
      LUNES: 'Lun',
      MARTES: 'Mar',
      MIERCOLES: 'Mié',
      JUEVES: 'Jue',
      VIERNES: 'Vie',
      SABADO: 'Sáb',
      DOMINGO: 'Dom',
      MONDAY: 'Lun',
      TUESDAY: 'Mar',
      WEDNESDAY: 'Mié',
      THURSDAY: 'Jue',
      FRIDAY: 'Vie',
      SATURDAY: 'Sáb',
      SUNDAY: 'Dom',
    };
    return dayOfWeek
      .split(',')
      .map((d) => d.trim())
      .filter(Boolean)
      .map((d) => shortMap[d.toUpperCase()] || d);
  }

  addComboToForm(): void {
    const comboId = this.selectedComboToAddId();
    if (!comboId) return;
    if (this.formComboIds().includes(comboId)) return;
    this.formComboIds.update((list) => [...list, comboId]);
    this.selectedComboToAddId.set('');
  }

  removeComboFromForm(comboId: string): void {
    this.formComboIds.update((list) => list.filter((id) => id !== comboId));
  }

  toggleComboSelection(comboId: string): void {
    this.formComboIds.update((current) =>
      current.includes(comboId) ? current.filter((id) => id !== comboId) : [...current, comboId]
    );
  }

  isComboSelected(comboId: string): boolean {
    return this.formComboIds().includes(comboId);
  }

  closeCreateModal(): void {
    this.editingMenuId.set(null);
    this.editingMenuIsFullCatalog.set(false);
    this.errorMessage.set(null);
    this.showCreateModal.set(false);
  }

  addItemToForm(): void {
    const dishId = this.selectedDishId();
    if (!dishId) {
      this.notifyError(`Debes seleccionar un ítem para agregar a ${this.entitySingular().toLowerCase()}.`);
      return;
    }

    const current = this.formItems();
    if (current.some((i) => i.dishId === dishId)) {
      this.notifyError(`Este ítem ya fue agregado a la ${this.entitySingular().toLowerCase()}.`);
      return;
    }

    const isExclude = this.formSelectionMode() === 'EXCLUDE';
    let overridePrice: number | null = null;
    if (!isExclude) {
      const rawOverride = this.selectedOverridePrice();
      if (rawOverride !== null && rawOverride !== undefined && String(rawOverride).trim() !== '') {
        const numOverride = Number(rawOverride);
        if (isNaN(numOverride) || numOverride < 0) {
          this.notifyError('El precio específico del ítem no puede ser negativo.');
          return;
        }
        overridePrice = numOverride;
      }
    }

    const unlimited = isExclude || this.selectedIsUnlimited();
    const newItem: CreateDailyMenuItemRequest = {
      dishId,
      courseType: null,
      suggestedQuota: unlimited ? 0 : Math.max(1, Number(this.selectedSuggestedQuota()) || 1),
      overridePrice,
      isMandatoryInPackage: false,
      sortOrder: current.length + 1,
      allowIndividualSale: true,
      isUnlimited: unlimited,
    };

    this.formItems.update((list) => [...list, newItem]);
    this.selectedOverridePrice.set(null);
    this.errorMessage.set(null);
  }

  updateFormItemQuota(index: number, value: number | string | null): void {
    const parsed = value === null || value === '' ? 0 : Math.max(0, Number(value) || 0);
    this.formItems.update((list) =>
      list.map((it, i) => (i === index ? { ...it, suggestedQuota: parsed } : it))
    );
  }

  updateFormItemOverridePrice(index: number, value: number | string | null): void {
    let parsed: number | null = null;
    if (value !== null && value !== undefined && String(value).trim() !== '') {
      const n = Number(value);
      if (!isNaN(n) && n >= 0) {
        parsed = n;
      }
    }
    this.formItems.update((list) =>
      list.map((it, i) => (i === index ? { ...it, overridePrice: parsed } : it))
    );
  }

  toggleFormItemUnlimited(index: number): void {
    this.formItems.update((list) =>
      list.map((it, i) =>
        i === index
          ? {
              ...it,
              isUnlimited: !it.isUnlimited,
              suggestedQuota: !it.isUnlimited ? 0 : Math.max(1, it.suggestedQuota || 20),
            }
          : it
      )
    );
  }

  removeItemFromForm(index: number): void {
    this.formItems.update((list) => list.filter((_, i) => i !== index));
  }

  getDishName(dishId: string): string {
    const d = this.dishes().find((dish) => dish.dishId === dishId);
    return d ? `${d.code} - ${d.name}` : dishId;
  }

  getDishCategoryName(dishId: string): string {
    const d = this.dishes().find((dish) => dish.dishId === dishId);
    if (!d) return '';
    return d.categoryName || this.categories().find((c) => c.id === d.categoryId)?.name || '';
  }

  getDishCatalogPrice(dishId: string): number | null {
    const d = this.dishes().find((dish) => dish.dishId === dishId);
    return d ? d.effectivePrice : null;
  }

  getComboName(comboId: string): string {
    const c = this.combos().find((item) => item.id === comboId);
    return c ? `${c.code} - ${c.name}` : comboId;
  }

  getComboPrice(comboId: string): number | null {
    return this.combos().find((item) => item.id === comboId)?.basePrice ?? null;
  }

  saveMenu(): void {
    const name = this.formName().trim();
    if (!name) {
      this.notifyError(`El nombre de la ${this.entitySingular().toLowerCase()} es obligatorio.`);
      return;
    }

    const mode = this.formSelectionMode();
    const rules = this.formRules();
    const items = mode === 'EXCLUDE'
      ? this.formItems().map((it) => ({ ...it, overridePrice: null, suggestedQuota: 0, isUnlimited: true }))
      : this.formItems();
    const comboIds = this.formComboIds();
    if (!this.editingMenuIsFullCatalog() && mode === 'INCLUDE' && rules.length === 0 && items.length === 0 && comboIds.length === 0) {
      this.notifyError('Debes definir al menos una regla por lote, un ítem o un combo.');
      return;
    }

    if (mode === 'INCLUDE') {
      for (const item of items) {
        if (item.overridePrice !== null && item.overridePrice !== undefined && Number(item.overridePrice) < 0) {
          this.notifyError('El precio específico de un ítem no puede ser negativo.');
          return;
        }
      }
    }

    const defaultDays = this.formDefaultDaysOfWeek();
    const syncedDayOfWeek =
      defaultDays.length > 0
        ? defaultDays.map((d) => DEFAULT_TO_SPANISH_DAY[d] || d).join(',')
        : this.formDayOfWeek() || 'ALL';
    const branchId = this.activeBranchId();

    const request: CreateDailyMenuRequest = {
      branchId,
      name,
      description: this.formDescription().trim() || null,
      dayOfWeek: syncedDayOfWeek,
      defaultDayOfWeek: defaultDays[0] || null,
      defaultDaysOfWeek: defaultDays,
      replaceDefaultDayConflicts: true,
      priceMode: 'INDIVIDUAL_ITEMS',
      packagePrice: null,
      isTemplate: true,
      items,
      comboIds,
      selectionMode: mode,
      rules,
    };

    this.isSaving.set(true);
    this.errorMessage.set(null);

    const editId = this.editingMenuId();
    const obs$ = editId ? this.catalogService.updateDailyMenu(editId, request) : this.catalogService.createDailyMenu(request);
    const verb = editId ? 'actualizado' : 'creado';

    obs$.subscribe({
      next: (saved) => {
        this.isSaving.set(false);
        this.lastCreatedMenuId.set(saved.id);
        this.closeCreateModal();
        this.notifySuccess(`${this.entitySingular()} "${saved.name}" ${verb} exitosamente.`);
        this.loadData();
      },
      error: (err) => {
        this.isSaving.set(false);
        const msg = err?.problemDetail?.detail || err?.error?.detail || err?.error?.message || `Error al guardar ${this.entitySingular().toLowerCase()}.`;
        this.notifyError(msg, err);
      },
    });
  }

  // ---------------------------------------------------------------------------
  // Duplicar / Clonar / Eliminar Menú
  // ---------------------------------------------------------------------------
  duplicateMenu(menu: DailyMenuDto): void {
    if (this.isSaving()) return;
    this.isSaving.set(true);
    this.catalogService
      .duplicateDailyMenu(menu.id, {
        targetBranchId: menu.branchId ?? this.activeBranchId() ?? null,
      })
      .subscribe({
        next: (duplicated) => {
          this.isSaving.set(false);
          this.notifySuccess(`Menú "${duplicated.name}" duplicado exitosamente.`);
          this.loadData();
        },
        error: (err) => {
          this.isSaving.set(false);
          const msg = err?.problemDetail?.detail || err?.error?.detail || 'No se pudo duplicar el menú.';
          this.notifyError(msg, err);
        },
      });
  }

  openCloneModal(menu: DailyMenuDto): void {
    this.errorMessage.set(null);
    this.menuPendingClone.set(menu);
    this.cloneNewName.set(`${menu.name} (Copia)`);
    this.cloneTargetBranchId.set(this.activeBranchId() || '');
  }

  closeCloneModal(): void {
    this.errorMessage.set(null);
    this.menuPendingClone.set(null);
  }

  confirmCloneMenu(): void {
    const menu = this.menuPendingClone();
    if (!menu) return;
    this.isSaving.set(true);
    this.catalogService
      .cloneDailyMenu(menu.id, {
        targetBranchId: this.cloneTargetBranchId() || this.activeBranchId() || null,
        newName: this.cloneNewName().trim() || `${menu.name} (Copia)`,
      })
      .subscribe({
        next: (cloned) => {
          this.isSaving.set(false);
          this.menuPendingClone.set(null);
          this.notifySuccess(`Menú "${cloned.name}" clonado exitosamente.`);
          this.loadData();
        },
        error: (err) => {
          this.isSaving.set(false);
          const msg = err?.problemDetail?.detail || err?.error?.detail || 'No se pudo clonar el menú.';
          this.notifyError(msg, err);
        },
      });
  }

  requestDeleteMenu(menu: DailyMenuDto): void {
    if (menu.isFullCatalog) {
      this.notifyError('No se puede eliminar la lista predeterminada "Catálogo Completo".');
      return;
    }
    this.openMenuLifecycleAction(menu, 'DELETE');
  }

  openMenuLifecycleAction(menu: DailyMenuDto, action: LifecycleAction): void {
    if (menu.isFullCatalog && action === 'DELETE') {
      this.notifyError('No se puede eliminar la lista predeterminada "Catálogo Completo".');
      return;
    }
    this.errorMessage.set(null);
    this.pendingLifecycleMenu.set({ menu, action });
    this.lifecycleImpact.set(null);
    this.showLifecycleModal.set(true);

    if (typeof this.catalogService.getLifecycleImpact !== 'function') {
      this.isLoadingLifecycleImpact.set(false);
      this.lifecycleImpact.set({
        entityType: 'DAILY_MENU',
        entityId: menu.id,
        entityName: menu.name,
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
    this.catalogService.getLifecycleImpact('DAILY_MENU', menu.id, action).subscribe({
      next: (impact) => {
        this.isLoadingLifecycleImpact.set(false);
        this.lifecycleImpact.set(impact);
      },
      error: (err) => {
        this.isLoadingLifecycleImpact.set(false);
        this.closeLifecycleModal();
        const msg = err?.problemDetail?.detail || err?.error?.detail || 'No se pudo evaluar el impacto previo.';
        this.notifyError(msg, err);
      },
    });
  }

  closeLifecycleModal(): void {
    this.showLifecycleModal.set(false);
    this.lifecycleImpact.set(null);
    this.pendingLifecycleMenu.set(null);
    this.isLoadingLifecycleImpact.set(false);
  }

  onLifecycleConfirm(request: LifecycleExecutionRequest): void {
    const target = this.pendingLifecycleMenu();
    if (!target) return;

    this.isSaving.set(true);
    if (target.action === 'DISABLE') {
      this.catalogService
        .updateEntityStatus('DAILY_MENU', target.menu.id, {
          isActive: false,
          execution: request,
        })
        .subscribe({
          next: () => {
            this.isSaving.set(false);
            this.closeLifecycleModal();
            this.notifySuccess(`Menú "${target.menu.name}" pausado correctamente.`);
            this.loadData();
          },
          error: (err) => {
            this.isSaving.set(false);
            const msg = err?.problemDetail?.detail || err?.error?.detail || 'No se pudo pausar el menú.';
            this.notifyError(msg, err);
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
    const delete$ = hasOptions
      ? this.catalogService.deleteDailyMenu(target.menu.id, request)
      : this.catalogService.deleteDailyMenu(target.menu.id);

    delete$.subscribe({
      next: () => {
        this.isSaving.set(false);
        this.closeLifecycleModal();
        this.notifySuccess(`Menú "${target.menu.name}" archivado exitosamente.`);
        this.loadData();
      },
      error: (err) => {
        this.isSaving.set(false);
        const msg = err?.problemDetail?.detail || err?.error?.detail || 'No se pudo eliminar el menú.';
        this.notifyError(msg, err);
      },
    });
  }

  reactivateMenu(menu: DailyMenuDto): void {
    this.isSaving.set(true);
    this.catalogService
      .updateEntityStatus('DAILY_MENU', menu.id, { isActive: true })
      .subscribe({
        next: () => {
          this.isSaving.set(false);
          this.notifySuccess(`Menú "${menu.name}" reactivado correctamente.`);
          this.loadData();
        },
        error: (err) => {
          this.isSaving.set(false);
          const msg = err?.problemDetail?.detail || err?.error?.detail || 'No se pudo reactivar el menú.';
          this.notifyError(msg, err);
        },
      });
  }

  cancelDeleteMenu(): void {
    this.errorMessage.set(null);
    this.menuPendingDelete.set(null);
  }

  confirmDeleteMenu(): void {
    if (this.pendingLifecycleMenu()) {
      this.onLifecycleConfirm({});
      return;
    }
    const menu = this.menuPendingDelete();
    if (!menu) return;
    this.isSaving.set(true);
    this.catalogService.deleteDailyMenu(menu.id).subscribe({
      next: () => {
        this.isSaving.set(false);
        this.menuPendingDelete.set(null);
        this.notifySuccess(`Menú "${menu.name}" eliminado exitosamente.`);
        this.loadData();
      },
      error: (err) => {
        this.isSaving.set(false);
        this.menuPendingDelete.set(null);
        const msg = err?.problemDetail?.detail || err?.error?.detail || 'No se pudo eliminar el menú.';
        this.notifyError(msg, err);
      },
    });
  }

  getCourseLabel(course?: CourseType | string | null): string {
    if (!course) return 'General';
    return course;
  }

  getCourseBadgeColor(course?: CourseType | string | null): UiBadgeColor {
    switch (course) {
      case 'STARTER':
        return 'primary';
      case 'MAIN':
        return 'warning';
      case 'DESSERT':
        return 'secondary';
      case 'BEVERAGE':
        return 'success';
      default:
        return 'neutral';
    }
  }

  private notifySuccess(msg: string): void {
    this.errorMessage.set(null);
    this.successMessage.set(msg);
    this.notificationService.success(msg);
  }

  private notifyError(msg: string, err?: { problemDetail?: unknown }): void {
    this.successMessage.set(null);
    this.errorMessage.set(msg);
    if (!err?.problemDetail) {
      this.notificationService.error(msg);
    }
  }
}
