import { provideHttpClient } from '@angular/common/http';
import {
  HttpTestingController,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import {
  InventoryBatchLoadDto,
  InventoryCategoryDto,
  InventoryCountSessionDto,
  InventoryItemDto,
  InventoryLotDto,
  KardexMovementDto,
  StockBalanceDto,
} from '../models/inventory.models';
import { InventoryService } from './inventory.service';

describe('InventoryService (PB-100 / ADR-0044)', () => {
  let service: InventoryService;
  let httpMock: HttpTestingController;

  const mockStock: StockBalanceDto[] = [
    {
      id: 'stock-1',
      inventoryItemId: 'item-1',
      itemCode: 'SUP-001',
      itemName: 'Proteína Whey 2lb',
      unit: 'UNIT',
      currentQuantity: 10,
      averageUnitCost: 220,
      totalValue: 2200,
      minStock: 4,
      isLowStock: false,
      availableNonExpiredQuantity: 10,
      expiredQuantity: 0,
      expiringSoonQuantity: 0,
      activeLotsCount: 1,
      lastUpdated: '2026-12-01T00:00:00Z',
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
      lastUpdated: '2026-12-01T00:00:00Z',
    },
  ];

  const mockKardex: KardexMovementDto[] = [
    {
      id: 'mov-1',
      inventoryItemId: 'item-1',
      itemCode: 'SUP-001',
      itemName: 'Proteína Whey 2lb',
      unit: 'UNIT',
      movementType: 'SALE_OUT',
      movementReason: 'POS_SALE',
      quantity: 1,
      unitCost: 220,
      totalCost: 220,
      balanceQuantity: 9,
      referenceId: 'order-1',
      movementDate: '2026-12-01T01:00:00Z',
    },
  ];

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        InventoryService,
        provideHttpClient(),
        provideHttpClientTesting(),
      ],
    });

    service = TestBed.inject(InventoryService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('carga categorías jerárquicas y las almacena en su signal', () => {
    const mockCats: InventoryCategoryDto[] = [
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
    ];

    service.loadCategories(true).subscribe((cats) => {
      expect(cats.length).toBe(1);
      expect(service.categories()[0].code).toBe('10');
    });

    const req = httpMock.expectOne('/api/v1/inventory/categories?activeOnly=true');
    expect(req.request.method).toBe('GET');
    req.flush(mockCats);
  });

  it('carga existencias de stock y actualiza computed signals', () => {
    service.loadStock('branch-1').subscribe((items) => {
      expect(items.length).toBe(2);
      expect(service.totalItemsCount()).toBe(2);
      expect(service.lowStockCount()).toBe(1);
      expect(service.totalInventoryValue()).toBe(2228);
    });

    const req = httpMock.expectOne('/api/v1/inventory/stock?branchId=branch-1');
    expect(req.request.method).toBe('GET');
    req.flush(mockStock);
  });

  it('carga movimientos de kardex en su signal', () => {
    service.loadKardex('branch-1').subscribe((movements) => {
      expect(movements.length).toBe(1);
      expect(service.kardexMovements()[0].movementType).toBe('SALE_OUT');
    });

    const req = httpMock.expectOne('/api/v1/inventory/kardex?branchId=branch-1');
    expect(req.request.method).toBe('GET');
    req.flush(mockKardex);
  });

  it('envía baja/ajuste tipificado en /api/v1/inventory/adjustments', () => {
    service
      .recordTypedAdjustment(
        {
          branchId: 'branch-1',
          inventoryItemId: 'item-1',
          reason: 'EXPIRED_WRITE_OFF',
          quantity: 2,
          notes: 'Producto vencido',
        },
        'branch-1'
      )
      .subscribe((res) => {
        expect(res.newBranchStock).toBe(8);
        expect(service.successMessage()).toContain('Proteína');
      });

    const req = httpMock.expectOne('/api/v1/inventory/adjustments?branchId=branch-1');
    expect(req.request.method).toBe('POST');
    expect(req.request.body.reason).toBe('EXPIRED_WRITE_OFF');
    req.flush({
      branchId: 'branch-1',
      inventoryItemId: 'item-1',
      itemCode: 'SUP-001',
      itemName: 'Proteína Whey 2lb',
      unit: 'UNIT',
      reason: 'EXPIRED_WRITE_OFF',
      movementType: 'ADJUSTMENT_OUT',
      quantityAdjusted: 2,
      newBranchStock: 8,
      averageUnitCost: 220,
      kardexMovementIds: ['km-adj-1'],
      affectedLotIds: [],
      warnings: [],
    });
  });

  it('consulta lotes y actualiza contador de vencidos/por vencer', () => {
    const mockLots: InventoryLotDto[] = [
      {
        id: 'lot-1',
        branchId: 'branch-1',
        inventoryItemId: 'item-1',
        itemCode: 'SUP-001',
        itemName: 'Proteína Whey 2lb',
        unit: 'UNIT',
        lotCode: 'LOTE-01',
        receivedDate: '2026-12-01',
        expirationDate: '2026-12-10',
        initialQuantity: 10,
        currentQuantity: 5,
        unitCost: 220,
        status: 'ACTIVE',
        expirySemaphore: 'WARNING',
      },
    ];

    service.loadLots({ branchId: 'branch-1', inventoryItemId: 'item-1' }).subscribe((lots) => {
      expect(lots.length).toBe(1);
      expect(service.expiringSoonLotsCount()).toBe(1);
    });

    const req = httpMock.expectOne(
      '/api/v1/inventory/lots?branchId=branch-1&inventoryItemId=item-1'
    );
    expect(req.request.method).toBe('GET');
    req.flush(mockLots);
  });

  it('lista, crea y actualiza artículos agnósticos en /api/v1/inventory/items', () => {
    const mockItems: InventoryItemDto[] = [
      {
        id: 'item-1',
        code: 'HAR-001',
        name: 'Harina 0000',
        unit: 'KG',
        itemType: 'RAW',
        itemNature: 'RAW_MATERIAL',
        trackLots: false,
        trackExpiration: false,
        rotationPolicy: 'NONE',
        baseUnitCost: 8.5,
        currentStock: 10,
        minStock: 2,
        isActive: true,
      },
    ];

    service
      .loadItems({ branchId: 'branch-1', search: 'Harina', itemType: 'RAW', activeOnly: true })
      .subscribe((res) => {
        expect(res.length).toBe(1);
        expect(service.totalItemsValue()).toBe(85);
      });

    const listReq = httpMock.expectOne(
      '/api/v1/inventory/items?branchId=branch-1&search=Harina&itemType=RAW&activeOnly=true'
    );
    expect(listReq.request.method).toBe('GET');
    listReq.flush(mockItems);

    service
      .createItem({
        code: 'BEB-001',
        name: 'Agua 500ml',
        unit: 'UNIT',
        itemType: 'FINISHED_GOOD',
        itemNature: 'MERCHANDISE',
        baseUnitCost: 3,
        currentStock: 24,
        minStock: 6,
      })
      .subscribe((created) => {
        expect(created.id).toBe('item-3');
        expect(service.inventoryItems().length).toBe(2);
      });

    const createReq = httpMock.expectOne('/api/v1/inventory/items');
    expect(createReq.request.method).toBe('POST');
    createReq.flush(
      {
        id: 'item-3',
        code: 'BEB-001',
        name: 'Agua 500ml',
        unit: 'UNIT',
        itemType: 'FINISHED_GOOD',
        itemNature: 'MERCHANDISE',
        baseUnitCost: 3,
        currentStock: 24,
        minStock: 6,
        isActive: true,
      },
      { status: 201, statusText: 'Created' }
    );
  });

  it('registra carga múltiple con lote, consulta bitácora y sesiones de conteo físico', () => {
    const batchDto: InventoryBatchLoadDto = {
      id: 'batch-1',
      branchId: 'branch-1',
      documentType: 'INVOICE',
      documentNumber: 'FAC-100',
      supplierName: 'NutriMax',
      notes: 'Compra',
      totalAmount: 2200,
      itemCount: 1,
      createdAt: '2026-12-01T18:00:00Z',
      items: [
        {
          id: 'bl-1',
          inventoryItemId: 'item-1',
          itemCode: 'SUP-001',
          itemName: 'Proteína Whey 2lb',
          quantity: 10,
          totalCost: 2200,
          unitCost: 220,
          kardexMovementId: 'km-1',
        },
      ],
    };

    service
      .createBatchLoad(
        {
          documentType: 'INVOICE',
          documentNumber: 'FAC-100',
          supplierName: 'NutriMax',
          items: [
            {
              inventoryItemId: 'item-1',
              quantity: 10,
              unitCost: 220,
              lotCode: 'L-100',
              expirationDate: '2027-06-01',
            },
          ],
        },
        'branch-1'
      )
      .subscribe((res) => {
        expect(res.id).toBe('batch-1');
        expect(service.batchLoads().length).toBe(1);
      });

    const postReq = httpMock.expectOne('/api/v1/inventory/batch-loads?branchId=branch-1');
    expect(postReq.request.method).toBe('POST');
    postReq.flush(batchDto, { status: 201, statusText: 'Created' });

    const countSession: InventoryCountSessionDto = {
      id: 'cnt-1',
      branchId: 'branch-1',
      sessionCode: 'CNT-0001',
      status: 'APPLIED',
      totalItemsCounted: 1,
      totalVarianceValue: 0,
      createdAt: '2026-12-02T10:00:00Z',
      lines: [],
    };

    service.loadCountSessions('branch-1', 0, 20).subscribe((page) => {
      expect(page.content.length).toBe(1);
      expect(service.countSessionsTotal()).toBe(1);
    });

    const cntReq = httpMock.expectOne('/api/v1/inventory/counts?page=0&size=20&branchId=branch-1');
    expect(cntReq.request.method).toBe('GET');
    cntReq.flush({ content: [countSession], totalElements: 1, totalPages: 1 });
  });

  it('evalúa impacto de ciclo de vida, pausa, archiva y restaura artículos', () => {
    const sample: InventoryItemDto = {
      id: 'item-9',
      code: 'INS-9',
      name: 'Queso',
      unit: 'KG',
      itemType: 'RAW',
      minStock: 2,
      baseUnitCost: 30,
      isActive: true,
      currentStock: 0,
    };

    service.getItemLifecycleImpact('item-9', 'DELETE').subscribe((impact) => {
      expect(impact.canProceed).toBe(true);
    });
    const impReq = httpMock.expectOne('/api/v1/inventory/items/item-9/lifecycle-impact?action=DELETE');
    impReq.flush({
      entityType: 'INVENTORY_ITEM',
      entityId: 'item-9',
      entityName: 'Queso',
      action: 'DELETE',
      canProceed: true,
      blockers: [],
      strictDependents: [],
      compatibleDependents: [],
      warnings: [],
      availableResolutions: [],
      hasLinkedInventory: false,
    });

    service.updateItemStatus('item-9', { isActive: false }).subscribe((updated) => {
      expect(updated.isActive).toBe(false);
    });
    const patchReq = httpMock.expectOne('/api/v1/inventory/items/item-9/status');
    expect(patchReq.request.method).toBe('PATCH');
    patchReq.flush({ ...sample, isActive: false });

    service.deleteItem('item-9', { resolution: 'KEEP_DEPENDENTS' }).subscribe();
    const delReq = httpMock.expectOne('/api/v1/inventory/items/item-9');
    expect(delReq.request.method).toBe('DELETE');
    delReq.flush(null);

    service.restoreItem('item-9').subscribe((restored) => {
      expect(restored.isActive).toBe(false);
      expect(service.inventoryItems().some((i) => i.id === 'item-9')).toBe(true);
    });
    const resReq = httpMock.expectOne('/api/v1/inventory/items/item-9/restore');
    expect(resReq.request.method).toBe('POST');
    resReq.flush({ ...sample, isActive: false });
  });
});
