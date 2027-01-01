import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ActivatedRoute, convertToParamMap } from '@angular/router';
import { BehaviorSubject, of } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { APP_DATABASE } from '../../core/repositories/app-database.token';
import { AuthService } from '../../core/services/auth.service';
import { BranchContextService } from '../../core/services/branch-context.service';
import { InventoryService } from '../../core/services/inventory.service';
import {
  InventoryBatchLoadDto,
  InventoryCategoryDto,
  InventoryCountSessionDto,
  InventoryItemDto,
  InventoryLotDto,
  KardexMovementDto,
  PendingDeductionDto,
  PendingDeductionStatus,
  StockBalanceDto,
} from '../../core/models/inventory.models';
import { InventoryComponent } from './inventory.component';

const mockCategories: InventoryCategoryDto[] = [
  {
    id: 'cat-10',
    code: '10',
    name: 'Mercadería para Reventa',
    materializedPath: '10',
    defaultItemNature: 'MERCHANDISE',
    effectiveItemNature: 'MERCHANDISE',
    effectiveTrackLots: false,
    effectiveTrackExpiration: false,
    effectiveExpiryAlertDays: 30,
    depth: 0,
    sortOrder: 1,
    isActive: true,
  },
  {
    id: 'cat-10-01',
    parentId: 'cat-10',
    code: '10.01',
    name: 'Suplementos',
    materializedPath: '10/10.01',
    defaultItemNature: 'MERCHANDISE',
    effectiveItemNature: 'MERCHANDISE',
    effectiveTrackLots: true,
    effectiveTrackExpiration: true,
    effectiveExpiryAlertDays: 30,
    depth: 1,
    sortOrder: 2,
    isActive: true,
  },
  {
    id: 'cat-20',
    code: '20',
    name: 'Insumos y Materias Primas',
    materializedPath: '20',
    defaultItemNature: 'RAW_MATERIAL',
    effectiveItemNature: 'RAW_MATERIAL',
    effectiveTrackLots: false,
    effectiveTrackExpiration: false,
    effectiveExpiryAlertDays: 30,
    depth: 0,
    sortOrder: 3,
    isActive: true,
  },
];

const mockItems: InventoryItemDto[] = [
  {
    id: 'item-1',
    code: 'SUP-001',
    name: 'Proteína Whey 2lb',
    barcode: '7771234567890',
    categoryId: 'cat-10-01',
    categoryName: 'Suplementos',
    unit: 'UNIT',
    itemType: 'FINISHED_GOOD',
    itemNature: 'MERCHANDISE',
    trackLots: true,
    trackExpiration: true,
    rotationPolicy: 'FEFO',
    baseUnitCost: 220,
    currentStock: 12,
    minStock: 4,
    isActive: true,
    updatedAt: '2026-12-01T15:00:00Z',
  },
  {
    id: 'item-2',
    code: 'INS-001',
    name: 'Avena Integral',
    categoryId: 'cat-20',
    categoryName: 'Insumos y Materias Primas',
    unit: 'KG',
    itemType: 'RAW',
    itemNature: 'RAW_MATERIAL',
    trackLots: false,
    trackExpiration: false,
    rotationPolicy: 'NONE',
    baseUnitCost: 14,
    currentStock: 2,
    minStock: 5,
    isActive: true,
    updatedAt: '2026-12-01T16:00:00Z',
  },
];

const mockStock: StockBalanceDto[] = [
  {
    id: 'stock-1',
    inventoryItemId: 'item-1',
    itemCode: 'SUP-001',
    itemName: 'Proteína Whey 2lb',
    unit: 'UNIT',
    currentQuantity: 12,
    averageUnitCost: 220,
    totalValue: 2640,
    minStock: 4,
    isLowStock: false,
    availableNonExpiredQuantity: 12,
    expiredQuantity: 0,
    expiringSoonQuantity: 0,
    activeLotsCount: 1,
    lastUpdated: '2026-12-01T15:00:00Z',
  },
  {
    id: 'stock-2',
    inventoryItemId: 'item-2',
    itemCode: 'INS-001',
    itemName: 'Avena Integral',
    unit: 'KG',
    currentQuantity: 2,
    averageUnitCost: 14,
    totalValue: 28,
    minStock: 5,
    isLowStock: true,
    availableNonExpiredQuantity: 2,
    expiredQuantity: 0,
    expiringSoonQuantity: 0,
    activeLotsCount: 0,
    lastUpdated: '2026-12-01T16:00:00Z',
  },
];

const mockLots: InventoryLotDto[] = [
  {
    id: 'lot-1',
    branchId: 'branch-1',
    inventoryItemId: 'item-1',
    itemCode: 'SUP-001',
    itemName: 'Proteína Whey 2lb',
    unit: 'UNIT',
    lotCode: 'LOTE-WHEY-01',
    receivedDate: '2026-12-01',
    expirationDate: '2027-06-30',
    initialQuantity: 12,
    currentQuantity: 12,
    unitCost: 220,
    status: 'ACTIVE',
    expirySemaphore: 'OK',
  },
];

const mockKardex: KardexMovementDto[] = [
  {
    id: 'mov-1',
    inventoryItemId: 'item-1',
    itemCode: 'SUP-001',
    itemName: 'Proteína Whey 2lb',
    unit: 'UNIT',
    movementType: 'PURCHASE_IN',
    movementReason: 'PURCHASE',
    quantity: 12,
    unitCost: 220,
    totalCost: 2640,
    balanceQuantity: 12,
    lotId: 'lot-1',
    lotCode: 'LOTE-WHEY-01',
    notes: 'Recepción inicial',
    movementDate: '2026-12-01T12:00:00Z',
  },
  {
    id: 'mov-2',
    inventoryItemId: 'item-2',
    itemCode: 'INS-001',
    itemName: 'Avena Integral',
    unit: 'GRAM',
    movementType: 'OPERATIONAL_CONSUMPTION',
    movementReason: 'OPERATIONAL_CONSUMPTION',
    quantity: 0.1,
    unitCost: 50,
    totalCost: 5,
    balanceQuantity: 1.9,
    notes: 'Consumo interno QA',
    movementDate: '2026-12-02T12:00:00Z',
  },
  {
    id: 'mov-3',
    inventoryItemId: 'item-1',
    itemCode: 'SUP-001',
    itemName: 'Proteína Whey 2lb',
    unit: 'UNIT',
    movementType: 'SALE_OUT',
    quantity: 2,
    unitCost: 220,
    totalCost: 440,
    balanceQuantity: 10,
    notes: 'Venta POS',
    movementDate: '2026-12-02T13:00:00Z',
  },
  {
    id: 'mov-4',
    inventoryItemId: 'item-2',
    itemCode: 'INS-001',
    itemName: 'Avena Integral',
    unit: 'GRAM',
    movementType: 'ADJUSTMENT_OUT',
    quantity: -0.5,
    unitCost: 50,
    totalCost: 25,
    balanceQuantity: 1.4,
    notes: 'Ajuste salida firmado',
    movementDate: '2026-12-02T14:00:00Z',
  },
];

const mockBatchLoads: InventoryBatchLoadDto[] = [
  {
    id: 'batch-101',
    branchId: 'branch-1',
    documentType: 'INVOICE',
    documentNumber: 'FAC-2026-01',
    supplierName: 'NutriMax BO',
    notes: 'Compra mensual',
    totalAmount: 2640,
    itemCount: 1,
    createdAt: '2026-12-01T14:00:00Z',
    items: [
      {
        id: 'bli-1',
        inventoryItemId: 'item-1',
        itemCode: 'SUP-001',
        itemName: 'Proteína Whey 2lb',
        quantity: 12,
        totalCost: 2640,
        unitCost: 220,
        kardexMovementId: 'mov-1',
      },
    ],
  },
];

const mockCountSessions: InventoryCountSessionDto[] = [
  {
    id: 'cnt-1',
    branchId: 'branch-1',
    sessionCode: 'CNT-0001',
    status: 'APPLIED',
    totalItemsCounted: 1,
    totalVarianceValue: 0,
    createdAt: '2026-12-02T10:00:00Z',
    lines: [],
  },
];

function pendingDeductions(status: PendingDeductionStatus | null): { items: PendingDeductionDto[]; total: number } {
  const base = { soldAt: '2026-12-30T16:00:00Z', products: '2 × Refresco', countedAt: null };
  if (status === 'COVERED_BY_COUNT') {
    return { items: [{ ...base, ticketNumber: 'T-3', status, countedAt: '2026-12-30T20:00:00Z' }], total: 1 };
  }
  const attention: PendingDeductionDto = { ...base, ticketNumber: 'T-1', status: 'NEEDS_ATTENTION' };
  return status === 'NEEDS_ATTENTION'
    ? { items: [attention], total: 1 }
    : { items: [attention, { ...base, ticketNumber: 'T-2', status: 'RETRYING' }], total: 2 };
}

describe('InventoryComponent (PB-100 / ADR-0044)', () => {
  let component: InventoryComponent;
  let fixture: ComponentFixture<InventoryComponent>;
  let inventoryService: InventoryService;
  let queryParams$: BehaviorSubject<ReturnType<typeof convertToParamMap>>;

  const fakeDraftTable = {
    get: vi.fn().mockResolvedValue(undefined),
    put: vi.fn().mockResolvedValue(undefined),
    delete: vi.fn().mockResolvedValue(undefined),
  };

  beforeEach(async () => {
    queryParams$ = new BehaviorSubject(convertToParamMap({}));

    await TestBed.configureTestingModule({
      imports: [InventoryComponent],
      providers: [
        InventoryService,
        AuthService,
        BranchContextService,
        provideHttpClient(),
        provideHttpClientTesting(),
        {
          provide: ActivatedRoute,
          useValue: { queryParamMap: queryParams$.asObservable() },
        },
        {
          provide: APP_DATABASE,
          useValue: {
            inventoryDrafts: fakeDraftTable,
          },
        },
      ],
    }).compileComponents();

    const authService = TestBed.inject(AuthService);
    authService.currentUser.set({
      id: 'user-1',
      tenantId: 'tenant-1',
      branchId: 'branch-1',
      username: 'admin',
      role: 'ADMIN_TENANT',
      permissions: ['inventory:read', 'inventory:write', 'inventory:adjust', 'inventory:delete'],
    } as never);

    inventoryService = TestBed.inject(InventoryService);
    vi.spyOn(inventoryService, 'loadCategories').mockImplementation(() => {
      inventoryService.categories.set(mockCategories);
      return of(mockCategories);
    });
    vi.spyOn(inventoryService, 'loadItems').mockImplementation(() => {
      inventoryService.inventoryItems.set(mockItems);
      return of(mockItems);
    });
    vi.spyOn(inventoryService, 'loadStock').mockImplementation(() => {
      inventoryService.stockList.set(mockStock);
      return of(mockStock);
    });
    vi.spyOn(inventoryService, 'loadLots').mockImplementation(() => {
      inventoryService.lots.set(mockLots);
      return of(mockLots);
    });
    vi.spyOn(inventoryService, 'loadKardex').mockImplementation(() => {
      inventoryService.kardexMovements.set(mockKardex);
      return of(mockKardex);
    });
    vi.spyOn(inventoryService, 'loadBatchLoads').mockImplementation(() => {
      inventoryService.batchLoads.set(mockBatchLoads);
      inventoryService.batchLoadsTotal.set(1);
      inventoryService.batchLoadsTotalPages.set(1);
      return of({ content: mockBatchLoads, totalElements: 1, totalPages: 1 });
    });
    vi.spyOn(inventoryService, 'loadCountSessions').mockImplementation(() => {
      inventoryService.countSessions.set(mockCountSessions);
      inventoryService.countSessionsTotal.set(1);
      return of({ content: mockCountSessions, totalElements: 1, totalPages: 1 });
    });

    vi.spyOn(inventoryService, 'getPendingDeductions').mockImplementation((_branch, status) =>
      of(pendingDeductions(status))
    );

    fixture = TestBed.createComponent(InventoryComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('renderiza las pestañas operativas con Floating Context Chips', () => {
    const tabs = Array.from(fixture.nativeElement.querySelectorAll('[role="tab"]')) as HTMLElement[];
    expect(tabs.length).toBe(5);
    expect(fixture.nativeElement.querySelector('[data-testid="tab-stock"]')).toBeTruthy();
    expect(fixture.nativeElement.querySelector('[data-testid="tab-batch-load"]')).toBeTruthy();
    expect(fixture.nativeElement.querySelector('[data-testid="tab-counts"]')).toBeTruthy();
    expect(fixture.nativeElement.querySelector('[data-testid="tab-kardex"]')).toBeTruthy();
    expect(fixture.nativeElement.querySelector('[data-testid="tab-warehouses"]')).toBeTruthy();
    expect(fixture.nativeElement.querySelector('[data-testid="tab-batch-history"]')).toBeFalsy();
  });

  it('muestra el árbol de categorías y artículos en Stock y Artículos y abre el importador .xlsx en modo extensión', () => {
    const rootText = fixture.nativeElement.textContent as string;
    expect(rootText).toContain('Mercadería para Reventa');
    expect(rootText).toContain('Proteína Whey 2lb');
    expect(rootText).toContain('SUP-001');

    const bulkHost = fixture.nativeElement.querySelector('[data-testid="open-bulk-onboarding-btn"]') as HTMLElement;
    const bulkBtn = (bulkHost.querySelector('button') ?? bulkHost) as HTMLElement;
    bulkBtn.click();
    fixture.detectChanges();

    expect(component.showBulkOnboarding()).toBe(true);
    expect(fixture.nativeElement.querySelector('[data-testid="module-context-extension-bar"]')).toBeTruthy();
    expect(fixture.nativeElement.querySelector('[data-testid="tab-batch-load"]')).toBeFalsy();
    expect(fixture.nativeElement.textContent).toContain('Volver a Stock y Artículos');

    const backBtn = fixture.nativeElement.querySelector(
      '[data-testid="module-context-back-btn"]'
    ) as HTMLButtonElement;
    backBtn.click();
    fixture.detectChanges();

    expect(component.showBulkOnboarding()).toBe(false);
    expect(fixture.nativeElement.querySelector('[data-testid="tab-batch-load"]')).toBeTruthy();
  });

  it('enruta el parámetro legado ?tab=batch-history hacia Compras y Lotes con extensión de Historial', () => {
    queryParams$.next(convertToParamMap({ tab: 'batch-history' }));
    fixture.detectChanges();

    expect(component.activeTab()).toBe('batch-load');
    expect(component.showPurchaseHistory()).toBe(true);
    expect(fixture.nativeElement.querySelector('[data-testid="extension-purchase-history"]')).toBeTruthy();
    expect(fixture.nativeElement.textContent).toContain('FAC-2026-01');
  });

  it('permite navegar a Conteo Físico y abrir su extensión Historial de Conteos', () => {
    component.setTab('counts');
    fixture.detectChanges();

    expect(component.activeTab()).toBe('counts');
    expect(fixture.nativeElement.textContent).toContain('Conteo Físico');

    component.openCountHistory();
    fixture.detectChanges();

    expect(component.showCountHistory()).toBe(true);
    expect(fixture.nativeElement.querySelector('[data-testid="extension-count-history"]')).toBeTruthy();
  });

  it('deriva una baja desde Stock hacia Kardex y Bajas abriendo el drawer plano preseleccionado con su botón de confirmación', () => {
    component.onRequestWriteOff(mockItems[0]);
    fixture.detectChanges();

    expect(component.activeTab()).toBe('kardex');
    expect(component.kardexTabRef()?.drawerOpen()).toBe(true);
    expect(component.kardexTabRef()?.selectedItemId()).toBe('item-1');
    expect(fixture.nativeElement.querySelector('[data-testid="confirm-writeoff-btn"]')).toBeTruthy();
  });

  it('permite abrir el drawer de nuevo artículo desde el botón principal de Stock con botón Guardar visible', () => {
    component.triggerNewItem();
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Nuevo Artículo');
    expect(component.stockTabRef()?.itemDrawerOpen()).toBe(true);
    expect(fixture.nativeElement.querySelector('[data-testid="save-item-btn"]')).toBeTruthy();
  });

  it('muestra signo negativo y color error para salidas de Kardex incluso si el backend envía magnitud positiva', () => {
    component.setTab('kardex');
    fixture.detectChanges();

    const rows = Array.from(
      fixture.nativeElement.querySelectorAll('[data-testid="kardex-table"] tbody tr')
    ) as HTMLTableRowElement[];
    expect(rows.length).toBe(4);

    const purchaseCell = rows[0].cells[5];
    expect(purchaseCell.textContent?.trim()).toBe('+12 UNIT');
    expect(purchaseCell.classList.contains('text-success')).toBe(true);

    const opConsumptionCell = rows[1].cells[5];
    expect(opConsumptionCell.textContent?.trim()).toBe('-0.1 GRAM');
    expect(opConsumptionCell.classList.contains('text-error')).toBe(true);

    const saleCell = rows[2].cells[5];
    expect(saleCell.textContent?.trim()).toBe('-2 UNIT');
    expect(saleCell.classList.contains('text-error')).toBe(true);

    const signedOutCell = rows[3].cells[5];
    expect(signedOutCell.textContent?.trim()).toBe('-0.5 GRAM');
    expect(signedOutCell.classList.contains('text-error')).toBe(true);
  });

  const byTestId = (id: string) => fixture.nativeElement.querySelector(`[data-testid="${id}"]`) as HTMLElement;
  const saleRows = () =>
    Array.from(fixture.nativeElement.querySelectorAll('[data-testid="pending-deduction-row"]')) as HTMLElement[];

  it('abre Ventas sin descontar desde Kardex y Bajas, con el número de las que requieren atención (TASK-1138)', () => {
    expect(byTestId('open-pending-deductions-btn')).toBeNull();
    component.setTab('kardex');
    fixture.detectChanges();
    expect(byTestId('pending-deductions-alert').textContent).toContain('1');

    byTestId('open-pending-deductions-btn').querySelector('button')!.click();
    fixture.detectChanges();

    expect(byTestId('extension-pending-deductions')).toBeTruthy();
    expect(byTestId('tab-stock')).toBeNull();
    expect(saleRows().map((row) => row.textContent)).toEqual([
      expect.stringMatching(/T-1.*2 × Refresco.*Requiere atención/s),
      expect.stringMatching(/T-2.*Reintentando/s),
    ]);

    byTestId('module-context-back-btn').click();
    fixture.detectChanges();
    expect(byTestId('kardex-table')).toBeTruthy();
  });

  it('muestra las ventas cubiertas por un conteo y la lista vacía', () => {
    component.openPendingDeductions();
    fixture.detectChanges();
    const filter = byTestId('pending-deductions-filter') as HTMLSelectElement;
    filter.value = 'covered';
    filter.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    expect(saleRows()).toHaveLength(1);
    expect(saleRows()[0].textContent).toMatch(/T-3.*Ajustado por conteo/s);

    vi.mocked(inventoryService.getPendingDeductions).mockReturnValue(of({ items: [], total: 0 }));
    filter.value = 'pending';
    filter.dispatchEvent(new Event('change'));
    component.refresh();
    fixture.detectChanges();
    expect(byTestId('pending-deductions-empty').textContent).toContain('Todas las ventas descontaron su stock');
  });

  it('no muestra número cuando nada requiere atención', () => {
    vi.mocked(inventoryService.getPendingDeductions).mockReturnValue(of({ items: [], total: 0 }));
    component.setTab('kardex');
    component.refresh();
    fixture.detectChanges();

    expect(byTestId('open-pending-deductions-btn')).toBeTruthy();
    expect(byTestId('pending-deductions-alert')).toBeNull();
  });

  function openWarehouses(permissions: string[]): void {
    const authService = TestBed.inject(AuthService);
    authService.currentUser.update((user) => ({ ...user!, role: 'BRANCH_MANAGER', permissions }) as never);
    queryParams$.next(convertToParamMap({ tab: 'warehouses' }));
    fixture.detectChanges();
    TestBed.inject(HttpTestingController)
      .expectOne('/api/v1/inventory/warehouses?branchId=branch-1')
      .flush([{ id: 'w-1', branchId: 'branch-1', name: 'Mostrador', type: 'COUNTER', defaultSalesPoint: true, active: true }]);
    fixture.detectChanges();
  }

  it('ofrece trasladar y crear almacenes solo con el permiso de cada acción (TASK-1128)', () => {
    openWarehouses(['inventory:read', 'inventory:transfer']);

    expect(byTestId('warehouse-row').textContent).toContain('Mostrador');
    expect(byTestId('open-transfer-btn')).toBeTruthy();
    expect(byTestId('create-warehouse-btn')).toBeNull();
  });

  it('al ver el stock de un almacén muestra dónde se está y cómo volver (TASK-1128)', () => {
    openWarehouses(['inventory:read']);
    expect(byTestId('open-transfer-btn')).toBeNull();

    (byTestId('warehouse-open-w-1').querySelector('button') as HTMLButtonElement).click();
    TestBed.inject(HttpTestingController).expectOne('/api/v1/inventory/warehouses/w-1/stock').flush([]);
    fixture.detectChanges();

    expect(component.activeExtension()).toMatchObject({ label: 'Mostrador', backLabel: 'Volver a Almacenes y Mostradores' });
    component.exitActiveExtension();
    fixture.detectChanges();
    expect(byTestId('warehouse-row')).toBeTruthy();
  });
});
