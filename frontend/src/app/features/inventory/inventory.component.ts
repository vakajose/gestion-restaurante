import { CommonModule, DecimalPipe } from '@angular/common';
import { Component, OnInit, computed, effect, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { AuthService } from '../../core/services/auth.service';
import { BranchContextService } from '../../core/services/branch-context.service';
import { CatalogService } from '../../core/services/catalog.service';
import { InventoryService } from '../../core/services/inventory.service';
import { NavigationRegistryService } from '../../core/services/navigation-registry.service';
import { NotificationService } from '../../core/services/notification.service';
import { VerticalProfileService } from '../../core/services/vertical-profile.service';
import { CategoryDto } from '../../core/models/catalog.models';
import {
  BatchLoadDocumentType,
  CatalogTargetMode,
  CreateInventoryBatchLoadRequest,
  CreateInventoryItemRequest,
  InventoryBatchLoadDto,
  InventoryItemDto,
  InventoryItemType,
  StockBalanceDto,
  UpdateInventoryItemRequest,
} from '../../core/models/inventory.models';
import {
  BadgeComponent,
  ButtonComponent,
  CardComponent,
  DrawerComponent,
  FormFieldComponent,
  IconComponent,
  LifecycleImpactModalComponent,
  PageWrapperComponent,
  SearchableSelectComponent,
  SearchableSelectOption,
  SolarIconName,
  StepSectionComponent,
  UiBadgeColor,
} from '../../shared/components/ui';
import {
  LifecycleAction,
  LifecycleExecutionRequest,
  LifecycleImpactDto,
} from '../../core/models/lifecycle.models';

export type InventoryTab = 'stock' | 'batch-load' | 'batch-history' | 'kardex';

export interface BatchLoadLineDraft {
  rowId: string;
  skuInput: string;
  inventoryItemId: string;
  itemCode: string;
  itemName: string;
  unit: string;
  quantity: number;
  totalCost: number;
  unitCost: number;
  lastEditedCostField: 'total' | 'unit';
  catalogTarget: CatalogTargetMode;
  catalogCategoryId: string;
  catalogSalePrice: number;
}

@Component({
  selector: 'app-inventory',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    DecimalPipe,
    PageWrapperComponent,
    CardComponent,
    ButtonComponent,
    BadgeComponent,
    DrawerComponent,
    LifecycleImpactModalComponent,
    FormFieldComponent,
    IconComponent,
    SearchableSelectComponent,
    StepSectionComponent,
  ],
  templateUrl: './inventory.component.html',
})
export class InventoryComponent implements OnInit {
  readonly inventoryService = inject(InventoryService);
  readonly authService = inject(AuthService);
  readonly branchContextService = inject(BranchContextService);
  private readonly catalogService = inject(CatalogService, { optional: true });
  private readonly verticalProfileService = inject(VerticalProfileService, { optional: true });
  private readonly navigationRegistry = inject(NavigationRegistryService, { optional: true });
  readonly route = inject(ActivatedRoute, { optional: true });
  private readonly notificationService = inject(NotificationService, { optional: true });
  readonly canDeleteInventory = computed<boolean>(
    () => !this.authService.currentUser() || this.authService.hasPermission('inventory:delete')
  );

  readonly catalogCategories = signal<CategoryDto[]>([]);
  readonly hasCatalogAccess = computed<boolean>(() => {
    const svc = this.verticalProfileService;
    const profileLoaded = !!svc?.profile?.()?.effectiveProgramCodes;
    const hasProgram = svc && typeof svc.hasProgram === 'function'
      ? svc.hasProgram('CATALOG_ITEMS')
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
        ? this.authService.hasPrivilege(['catalog:write', 'catalog:read'])
        : true
    );
  });

  private readonly defaultInventoryTabs: { tabKey: InventoryTab; label: string }[] = [
    { tabKey: 'stock', label: 'Stock y Almacén' },
    { tabKey: 'batch-load', label: 'Carga Múltiple (Lote / Factura)' },
    { tabKey: 'batch-history', label: 'Bitácora de Cargas' },
    { tabKey: 'kardex', label: 'Movimientos Kardex' },
  ];

  readonly visibleTabs = computed<{ tabKey: InventoryTab; label: string }[]>(() => {
    const reg = this.navigationRegistry;
    if (reg && typeof reg.getModuleTabs === 'function') {
      const dynamicTabs = reg
        .getModuleTabs('/inventory')
        .filter((t): t is { tabKey: InventoryTab; label: string; testId: string; programCode?: string } =>
          this.isValidInventoryTab(t.tabKey)
        )
        .map((t) => ({ tabKey: t.tabKey, label: t.label }));
      if (dynamicTabs.length > 0) {
        return dynamicTabs;
      }
    }
    return this.defaultInventoryTabs;
  });

  readonly activeTab = signal<InventoryTab>('stock');
  readonly searchQuery = signal<string>('');
  readonly selectedItemTypeFilter = signal<'ALL' | InventoryItemType>('ALL');
  readonly showOnlyLowStock = signal<boolean>(false);
  readonly selectedIngredientFilter = signal<string>('');

  // Acordeón móvil para tarjetas de stock (TASK-317 / PB-028)
  readonly expandedIngredientId = signal<string | null>(null);

  // Modal de Ajuste Físico (soporta ítem vinculado vía Kardex o ítem agnóstico directo)
  readonly showAdjustModal = signal<boolean>(false);
  readonly adjustingItem = signal<StockBalanceDto | null>(null);
  readonly adjustingInventoryItem = signal<InventoryItemDto | null>(null);
  readonly newQuantity = signal<number>(0);
  readonly newUnitCost = signal<number>(0);
  readonly adjustTotalCost = signal<number>(0);
  readonly adjustReason = signal<string>('Conteo físico de auditoría');
  readonly isSubmitting = signal<boolean>(false);

  // Modal de Stock Inicial
  readonly showInitialStockModal = signal<boolean>(false);
  readonly initialIngredientId = signal<string>('');
  readonly initialQuantity = signal<number>(10);
  readonly initialUnitCost = signal<number>(0);
  readonly initialTotalCost = signal<number>(0);

  // Modal Crear / Editar Ítem de Inventario Agnóstico (TASK-713)
  readonly showItemModal = signal<boolean>(false);
  readonly editingItemId = signal<string | null>(null);
  readonly showLifecycleModal = signal<boolean>(false);
  readonly lifecycleImpact = signal<LifecycleImpactDto | null>(null);
  readonly isLoadingLifecycleImpact = signal<boolean>(false);
  readonly pendingLifecycleItem = signal<{ item: InventoryItemDto; action: LifecycleAction } | null>(null);
  readonly itemFormError = signal<string | null>(null);
  readonly isSavingItem = signal<boolean>(false);
  itemForm: {
    code: string;
    name: string;
    unit: string;
    itemType: InventoryItemType;
    baseUnitCost: number;
    currentStock: number;
    minStock: number;
    isActive: boolean;
    catalogTarget: CatalogTargetMode;
    catalogCategoryId: string;
    catalogSalePrice: number;
  } = this.createEmptyItemForm();

  // Tab 2: Carga Múltiple (Lote / Factura) (TASK-713)
  readonly batchDocumentType = signal<BatchLoadDocumentType>('INVOICE');
  readonly batchDocumentNumber = signal<string>('');
  readonly batchSupplierName = signal<string>('');
  readonly batchNotes = signal<string>('');
  readonly batchLines = signal<BatchLoadLineDraft[]>([this.createEmptyBatchLine()]);
  readonly batchFormError = signal<string | null>(null);
  readonly isSubmittingBatch = signal<boolean>(false);
  private batchRowCounter = 1;

  // Tab 3: Bitácora de Cargas y Modal Detalle (TASK-713)
  readonly batchHistorySearch = signal<string>('');
  readonly batchHistoryDocType = signal<string>('');
  readonly batchHistoryPage = signal<number>(0);
  readonly showBatchDetailModal = signal<boolean>(false);
  readonly selectedBatchDetail = signal<InventoryBatchLoadDto | null>(null);
  readonly isLoadingBatchDetail = signal<boolean>(false);

  private lastLoadedBranchId: string | null | undefined = undefined;

  readonly itemTypeOptions: { value: InventoryItemType; label: string; badgeColor: UiBadgeColor }[] = [
    { value: 'RAW', label: 'Crudo', badgeColor: 'info' },
    { value: 'PRE_ELABORATED', label: 'Pre-elaborado', badgeColor: 'warning' },
    { value: 'FINISHED_GOOD', label: 'Producto terminado', badgeColor: 'success' },
  ];

  readonly suggestedUnits: string[] = [
    'KG',
    'GRAM',
    'LITER',
    'ML',
    'UNIT',
    'PORCION',
    'CAJA',
    'BOTELLA',
    'PAQUETE',
  ];

  readonly documentTypeOptions: { value: BatchLoadDocumentType; label: string }[] = [
    { value: 'INVOICE', label: 'Factura' },
    { value: 'RECEIPT', label: 'Nota de Venta / Recibo' },
    { value: 'INTERNAL_ENTRY', label: 'Ingreso Interno' },
  ];

  readonly uninitializedStock = computed(() =>
    this.inventoryService.stockList().filter((s) => s.currentQuantity === 0 && s.averageUnitCost === 0)
  );

  readonly branchTimezone = computed<string>(
    () => this.branchContextService.activeBranch?.()?.timezone || 'America/La_Paz'
  );

  readonly activeBranchId = computed<string | null>(
    () => this.branchContextService.activeBranchId() || this.authService.currentUser()?.branchId || null
  );

  readonly hasInventoryItems = computed<boolean>(
    () => this.inventoryService.inventoryItems().length > 0
  );

  readonly kpiTotalCount = computed<number>(() =>
    this.hasInventoryItems()
      ? this.inventoryService.totalItemsCount()
      : this.inventoryService.totalIngredientsCount()
  );

  readonly kpiTotalValue = computed<number>(() =>
    this.hasInventoryItems()
      ? this.inventoryService.totalItemsValue()
      : this.inventoryService.totalInventoryValue()
  );

  readonly kpiLowStockCount = computed<number>(() =>
    this.hasInventoryItems()
      ? this.inventoryService.lowStockItemsCount()
      : this.inventoryService.lowStockCount()
  );

  readonly activeInventoryItems = computed<InventoryItemDto[]>(() =>
    this.inventoryService.inventoryItems().filter((item) => item.isActive)
  );

  readonly inventoryItemSelectOptions = computed<SearchableSelectOption[]>(() =>
    this.activeInventoryItems().map((item) => ({
      value: item.id,
      label: item.name,
      code: item.code,
      sublabel: `Unidad: ${item.unit} · Stock actual: ${item.currentStock ?? 0}`,
    }))
  );

  readonly batchSkuSelectOptions = computed<SearchableSelectOption[]>(() =>
    this.activeInventoryItems().map((item) => ({
      value: item.id,
      label: item.name,
      code: item.code,
      sublabel: `${item.unit} · Stock: ${item.currentStock ?? 0}`,
    }))
  );

  readonly itemDrawerStep = signal<1 | 2>(1);

  readonly stockIngredientSelectOptions = computed<SearchableSelectOption[]>(() => {
    const seen = new Set<string>();
    const opts: SearchableSelectOption[] = [];
    for (const s of this.inventoryService.stockList()) {
      if (s.ingredientId && !seen.has(s.ingredientId)) {
        seen.add(s.ingredientId);
        opts.push({
          value: s.ingredientId,
          label: s.ingredientName,
          sublabel: `Unidad: ${s.unitOfMeasure} · Saldo: ${s.currentQuantity}`,
        });
      }
    }
    for (const k of this.inventoryService.kardexMovements()) {
      if (k.ingredientId && !seen.has(k.ingredientId)) {
        seen.add(k.ingredientId);
        opts.push({
          value: k.ingredientId,
          label: k.ingredientName,
          sublabel: `Unidad: ${k.unitOfMeasure}`,
        });
      }
    }
    return opts;
  });

  readonly filteredInventoryItems = computed<InventoryItemDto[]>(() => {
    let list = this.inventoryService.inventoryItems();
    const query = this.searchQuery().trim().toLowerCase();
    const typeFilter = this.selectedItemTypeFilter();
    const onlyLow = this.showOnlyLowStock();

    if (query) {
      list = list.filter(
        (i) =>
          i.code.toLowerCase().includes(query) ||
          i.name.toLowerCase().includes(query)
      );
    }
    if (typeFilter !== 'ALL') {
      list = list.filter((i) => i.itemType === typeFilter);
    }
    if (onlyLow) {
      list = list.filter((i) => (i.currentStock || 0) <= (i.minStock || 0));
    }
    return list;
  });

  readonly filteredStock = computed(() => {
    let list = this.inventoryService.stockList();
    const query = this.searchQuery().trim().toLowerCase();
    const onlyLow = this.showOnlyLowStock();

    if (query) {
      list = list.filter((i) =>
        i.ingredientName.toLowerCase().includes(query)
      );
    }
    if (onlyLow) {
      list = list.filter((i) => i.isLowStock);
    }
    return list;
  });

  readonly filteredKardex = computed(() => {
    let list = this.inventoryService.kardexMovements();
    const query = this.searchQuery().trim().toLowerCase();
    const ingId = this.selectedIngredientFilter();

    if (ingId) {
      list = list.filter((m) => m.ingredientId === ingId);
    }
    if (query) {
      list = list.filter(
        (m) =>
          m.ingredientName.toLowerCase().includes(query) ||
          m.movementType.toLowerCase().includes(query)
      );
    }
    return list;
  });

  readonly batchSubtotal = computed<number>(() =>
    Number(
      this.batchLines()
        .reduce((acc, line) => acc + (Number(line.totalCost) || 0), 0)
        .toFixed(2)
    )
  );

  readonly batchValidLinesCount = computed<number>(
    () =>
      this.batchLines().filter(
        (line) =>
          Boolean(line.inventoryItemId || line.itemCode.trim()) &&
          Number(line.quantity) > 0
      ).length
  );

  constructor() {
    effect(() => {
      const branchId = this.activeBranchId();
      if (this.lastLoadedBranchId !== undefined && branchId !== this.lastLoadedBranchId) {
        this.lastLoadedBranchId = branchId;
        this.refresh();
      }
    });
    effect(() => {
      const tabs = this.visibleTabs();
      if (tabs.length > 0 && !tabs.some((t) => t.tabKey === this.activeTab())) {
        this.activeTab.set(tabs[0].tabKey);
      }
    });
  }

  getTabIcon(tabKey: InventoryTab): SolarIconName {
    switch (tabKey) {
      case 'stock':
        return 'box-minimalistic';
      case 'batch-load':
        return 'receipt-list';
      case 'batch-history':
        return 'chart-square';
      case 'kardex':
        return 'refresh';
    }
  }

  getTabBadgeCount(tabKey: InventoryTab): number | null {
    switch (tabKey) {
      case 'stock':
        return this.kpiTotalCount();
      case 'batch-history':
        return this.inventoryService.batchLoadsTotal() || this.inventoryService.batchLoads().length;
      case 'kardex':
        return this.inventoryService.kardexMovements().length;
      default:
        return null;
    }
  }

  ngOnInit(): void {
    this.route?.queryParamMap?.subscribe((params) => {
      const tab = params.get('tab') as InventoryTab | null;
      if (tab && this.isValidInventoryTab(tab)) {
        this.activeTab.set(tab);
      }
    });
    this.loadCatalogCategoriesIfAllowed();
    this.refresh();
  }

  private loadCatalogCategoriesIfAllowed(): void {
    if (!this.hasCatalogAccess() || !this.catalogService || typeof this.catalogService.getCategories !== 'function') {
      this.catalogCategories.set([]);
      return;
    }
    this.catalogService.getCategories().subscribe({
      next: (cats) => {
        const list = cats || [];
        this.catalogCategories.set(list);
        if (list.length > 0 && !this.itemForm.catalogCategoryId) {
          this.itemForm.catalogCategoryId = list[0].id;
        }
      },
      error: () => this.catalogCategories.set([]),
    });
  }

  private isValidInventoryTab(tab: string): tab is InventoryTab {
    return ['stock', 'batch-load', 'batch-history', 'kardex'].includes(tab);
  }

  refresh(): void {
    const branchId = this.activeBranchId() ?? undefined;
    this.lastLoadedBranchId = branchId ?? null;
    this.inventoryService.loadItems({ branchId }).subscribe({ error: () => undefined });
    this.inventoryService.loadStock(branchId).subscribe({ error: () => undefined });
    this.inventoryService
      .loadBatchLoads({
        branchId,
        documentType: this.batchHistoryDocType() || undefined,
        search: this.batchHistorySearch().trim() || undefined,
        page: this.batchHistoryPage(),
        size: 20,
      })
      .subscribe({ error: () => undefined });
    this.inventoryService.loadKardex(branchId).subscribe({ error: () => undefined });
  }

  setTab(tab: InventoryTab): void {
    this.activeTab.set(tab);
    this.closeAllDrawers();
    this.inventoryService.clearAlerts();
    this.batchFormError.set(null);
  }

  private closeAllDrawers(): void {
    this.showItemModal.set(false);
    this.showBatchDetailModal.set(false);
    this.showAdjustModal.set(false);
    this.showInitialStockModal.set(false);
  }

  itemStep1Summary(): string {
    const code = this.itemForm.code?.trim() || 'SKU Auto';
    const name = this.itemForm.name?.trim() || 'Sin nombre';
    return `${code} · ${name} (${this.itemForm.unit || 'UNIT'})`;
  }

  itemStep2Summary(): string {
    if (this.editingItemId()) {
      return 'Edición de ficha de almacén';
    }
    if (!this.hasCatalogAccess()) {
      return 'Solo Inventario';
    }
    if (this.itemForm.catalogTarget === 'DIRECT_SELLABLE') {
      return `Catálogo directo · Bs. ${Number(this.itemForm.catalogSalePrice || 0).toFixed(2)}`;
    }
    if (this.itemForm.catalogTarget === 'RAW_MATERIAL') {
      return 'Materia prima en Catálogo';
    }
    return 'Solo Inventario (Uso interno)';
  }

  toggleAccordion(key: string): void {
    this.expandedIngredientId.update((current) =>
      current === key ? null : key
    );
  }

  getStockBorderClass(item: StockBalanceDto): string {
    if (item.currentQuantity <= 0) {
      return 'border-l-error';
    }
    if (item.isLowStock) {
      return 'border-l-warning';
    }
    return 'border-l-success';
  }

  getInventoryItemBorderClass(item: InventoryItemDto): string {
    if (!item.isActive) {
      return 'border-l-slate-400';
    }
    if (item.currentStock <= 0) {
      return 'border-l-error';
    }
    if (item.currentStock <= item.minStock) {
      return 'border-l-warning';
    }
    return 'border-l-success';
  }

  getItemTypeMeta(itemType: InventoryItemType | string): { label: string; badgeColor: UiBadgeColor } {
    return (
      this.itemTypeOptions.find((opt) => opt.value === itemType) ?? {
        label: itemType,
        badgeColor: 'neutral',
      }
    );
  }

  getDocumentTypeLabel(docType: string): string {
    const normalized = (docType || '').toUpperCase();
    const match = this.documentTypeOptions.find((opt) => opt.value === normalized);
    return match ? match.label : docType;
  }

  getDocumentTypeBadgeColor(docType: string): UiBadgeColor {
    switch ((docType || '').toUpperCase()) {
      case 'INVOICE':
        return 'primary';
      case 'RECEIPT':
        return 'secondary';
      case 'INTERNAL_ENTRY':
        return 'warning';
      default:
        return 'neutral';
    }
  }

  // ---------------------------------------------------------------------------
  // Modal Crear / Editar Ítem de Inventario Agnóstico
  // ---------------------------------------------------------------------------

  openCreateItemModal(): void {
    this.closeAllDrawers();
    this.inventoryService.clearAlerts();
    this.itemFormError.set(null);
    this.editingItemId.set(null);
    this.itemDrawerStep.set(1);
    this.itemForm = this.createEmptyItemForm();
    this.showItemModal.set(true);
  }

  openEditItemModal(item: InventoryItemDto): void {
    this.closeAllDrawers();
    this.inventoryService.clearAlerts();
    this.itemFormError.set(null);
    this.editingItemId.set(item.id);
    this.itemDrawerStep.set(1);
    this.itemForm = {
      code: item.code,
      name: item.name,
      unit: item.unit,
      itemType: item.itemType || 'RAW',
      baseUnitCost: Number(item.baseUnitCost ?? 0),
      currentStock: Number(item.currentStock ?? 0),
      minStock: Number(item.minStock ?? 0),
      isActive: item.isActive ?? true,
      catalogTarget: 'INVENTORY_ONLY',
      catalogCategoryId: this.catalogCategories()[0]?.id || '',
      catalogSalePrice: 0,
    };
    this.showItemModal.set(true);
  }

  closeItemModal(): void {
    this.showItemModal.set(false);
    this.editingItemId.set(null);
    this.itemFormError.set(null);
  }

  saveInventoryItem(): void {
    const trimmedName = this.itemForm.name.trim();
    const trimmedUnit = this.itemForm.unit.trim().toUpperCase();
    const trimmedCode = this.itemForm.code.trim();

    if (!trimmedName) {
      this.itemFormError.set('El nombre del ítem de inventario es obligatorio.');
      return;
    }
    if (!trimmedUnit) {
      this.itemFormError.set('La unidad de medida es obligatoria.');
      return;
    }
    if (Number(this.itemForm.baseUnitCost) < 0 || Number(this.itemForm.minStock) < 0) {
      this.itemFormError.set('El costo base unitario y el stock mínimo no pueden ser negativos.');
      return;
    }
    if (!this.editingItemId() && this.hasCatalogAccess() && this.itemForm.catalogTarget === 'DIRECT_SELLABLE' && Number(this.itemForm.catalogSalePrice) < 0) {
      this.itemFormError.set('El precio de venta en catálogo no puede ser negativo.');
      return;
    }

    this.itemFormError.set(null);
    this.isSavingItem.set(true);

    const editId = this.editingItemId();
    const branchId = this.activeBranchId();
    const shouldIncludeTarget = !editId && this.hasCatalogAccess() && this.itemForm.catalogTarget !== 'INVENTORY_ONLY';

    const obs$ = editId
      ? this.inventoryService.updateItem(editId, {
          branchId: branchId ?? undefined,
          code: trimmedCode || undefined,
          name: trimmedName,
          unit: trimmedUnit,
          itemType: this.itemForm.itemType,
          baseUnitCost: Number(this.itemForm.baseUnitCost) || 0,
          currentStock: Number(this.itemForm.currentStock) || 0,
          minStock: Number(this.itemForm.minStock) || 0,
          isActive: this.itemForm.isActive,
        } satisfies UpdateInventoryItemRequest)
      : this.inventoryService.createItem({
          branchId: branchId ?? null,
          code: trimmedCode || null,
          name: trimmedName,
          unit: trimmedUnit,
          itemType: this.itemForm.itemType,
          baseUnitCost: Number(this.itemForm.baseUnitCost) || 0,
          currentStock: Number(this.itemForm.currentStock) || 0,
          minStock: Number(this.itemForm.minStock) || 0,
          isActive: this.itemForm.isActive,
          ...(shouldIncludeTarget
            ? {
                catalogTarget: this.itemForm.catalogTarget,
                catalogCategoryId: this.itemForm.catalogCategoryId || null,
                catalogSalePrice:
                  this.itemForm.catalogTarget === 'DIRECT_SELLABLE'
                    ? Number(this.itemForm.catalogSalePrice) || 0
                    : null,
              }
            : {}),
        } satisfies CreateInventoryItemRequest);

    obs$.subscribe({
      next: (saved) => {
        this.isSavingItem.set(false);
        this.closeItemModal();
        this.notificationService?.success(
          `Ítem "${saved.name}" (${saved.code}) ${editId ? 'actualizado' : 'creado'} correctamente.`
        );
        this.inventoryService.loadItems({ branchId: branchId ?? undefined }).subscribe({ error: () => undefined });
      },
      error: (err) => {
        this.isSavingItem.set(false);
        this.itemFormError.set(
          err?.problemDetail?.detail ||
            err?.error?.detail ||
            'No se pudo guardar el ítem de inventario.'
        );
      },
    });
  }

  // ---------------------------------------------------------------------------
  // Tab 2: Carga Múltiple en Lote / Factura
  // ---------------------------------------------------------------------------

  addBatchLine(): void {
    this.batchLines.update((lines) => [...lines, this.createEmptyBatchLine()]);
  }

  removeBatchLine(rowId: string): void {
    this.batchLines.update((lines) => {
      if (lines.length <= 1) {
        return [this.createEmptyBatchLine()];
      }
      return lines.filter((l) => l.rowId !== rowId);
    });
  }

  resetBatchForm(): void {
    this.batchDocumentType.set('INVOICE');
    this.batchDocumentNumber.set('');
    this.batchSupplierName.set('');
    this.batchNotes.set('');
    this.batchLines.set([this.createEmptyBatchLine()]);
    this.batchFormError.set(null);
  }

  onBatchLineSelectItem(rowId: string, itemId: string): void {
    const selected = this.inventoryService
      .inventoryItems()
      .find((item) => item.id === itemId);

    this.batchLines.update((lines) =>
      lines.map((line) => {
        if (line.rowId !== rowId) return line;
        if (!selected) {
          return {
            ...line,
            inventoryItemId: '',
            itemCode: '',
            skuInput: '',
            itemName: '',
            unit: '',
          };
        }
        const shouldPrefillCost =
          line.totalCost === 0 && line.unitCost === 0 && (selected.baseUnitCost || 0) > 0;
        const nextUnitCost = shouldPrefillCost ? Number(selected.baseUnitCost) : line.unitCost;
        const nextTotalCost = shouldPrefillCost
          ? Number((line.quantity * nextUnitCost).toFixed(2))
          : line.totalCost;

        return {
          ...line,
          inventoryItemId: selected.id,
          itemCode: selected.code,
          skuInput: selected.code,
          itemName: selected.name,
          unit: selected.unit,
          unitCost: nextUnitCost,
          totalCost: nextTotalCost,
          lastEditedCostField: shouldPrefillCost ? 'unit' : line.lastEditedCostField,
        };
      })
    );
  }

  onBatchLineSkuInput(rowId: string, rawCode: string): void {
    const normalized = (rawCode || '').trim().toLowerCase();
    const matched = normalized
      ? this.activeInventoryItems().find(
          (item) => item.code.toLowerCase() === normalized
        )
      : undefined;

    this.batchLines.update((lines) =>
      lines.map((line) => {
        if (line.rowId !== rowId) return line;
        if (matched) {
          const shouldPrefillCost =
            line.totalCost === 0 && line.unitCost === 0 && (matched.baseUnitCost || 0) > 0;
          const nextUnitCost = shouldPrefillCost ? Number(matched.baseUnitCost) : line.unitCost;
          const nextTotalCost = shouldPrefillCost
            ? Number((line.quantity * nextUnitCost).toFixed(2))
            : line.totalCost;

          return {
            ...line,
            skuInput: rawCode,
            inventoryItemId: matched.id,
            itemCode: matched.code,
            itemName: matched.name,
            unit: matched.unit,
            unitCost: nextUnitCost,
            totalCost: nextTotalCost,
            lastEditedCostField: shouldPrefillCost ? 'unit' : line.lastEditedCostField,
          };
        }

        return {
          ...line,
          skuInput: rawCode,
          inventoryItemId: '',
          itemCode: rawCode.trim(),
          itemName: '',
          unit: '',
        };
      })
    );
  }

  onBatchLineQuantityChange(rowId: string, rawQuantity: number | string): void {
    const qty = Math.max(0, Number(rawQuantity) || 0);
    this.batchLines.update((lines) =>
      lines.map((line) => {
        if (line.rowId !== rowId) return line;
        if (line.lastEditedCostField === 'total') {
          const recalculatedUnit =
            qty > 0 ? Number((line.totalCost / qty).toFixed(4)) : 0;
          return {
            ...line,
            quantity: qty,
            unitCost: recalculatedUnit,
          };
        }
        const recalculatedTotal = Number((qty * line.unitCost).toFixed(2));
        return {
          ...line,
          quantity: qty,
          totalCost: recalculatedTotal,
        };
      })
    );
  }

  onBatchLineTotalCostChange(rowId: string, rawTotal: number | string): void {
    const cleanTotal = Math.max(0, Number(rawTotal) || 0);
    this.batchLines.update((lines) =>
      lines.map((line) => {
        if (line.rowId !== rowId) return line;
        const unitCost =
          line.quantity > 0 ? Number((cleanTotal / line.quantity).toFixed(4)) : 0;
        return {
          ...line,
          totalCost: cleanTotal,
          unitCost,
          lastEditedCostField: 'total',
        };
      })
    );
  }

  onBatchLineUnitCostChange(rowId: string, rawUnitCost: number | string): void {
    const cleanUnit = Math.max(0, Number(rawUnitCost) || 0);
    this.batchLines.update((lines) =>
      lines.map((line) => {
        if (line.rowId !== rowId) return line;
        const totalCost = Number((line.quantity * cleanUnit).toFixed(2));
        return {
          ...line,
          unitCost: cleanUnit,
          totalCost,
          lastEditedCostField: 'unit',
        };
      })
    );
  }

  onBatchLineCatalogTargetChange(rowId: string, target: CatalogTargetMode): void {
    const defaultCat = this.catalogCategories()[0]?.id || '';
    this.batchLines.update((lines) =>
      lines.map((line) =>
        line.rowId === rowId
          ? {
              ...line,
              catalogTarget: target || 'INVENTORY_ONLY',
              catalogCategoryId: line.catalogCategoryId || defaultCat,
            }
          : line
      )
    );
  }

  onBatchLineCatalogCategoryChange(rowId: string, categoryId: string): void {
    this.batchLines.update((lines) =>
      lines.map((line) => (line.rowId === rowId ? { ...line, catalogCategoryId: categoryId } : line))
    );
  }

  onBatchLineCatalogSalePriceChange(rowId: string, rawPrice: number | string): void {
    const cleanPrice = Math.max(0, Number(rawPrice) || 0);
    this.batchLines.update((lines) =>
      lines.map((line) => (line.rowId === rowId ? { ...line, catalogSalePrice: cleanPrice } : line))
    );
  }

  submitBatchLoad(): void {
    this.batchFormError.set(null);
    this.inventoryService.clearAlerts();

    const docType = this.batchDocumentType().trim();
    if (!docType) {
      this.batchFormError.set('El tipo de documento es obligatorio.');
      return;
    }

    const lines = this.batchLines();
    if (lines.length === 0) {
      this.batchFormError.set('Debe incluir al menos una línea de ítem en la carga.');
      return;
    }

    for (let i = 0; i < lines.length; i++) {
      const line = lines[i];
      if (!line.inventoryItemId && !line.itemCode.trim()) {
        this.batchFormError.set(
          `La línea #${i + 1} requiere seleccionar un ítem o ingresar un código SKU válido.`
        );
        return;
      }
      if (line.skuInput.trim() && !line.inventoryItemId && !line.itemCode.trim()) {
        this.batchFormError.set(
          `La línea #${i + 1} contiene un código SKU no reconocido.`
        );
        return;
      }
      if (Number(line.quantity) <= 0) {
        this.batchFormError.set(
          `La cantidad en la línea #${i + 1} (${line.itemCode || 'ítem'}) debe ser mayor a 0.`
        );
        return;
      }
      if (Number(line.totalCost) < 0 || Number(line.unitCost) < 0) {
        this.batchFormError.set(
          `Los costos en la línea #${i + 1} no pueden ser negativos.`
        );
        return;
      }
    }

    const branchId = this.activeBranchId();
    const payload: CreateInventoryBatchLoadRequest = {
      branchId: branchId ?? null,
      documentType: docType,
      documentNumber: this.batchDocumentNumber().trim() || null,
      supplierName: this.batchSupplierName().trim() || null,
      notes: this.batchNotes().trim() || null,
      items: lines.map((line) => ({
        inventoryItemId: line.inventoryItemId || null,
        itemCode: line.itemCode || null,
        quantity: Number(line.quantity),
        ...(line.lastEditedCostField === 'total'
          ? { totalCost: Number(line.totalCost) }
          : { unitCost: Number(line.unitCost) }),
        ...(this.hasCatalogAccess() && line.catalogTarget !== 'INVENTORY_ONLY'
          ? {
              catalogTarget: line.catalogTarget,
              catalogCategoryId: line.catalogCategoryId || null,
              catalogSalePrice:
                line.catalogTarget === 'DIRECT_SELLABLE' ? Number(line.catalogSalePrice) || 0 : null,
            }
          : {}),
      })),
    };

    this.isSubmittingBatch.set(true);
    this.inventoryService.createBatchLoad(payload, branchId ?? undefined).subscribe({
      next: (created) => {
        this.isSubmittingBatch.set(false);
        this.resetBatchForm();
        this.notificationService?.success(
          `Carga múltiple registrada: ${created.itemCount} ítems por Bs. ${created.totalAmount.toFixed(2)}.`
        );
        this.refresh();
      },
      error: (err) => {
        this.isSubmittingBatch.set(false);
        this.batchFormError.set(
          err?.problemDetail?.detail ||
            err?.error?.detail ||
            'No se pudo procesar la carga múltiple en lote.'
        );
      },
    });
  }

  // ---------------------------------------------------------------------------
  // Tab 3: Bitácora de Cargas
  // ---------------------------------------------------------------------------

  loadBatchLoadsHistory(page = 0): void {
    this.batchHistoryPage.set(Math.max(0, page));
    const branchId = this.activeBranchId() ?? undefined;
    this.inventoryService
      .loadBatchLoads({
        branchId,
        documentType: this.batchHistoryDocType() || undefined,
        search: this.batchHistorySearch().trim() || undefined,
        page: this.batchHistoryPage(),
        size: 20,
      })
      .subscribe({ error: () => undefined });
  }

  openBatchDetail(batch: InventoryBatchLoadDto): void {
    this.closeAllDrawers();
    this.selectedBatchDetail.set(batch);
    this.showBatchDetailModal.set(true);
    this.isLoadingBatchDetail.set(true);
    this.inventoryService.getBatchLoadById(batch.id).subscribe({
      next: (detail) => {
        this.selectedBatchDetail.set(detail);
        this.isLoadingBatchDetail.set(false);
      },
      error: () => {
        this.isLoadingBatchDetail.set(false);
      },
    });
  }

  closeBatchDetailModal(): void {
    this.showBatchDetailModal.set(false);
    this.selectedBatchDetail.set(null);
  }

  // ---------------------------------------------------------------------------
  // Ajuste Rápido y Stock Inicial (Legacy + Items Agnósticos)
  // ---------------------------------------------------------------------------

  openQuickAdjustForItem(item: InventoryItemDto): void {
    const matchedStock = this.findLinkedStockBalance(item);
    if (matchedStock) {
      this.openAdjustModal(matchedStock);
      return;
    }

    this.closeAllDrawers();
    this.adjustingItem.set(null);
    this.adjustingInventoryItem.set(item);
    this.newQuantity.set(Number(item.currentStock ?? 0));
    this.newUnitCost.set(Number(item.baseUnitCost ?? 0));
    this.adjustTotalCost.set(
      Number(((item.currentStock ?? 0) * (item.baseUnitCost ?? 0)).toFixed(2))
    );
    this.adjustReason.set('Conteo físico de inventario');
    this.showAdjustModal.set(true);
  }

  findLinkedStockBalance(item: InventoryItemDto): StockBalanceDto | undefined {
    const normalizedName = item.name.trim().toLowerCase();
    const normalizedUnit = item.unit.trim().toUpperCase();
    return this.inventoryService
      .stockList()
      .find(
        (s) =>
          s.ingredientName.trim().toLowerCase() === normalizedName &&
          s.unitOfMeasure.trim().toUpperCase() === normalizedUnit
      );
  }

  openInitialStockModalForIngredient(item: StockBalanceDto): void {
    this.openInitialStockModal(item);
  }

  openInitialStockModal(item?: StockBalanceDto): void {
    this.closeAllDrawers();
    if (item) {
      this.initialIngredientId.set(item.ingredientId);
      const qty = item.currentQuantity > 0 ? item.currentQuantity : 10;
      const cost = item.averageUnitCost > 0 ? item.averageUnitCost : 0;
      this.initialQuantity.set(qty);
      this.initialUnitCost.set(cost);
      this.initialTotalCost.set(Number((qty * cost).toFixed(2)));
    } else {
      const candidates = this.uninitializedStock();
      const first = candidates[0] || this.filteredStock()[0];
      this.initialIngredientId.set(first ? first.ingredientId : '');
      this.initialQuantity.set(10);
      this.initialUnitCost.set(0);
      this.initialTotalCost.set(0);
    }
    this.showInitialStockModal.set(true);
  }

  onInitialTotalCostChange(totalCost: number): void {
    const cleanTotal = Math.max(0, Number(totalCost) || 0);
    this.initialTotalCost.set(cleanTotal);
    const qty = this.initialQuantity();
    if (qty > 0) {
      this.initialUnitCost.set(Number((cleanTotal / qty).toFixed(4)));
    }
  }

  onInitialQuantityOrUnitCostChange(): void {
    const qty = Math.max(0, Number(this.initialQuantity()) || 0);
    const cost = Math.max(0, Number(this.initialUnitCost()) || 0);
    this.initialTotalCost.set(Number((qty * cost).toFixed(2)));
  }

  closeInitialStockModal(): void {
    this.showInitialStockModal.set(false);
  }

  confirmInitialStock(): void {
    const ingId = this.initialIngredientId();
    if (!ingId) return;

    this.isSubmitting.set(true);
    const branchId = this.activeBranchId() ?? undefined;

    this.inventoryService
      .registerInitialStock(
        {
          ingredientId: ingId,
          quantity: this.initialQuantity(),
          unitCost: this.initialUnitCost(),
        },
        branchId
      )
      .subscribe({
        next: () => {
          this.isSubmitting.set(false);
          this.closeInitialStockModal();
          this.refresh();
        },
        error: () => {
          this.isSubmitting.set(false);
        },
      });
  }

  openAdjustModal(item: StockBalanceDto): void {
    this.closeAllDrawers();
    this.adjustingInventoryItem.set(null);
    this.adjustingItem.set(item);
    this.newQuantity.set(item.currentQuantity);
    this.newUnitCost.set(item.averageUnitCost);
    this.adjustTotalCost.set(Number((item.currentQuantity * item.averageUnitCost).toFixed(2)));
    this.adjustReason.set('Conteo físico de inventario');
    this.showAdjustModal.set(true);
  }

  onAdjustTotalCostChange(totalCost: number): void {
    const cleanTotal = Math.max(0, Number(totalCost) || 0);
    this.adjustTotalCost.set(cleanTotal);
    const qty = this.newQuantity();
    if (qty > 0) {
      this.newUnitCost.set(Number((cleanTotal / qty).toFixed(4)));
    }
  }

  onAdjustQuantityOrUnitCostChange(): void {
    const qty = Math.max(0, Number(this.newQuantity()) || 0);
    const cost = Math.max(0, Number(this.newUnitCost()) || 0);
    this.adjustTotalCost.set(Number((qty * cost).toFixed(2)));
  }

  closeAdjustModal(): void {
    this.showAdjustModal.set(false);
    this.adjustingItem.set(null);
    this.adjustingInventoryItem.set(null);
  }

  confirmAdjustment(): void {
    const stockItem = this.adjustingItem();
    const invItem = this.adjustingInventoryItem();
    const branchId = this.activeBranchId() ?? undefined;

    if (stockItem) {
      this.isSubmitting.set(true);
      this.inventoryService
        .adjustStock(
          {
            ingredientId: stockItem.ingredientId,
            newQuantity: this.newQuantity(),
            unitCost: this.newUnitCost(),
            reason: this.adjustReason(),
          },
          branchId
        )
        .subscribe({
          next: () => {
            this.isSubmitting.set(false);
            this.closeAdjustModal();
            this.refresh();
          },
          error: () => {
            this.isSubmitting.set(false);
          },
        });
      return;
    }

    if (invItem) {
      this.isSubmitting.set(true);
      this.inventoryService
        .updateItem(invItem.id, {
          branchId: invItem.branchId ?? branchId ?? null,
          code: invItem.code,
          name: invItem.name,
          unit: invItem.unit,
          itemType: invItem.itemType,
          baseUnitCost: Number(this.newUnitCost()) || 0,
          currentStock: Number(this.newQuantity()) || 0,
          minStock: invItem.minStock,
          isActive: invItem.isActive,
        })
        .subscribe({
          next: () => {
            this.isSubmitting.set(false);
            this.closeAdjustModal();
            this.refresh();
          },
          error: () => {
            this.isSubmitting.set(false);
          },
        });
    }
  }

  getMovementBadgeClass(type: string): string {
    switch (type) {
      case 'SALE_OUT':
      case 'SALE_CONSUMPTION':
        return 'bg-lighterror text-error border-error/20';
      case 'INITIAL_INVENTORY':
      case 'INITIAL_STOCK':
      case 'PURCHASE_IN':
      case 'TRANSFER_IN':
      case 'CANCELLATION_REVERSAL':
        return 'bg-lightsuccess text-success border-success/20';
      case 'PHYSICAL_COUNT_ADJUSTMENT':
        return 'bg-lightprimary text-primary border-primary/20';
      case 'WASTE_ADJUSTMENT':
      case 'TRANSFER_OUT':
        return 'bg-lightwarning text-warning border-warning/20';
      default:
        return 'bg-lightgray text-bodytext border-border';
    }
  }

  getMovementLabel(type: string): string {
    switch (type) {
      case 'SALE_OUT':
      case 'SALE_CONSUMPTION':
        return 'Venta / Receta';
      case 'INITIAL_INVENTORY':
      case 'INITIAL_STOCK':
        return 'Stock Inicial / Apertura';
      case 'PURCHASE_IN':
        return 'Compra / Carga Lote';
      case 'PHYSICAL_COUNT_ADJUSTMENT':
        return 'Ajuste Físico';
      case 'WASTE_ADJUSTMENT':
        return 'Merma / Pérdida';
      case 'TRANSFER_IN':
        return 'Traspaso Entrada';
      case 'TRANSFER_OUT':
        return 'Traspaso Salida';
      case 'CANCELLATION_REVERSAL':
        return 'Reversión Anulación';
      default:
        return type;
    }
  }

  openItemLifecycleAction(item: InventoryItemDto, action: LifecycleAction): void {
    this.inventoryService.clearAlerts();
    this.pendingLifecycleItem.set({ item, action });
    this.lifecycleImpact.set(null);
    this.showLifecycleModal.set(true);
    this.isLoadingLifecycleImpact.set(true);

    this.inventoryService.getItemLifecycleImpact(item.id, action).subscribe({
      next: (impact) => {
        this.isLoadingLifecycleImpact.set(false);
        this.lifecycleImpact.set(impact);
      },
      error: () => {
        this.isLoadingLifecycleImpact.set(false);
        this.closeLifecycleModal();
      },
    });
  }

  closeLifecycleModal(): void {
    this.showLifecycleModal.set(false);
    this.lifecycleImpact.set(null);
    this.pendingLifecycleItem.set(null);
    this.isLoadingLifecycleImpact.set(false);
  }

  onLifecycleConfirm(request: LifecycleExecutionRequest): void {
    const target = this.pendingLifecycleItem();
    if (!target) return;

    this.isSubmitting.set(true);
    if (target.action === 'DISABLE') {
      this.inventoryService
        .updateItemStatus(target.item.id, {
          isActive: false,
          execution: request,
        })
        .subscribe({
          next: () => {
            this.isSubmitting.set(false);
            this.closeLifecycleModal();
            this.refresh();
          },
          error: () => {
            this.isSubmitting.set(false);
          },
        });
      return;
    }

    this.inventoryService.deleteItem(target.item.id, request).subscribe({
      next: () => {
        this.isSubmitting.set(false);
        this.closeLifecycleModal();
        this.refresh();
      },
      error: () => {
        this.isSubmitting.set(false);
      },
    });
  }

  reactivateInventoryItem(item: InventoryItemDto): void {
    this.inventoryService
      .updateItemStatus(item.id, { isActive: true })
      .subscribe({
        next: () => this.refresh(),
      });
  }

  private createEmptyItemForm() {
    return {
      code: '',
      name: '',
      unit: 'UNIT',
      itemType: 'RAW' as InventoryItemType,
      baseUnitCost: 0,
      currentStock: 0,
      minStock: 0,
      isActive: true,
      catalogTarget: 'INVENTORY_ONLY' as CatalogTargetMode,
      catalogCategoryId: this.catalogCategories()[0]?.id || '',
      catalogSalePrice: 0,
    };
  }

  private createEmptyBatchLine(): BatchLoadLineDraft {
    const rowId = `batch-row-${this.batchRowCounter++}`;
    return {
      rowId,
      skuInput: '',
      inventoryItemId: '',
      itemCode: '',
      itemName: '',
      unit: '',
      quantity: 1,
      totalCost: 0,
      unitCost: 0,
      lastEditedCostField: 'total',
      catalogTarget: 'INVENTORY_ONLY',
      catalogCategoryId: this.catalogCategories()[0]?.id || '',
      catalogSalePrice: 0,
    };
  }
}
