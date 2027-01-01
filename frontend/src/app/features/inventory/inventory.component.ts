import { CommonModule } from '@angular/common';
import {
  Component,
  OnInit,
  computed,
  effect,
  inject,
  signal,
  viewChild,
} from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { AuthService } from '../../core/services/auth.service';
import { BranchContextService } from '../../core/services/branch-context.service';
import { CatalogService } from '../../core/services/catalog.service';
import { InventoryService } from '../../core/services/inventory.service';
import { NavigationRegistryService } from '../../core/services/navigation-registry.service';
import { VerticalProfileService } from '../../core/services/vertical-profile.service';
import { CategoryDto } from '../../core/models/catalog.models';
import { InventoryItemDto } from '../../core/models/inventory.models';
import {
  ButtonComponent,
  IconComponent,
  ModuleContextChipsComponent,
  ModuleContextExtension,
  ModuleContextTab,
  PageWrapperComponent,
  SolarIconName,
} from '../../shared/components/ui';
import { InventoryBulkOnboardingComponent } from './components/inventory-bulk-onboarding.component';
import { InventoryCountsTabComponent } from './components/inventory-counts-tab.component';
import { InventoryKardexTabComponent } from './components/inventory-kardex-tab.component';
import { InventoryPendingDeductionsComponent } from './components/inventory-pending-deductions.component';
import { InventoryPurchasesTabComponent } from './components/inventory-purchases-tab.component';
import { InventoryStockTabComponent } from './components/inventory-stock-tab.component';
import { InventoryWarehousesTabComponent } from './components/inventory-warehouses-tab.component';
import { InventoryCatalogSyncComponent } from '../../shared/components/inventory-catalog-sync/inventory-catalog-sync.component';

export type InventoryTab = 'stock' | 'batch-load' | 'counts' | 'kardex' | 'warehouses';

@Component({
  selector: 'app-inventory',
  standalone: true,
  imports: [
    CommonModule,
    PageWrapperComponent,
    ButtonComponent,
    IconComponent,
    ModuleContextChipsComponent,
    InventoryStockTabComponent,
    InventoryBulkOnboardingComponent,
    InventoryPurchasesTabComponent,
    InventoryCountsTabComponent,
    InventoryKardexTabComponent,
    InventoryPendingDeductionsComponent,
    InventoryCatalogSyncComponent,
    InventoryWarehousesTabComponent,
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
  private readonly route = inject(ActivatedRoute, { optional: true });

  readonly stockTabRef = viewChild(InventoryStockTabComponent);
  readonly kardexTabRef = viewChild(InventoryKardexTabComponent);

  readonly catalogCategories = signal<CategoryDto[]>([]);
  readonly activeTab = signal<InventoryTab>('stock');
  readonly replenishCounterId = signal<string | null>(null);
  readonly showBulkOnboarding = signal<boolean>(false);
  readonly showCatalogSync = signal<boolean>(false);
  readonly showPurchaseHistory = signal<boolean>(false);
  readonly showCountHistory = signal<boolean>(false);
  readonly showPendingDeductions = signal<boolean>(false);
  /** Ventas sin descontar que agotaron sus reintentos. */
  readonly pendingDeductionsAlert = signal<number>(0);
  readonly pendingDeductionsRef = viewChild(InventoryPendingDeductionsComponent);
  readonly warehousesTabRef = viewChild(InventoryWarehousesTabComponent);
  readonly canTransferStock = computed(() => this.authService.hasPermission('inventory:transfer'));
  readonly canManageWarehouses = computed(() => this.authService.hasPermission('inventory:warehouses_manage'));

  private readonly pendingWriteOffItem = signal<InventoryItemDto | null>(null);
  private readonly pendingCreateItem = signal<boolean>(false);
  private lastLoadedBranchId: string | null | undefined = undefined;

  readonly canDeleteInventory = computed<boolean>(() => {
    const user = this.authService.currentUser();
    if (!user) return true;
    return (
      user.role === 'ADMIN_TENANT' ||
      user.role === 'SUPERADMIN' ||
      this.authService.hasPermission('inventory:delete')
    );
  });

  readonly hasCatalogAccess = computed<boolean>(() => {
    const svc = this.verticalProfileService;
    const profileLoaded = !!svc?.profile?.()?.effectiveProgramCodes;
    const hasProgram =
      svc && typeof svc.hasProgram === 'function' ? svc.hasProgram('CATALOG_ITEMS') : true;
    if (profileLoaded && !hasProgram) {
      return false;
    }
    const user = this.authService.currentUser();
    if (!user) return true;
    if (['ADMIN_TENANT', 'BRANCH_MANAGER', 'SUPERADMIN'].includes(user.role || '')) {
      return hasProgram;
    }
    return (
      hasProgram &&
      (typeof this.authService.hasPrivilege === 'function'
        ? this.authService.hasPrivilege(['catalog:write', 'catalog:read'])
        : true)
    );
  });

  readonly tenantId = computed<string>(
    () => this.authService.currentUser()?.tenantId || 'default-tenant'
  );

  readonly activeBranchId = computed<string>(
    () =>
      this.branchContextService.activeBranchId() ||
      this.authService.currentUser()?.branchId ||
      ''
  );

  readonly kpiTotalCount = computed<number>(() => {
    const itemsLen = this.inventoryService.inventoryItems().length;
    return itemsLen > 0 ? itemsLen : this.inventoryService.stockList().length;
  });

  private readonly defaultInventoryTabs: { key: InventoryTab; label: string }[] = [
    { key: 'stock', label: 'Stock y Artículos' },
    { key: 'batch-load', label: 'Compras y Lotes' },
    { key: 'counts', label: 'Conteo Físico' },
    { key: 'kardex', label: 'Kardex y Bajas' },
    { key: 'warehouses', label: 'Almacenes y Mostradores' },
  ];

  readonly visibleTabs = computed<ModuleContextTab[]>(() => {
    const reg = this.navigationRegistry;
    let source = this.defaultInventoryTabs;
    if (reg && typeof reg.getModuleTabs === 'function') {
      const dynamicTabs = reg
        .getModuleTabs('/inventory')
        .filter((t) => this.isValidInventoryTab(t.tabKey))
        .map((t) => ({ key: t.tabKey as InventoryTab, label: t.label }));
      if (dynamicTabs.length > 0) {
        source = dynamicTabs;
      }
    }
    return source.map((t) => ({
      key: t.key,
      label: t.label,
      icon: this.getTabIcon(t.key),
      badge: this.getTabBadge(t.key),
      testId: `tab-${t.key}`,
    }));
  });

  readonly activeExtension = computed<ModuleContextExtension | null>(() => {
    if (this.activeTab() === 'stock' && this.showCatalogSync()) {
      return {
        label: 'Sincronizar con Catálogo',
        backLabel: 'Volver a Stock y Artículos',
        badge: 'Comparar',
        testId: 'extension-catalog-sync',
      };
    }
    if (this.activeTab() === 'stock' && this.showBulkOnboarding()) {
      return {
        label: 'Importador de Catálogo Inicial (.xlsx)',
        backLabel: 'Volver a Stock y Artículos',
        badge: 'Carga Masiva',
        testId: 'extension-bulk-onboarding',
      };
    }
    if (this.activeTab() === 'batch-load' && this.showPurchaseHistory()) {
      return {
        label: 'Historial de Recepciones',
        backLabel: 'Volver a Compras y Lotes',
        badge: 'Bitácora',
        testId: 'extension-purchase-history',
      };
    }
    if (this.activeTab() === 'counts' && this.showCountHistory()) {
      return {
        label: 'Historial de Conteos Físicos',
        backLabel: 'Volver a Conteo Físico',
        badge: 'Auditoría',
        testId: 'extension-count-history',
      };
    }
    if (this.activeTab() === 'kardex' && this.showPendingDeductions()) {
      return {
        label: 'Ventas sin descontar',
        backLabel: 'Volver a Kardex y Bajas',
        testId: 'extension-pending-deductions',
      };
    }
    const openedPlace = this.activeTab() === 'warehouses' ? this.warehousesTabRef()?.openedPlace() : null;
    if (openedPlace) {
      return {
        label: openedPlace.name,
        backLabel: 'Volver a Almacenes y Mostradores',
        testId: 'extension-warehouse',
      };
    }
    return null;
  });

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
      if (tabs.length > 0 && !tabs.some((t) => t.key === this.activeTab())) {
        this.activeTab.set(tabs[0].key as InventoryTab);
      }
    });

    effect(() => {
      const pendingItem = this.pendingWriteOffItem();
      const kardexRef = this.kardexTabRef();
      if (pendingItem && this.activeTab() === 'kardex' && kardexRef) {
        kardexRef.openDrawer(pendingItem);
        this.pendingWriteOffItem.set(null);
      }
    });

    effect(() => {
      const wantsCreate = this.pendingCreateItem();
      const stockRef = this.stockTabRef();
      if (wantsCreate && this.activeTab() === 'stock' && !this.showBulkOnboarding() && stockRef) {
        stockRef.openCreateItem();
        this.pendingCreateItem.set(false);
      }
    });
  }

  ngOnInit(): void {
    this.route?.queryParamMap?.subscribe((params) => {
      const rawTab = params.get('tab');
      this.replenishCounterId.set(params.get('replenish'));
      if (rawTab === 'batch-history') {
        this.activeTab.set('batch-load');
        this.showPurchaseHistory.set(true);
        this.showBulkOnboarding.set(false);
        this.showCountHistory.set(false);
    this.showPendingDeductions.set(false);
      } else if (rawTab && this.isValidInventoryTab(rawTab)) {
        this.setTab(rawTab);
      }
    });
    this.loadCatalogCategoriesIfAllowed();
    this.refresh();
  }

  getTabIcon(tabKey: InventoryTab): SolarIconName {
    switch (tabKey) {
      case 'stock':
        return 'box-minimalistic';
      case 'batch-load':
        return 'receipt-list';
      case 'counts':
        return 'clipboard-list';
      case 'kardex':
        return 'refresh';
      case 'warehouses':
        return 'box-minimalistic';
    }
  }

  getTabBadge(tabKey: InventoryTab): number | null {
    switch (tabKey) {
      case 'stock':
        return this.kpiTotalCount() || null;
      case 'kardex':
        return this.inventoryService.kardexMovements().length || null;
      default:
        return null;
    }
  }

  onTabChange(key: string): void {
    if (this.isValidInventoryTab(key)) {
      this.setTab(key);
    }
  }

  setTab(tab: InventoryTab): void {
    this.activeTab.set(tab);
    this.showBulkOnboarding.set(false);
    this.showCatalogSync.set(false);
    this.showPurchaseHistory.set(false);
    this.showCountHistory.set(false);
    this.showPendingDeductions.set(false);
    this.inventoryService.clearMessages();
  }

  exitActiveExtension(): void {
    this.showBulkOnboarding.set(false);
    this.showCatalogSync.set(false);
    this.showPurchaseHistory.set(false);
    this.showCountHistory.set(false);
    this.showPendingDeductions.set(false);
    this.warehousesTabRef()?.closePlace();
  }

  openBulkOnboarding(): void {
    this.activeTab.set('stock');
    this.showBulkOnboarding.set(true);
    this.showCatalogSync.set(false);
    this.showPurchaseHistory.set(false);
    this.showCountHistory.set(false);
    this.showPendingDeductions.set(false);
  }

  openCatalogSync(): void {
    this.activeTab.set('stock');
    this.showCatalogSync.set(true);
    this.showBulkOnboarding.set(false);
    this.showPurchaseHistory.set(false);
    this.showCountHistory.set(false);
    this.showPendingDeductions.set(false);
  }

  openPurchaseHistory(): void {
    this.activeTab.set('batch-load');
    this.showPurchaseHistory.set(true);
    this.showBulkOnboarding.set(false);
    this.showCountHistory.set(false);
    this.showPendingDeductions.set(false);
  }

  openCountHistory(): void {
    this.activeTab.set('counts');
    this.showCountHistory.set(true);
    this.showPendingDeductions.set(false);
    this.showBulkOnboarding.set(false);
    this.showPurchaseHistory.set(false);
  }

  openPendingDeductions(): void {
    this.setTab('kardex');
    this.showPendingDeductions.set(true);
  }

  triggerNewItem(): void {
    const ref = this.stockTabRef();
    if (ref && this.activeTab() === 'stock' && !this.showBulkOnboarding()) {
      ref.openCreateItem();
      return;
    }
    this.activeTab.set('stock');
    this.showBulkOnboarding.set(false);
    this.pendingCreateItem.set(true);
  }

  triggerNewAdjustment(): void {
    const ref = this.kardexTabRef();
    if (ref && this.activeTab() === 'kardex') {
      ref.openDrawer();
      return;
    }
    this.setTab('kardex');
  }

  onRequestWriteOff(item: InventoryItemDto): void {
    this.activeTab.set('kardex');
    this.showBulkOnboarding.set(false);
    this.showPurchaseHistory.set(false);
    this.showCountHistory.set(false);
    this.showPendingDeductions.set(false);
    const ref = this.kardexTabRef();
    if (ref) {
      ref.openDrawer(item);
    } else {
      this.pendingWriteOffItem.set(item);
    }
  }

  onRequestCreateItem(): void {
    this.triggerNewItem();
  }

  onBulkOnboardingCompleted(): void {
    this.showBulkOnboarding.set(false);
    this.refresh();
  }

  onOperationCompleted(): void {
    this.refresh();
  }

  refresh(): void {
    const branchId = this.activeBranchId() || undefined;
    this.lastLoadedBranchId = this.activeBranchId();
    this.inventoryService.loadCategories().subscribe({ error: () => undefined });
    this.inventoryService.loadItems({ branchId }).subscribe({ error: () => undefined });
    this.inventoryService.loadStock(branchId).subscribe({ error: () => undefined });
    this.inventoryService.loadLots({ branchId }).subscribe({ error: () => undefined });
    this.inventoryService.loadKardex(branchId).subscribe({ error: () => undefined });
    this.pendingDeductionsRef()?.load(0);
    this.loadPendingDeductionsAlert(branchId);
  }

  private loadPendingDeductionsAlert(branchId: string | undefined): void {
    this.pendingDeductionsAlert.set(0);
    if (!branchId) return;
    this.inventoryService.getPendingDeductions(branchId, 'NEEDS_ATTENTION', 0, 1).subscribe({
      next: ({ total }) => {
        if (branchId === this.activeBranchId()) this.pendingDeductionsAlert.set(total);
      },
      error: () => undefined,
    });
  }

  private loadCatalogCategoriesIfAllowed(): void {
    if (
      !this.hasCatalogAccess() ||
      !this.catalogService ||
      typeof this.catalogService.getCategories !== 'function'
    ) {
      this.catalogCategories.set([]);
      return;
    }
    this.catalogService.getCategories().subscribe({
      next: (cats) => this.catalogCategories.set(cats || []),
      error: () => this.catalogCategories.set([]),
    });
  }

  private isValidInventoryTab(tab: string): tab is InventoryTab {
    return ['stock', 'batch-load', 'counts', 'kardex', 'warehouses'].includes(tab);
  }
}
