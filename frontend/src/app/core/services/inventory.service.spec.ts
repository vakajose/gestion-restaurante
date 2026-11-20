import { provideHttpClient } from '@angular/common/http';
import {
  HttpTestingController,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { describe, expect, it, beforeEach, afterEach } from 'vitest';
import { InventoryService } from './inventory.service';
import {
  InventoryBatchLoadDto,
  InventoryItemDto,
  KardexMovementDto,
  StockBalanceDto,
} from '../models/inventory.models';

describe('InventoryService', () => {
  let service: InventoryService;
  let httpMock: HttpTestingController;

  const mockStock: StockBalanceDto[] = [
    {
      id: 'stock-1',
      ingredientId: 'ing-1',
      ingredientName: 'Carne de Res molida',
      unitOfMeasure: 'KG',
      currentQuantity: 10,
      averageUnitCost: 28,
      totalValue: 280,
      minStockAlert: 5,
      isLowStock: false,
      lastUpdated: '2026-10-01T00:00:00Z',
    },
    {
      id: 'stock-2',
      ingredientId: 'ing-2',
      ingredientName: 'Pan de Hamburguesa',
      unitOfMeasure: 'UNIT',
      currentQuantity: 2,
      averageUnitCost: 1.5,
      totalValue: 3,
      minStockAlert: 10,
      isLowStock: true,
      lastUpdated: '2026-10-01T00:00:00Z',
    },
  ];

  const mockKardex: KardexMovementDto[] = [
    {
      id: 'mov-1',
      ingredientId: 'ing-1',
      ingredientName: 'Carne de Res molida',
      unitOfMeasure: 'KG',
      movementType: 'SALE_OUT',
      quantity: 0.3,
      unitCost: 28,
      totalCost: 8.4,
      balanceQuantity: 9.7,
      referenceId: 'order-1',
      movementDate: '2026-10-01T01:00:00Z',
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

  it('debe crearse correctamente', () => {
    expect(service).toBeTruthy();
  });

  it('debe cargar existencias de stock y actualizar computed signals', () => {
    service.loadStock('branch-1').subscribe((items) => {
      expect(items.length).toBe(2);
      expect(service.totalIngredientsCount()).toBe(2);
      expect(service.lowStockCount()).toBe(1);
      expect(service.totalInventoryValue()).toBe(283);
    });

    const req = httpMock.expectOne('/api/v1/inventory/stock?branchId=branch-1');
    expect(req.request.method).toBe('GET');
    req.flush(mockStock);
  });

  it('debe cargar movimientos de kardex en su signal', () => {
    service.loadKardex('branch-1').subscribe((movements) => {
      expect(movements.length).toBe(1);
      expect(service.kardexMovements()[0].movementType).toBe('SALE_OUT');
    });

    const req = httpMock.expectOne('/api/v1/inventory/kardex?branchId=branch-1');
    expect(req.request.method).toBe('GET');
    req.flush(mockKardex);
  });

  it('debe enviar ajuste de inventario y actualizar el ítem en la lista', () => {
    service.stockList.set(mockStock);

    const updatedItem: StockBalanceDto = {
      ...mockStock[0],
      currentQuantity: 15,
      totalValue: 420,
    };

    service
      .adjustStock(
        {
          ingredientId: 'ing-1',
          newQuantity: 15,
          unitCost: 28,
          reason: 'Conteo físico',
        },
        'branch-1'
      )
      .subscribe((res) => {
        expect(res.currentQuantity).toBe(15);
        expect(service.stockList()[0].currentQuantity).toBe(15);
        expect(service.successMessage()).toContain('Carne de Res molida');
      });

    const req = httpMock.expectOne('/api/v1/inventory/stock/adjust?branchId=branch-1');
    expect(req.request.method).toBe('POST');
    req.flush(updatedItem);
  });

  it('debe registrar el stock inicial exitosamente', () => {
    service
      .registerInitialStock(
        {
          ingredientId: 'ing-1',
          quantity: 20,
          unitCost: 15.5,
        },
        'branch-1'
      )
      .subscribe(() => {
        expect(service.successMessage()).toBe('Stock inicial registrado exitosamente');
      });

    const req = httpMock.expectOne('/api/v1/inventory/stock/initial?branchId=branch-1');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({
      ingredientId: 'ing-1',
      quantity: 20,
      unitCost: 15.5,
    });
    req.flush(null, { status: 201, statusText: 'Created' });
  });

  it('debe listar, crear y actualizar ítems agnósticos en /api/v1/inventory/items', () => {
    const mockItems: InventoryItemDto[] = [
      {
        id: 'item-1',
        code: 'HAR-001',
        name: 'Harina 0000',
        unit: 'KG',
        itemType: 'RAW',
        baseUnitCost: 8.5,
        currentStock: 10,
        minStock: 2,
        isActive: true,
      },
      {
        id: 'item-2',
        code: 'SAL-001',
        name: 'Salsa Demi-Glace',
        unit: 'LITER',
        itemType: 'PRE_ELABORATED',
        baseUnitCost: 22,
        currentStock: 1,
        minStock: 3,
        isActive: true,
      },
    ];

    service.loadItems({ branchId: 'branch-1', search: 'Harina', itemType: 'RAW', activeOnly: true }).subscribe((res) => {
      expect(res.length).toBe(2);
      expect(service.totalItemsCount()).toBe(2);
      expect(service.lowStockItemsCount()).toBe(1);
      expect(service.totalItemsValue()).toBe(107);
    });

    const listReq = httpMock.expectOne(
      '/api/v1/inventory/items?branchId=branch-1&search=Harina&itemType=RAW&activeOnly=true'
    );
    expect(listReq.request.method).toBe('GET');
    listReq.flush(mockItems);

    const createdItem: InventoryItemDto = {
      id: 'item-3',
      code: 'BEB-001',
      name: 'Refresco Emb.',
      unit: 'UNIT',
      itemType: 'FINISHED_GOOD',
      baseUnitCost: 5,
      currentStock: 24,
      minStock: 6,
      isActive: true,
    };

    service.createItem({
      code: 'BEB-001',
      name: 'Refresco Emb.',
      unit: 'UNIT',
      itemType: 'FINISHED_GOOD',
      baseUnitCost: 5,
      currentStock: 24,
      minStock: 6,
    }).subscribe((created) => {
      expect(created.id).toBe('item-3');
      expect(service.inventoryItems().length).toBe(3);
      expect(service.successMessage()).toContain('BEB-001');
    });

    const createReq = httpMock.expectOne('/api/v1/inventory/items');
    expect(createReq.request.method).toBe('POST');
    createReq.flush(createdItem, { status: 201, statusText: 'Created' });

    const updatedItem: InventoryItemDto = {
      ...createdItem,
      baseUnitCost: 5.5,
      name: 'Refresco Embotellado',
    };

    service.updateItem('item-3', {
      code: 'BEB-001',
      name: 'Refresco Embotellado',
      unit: 'UNIT',
      itemType: 'FINISHED_GOOD',
      baseUnitCost: 5.5,
    }).subscribe((updated) => {
      expect(updated.baseUnitCost).toBe(5.5);
      expect(service.inventoryItems().find((i) => i.id === 'item-3')?.name).toBe('Refresco Embotellado');
    });

    const putReq = httpMock.expectOne('/api/v1/inventory/items/item-3');
    expect(putReq.request.method).toBe('PUT');
    putReq.flush(updatedItem);
  });

  it('debe registrar carga múltiple en lote, consultar bitácora paginada y obtener detalle por ID', () => {
    const batchDto: InventoryBatchLoadDto = {
      id: 'batch-1',
      branchId: 'branch-1',
      documentType: 'INVOICE',
      documentNumber: 'FAC-100',
      supplierName: 'Molinos del Sur',
      notes: 'Compra semanal',
      totalAmount: 140,
      itemCount: 2,
      createdAt: '2026-11-20T18:00:00Z',
      items: [
        {
          id: 'bl-1',
          inventoryItemId: 'item-1',
          itemCode: 'HAR-001',
          itemName: 'Harina 0000',
          quantity: 10,
          totalCost: 100,
          unitCost: 10,
          kardexMovementId: 'km-1',
        },
        {
          id: 'bl-2',
          inventoryItemId: 'item-2',
          itemCode: 'AZU-001',
          itemName: 'Azúcar',
          quantity: 5,
          totalCost: 40,
          unitCost: 8,
          kardexMovementId: 'km-2',
        },
      ],
    };

    service.createBatchLoad(
      {
        documentType: 'INVOICE',
        documentNumber: 'FAC-100',
        supplierName: 'Molinos del Sur',
        notes: 'Compra semanal',
        items: [
          { itemCode: 'HAR-001', quantity: 10, totalCost: 100 },
          { itemCode: 'AZU-001', quantity: 5, unitCost: 8 },
        ],
      },
      'branch-1'
    ).subscribe((res) => {
      expect(res.id).toBe('batch-1');
      expect(service.batchLoads().length).toBe(1);
      expect(service.successMessage()).toContain('2 ítems');
    });

    const postReq = httpMock.expectOne('/api/v1/inventory/batch-loads?branchId=branch-1');
    expect(postReq.request.method).toBe('POST');
    postReq.flush(batchDto, { status: 201, statusText: 'Created' });

    service.loadBatchLoads({ branchId: 'branch-1', documentType: 'INVOICE', page: 0, size: 20 }).subscribe((page) => {
      expect(page.content.length).toBe(1);
      expect(service.batchLoadsTotal()).toBe(1);
    });

    const getPageReq = httpMock.expectOne(
      '/api/v1/inventory/batch-loads?branchId=branch-1&documentType=INVOICE&page=0&size=20'
    );
    expect(getPageReq.request.method).toBe('GET');
    getPageReq.flush({ content: [batchDto], totalElements: 1, totalPages: 1, number: 0, size: 20 });

    service.getBatchLoadById('batch-1').subscribe((detail) => {
      expect(detail.items.length).toBe(2);
      expect(service.selectedBatchLoad()?.documentNumber).toBe('FAC-100');
    });

    const getOneReq = httpMock.expectOne('/api/v1/inventory/batch-loads/batch-1');
    expect(getOneReq.request.method).toBe('GET');
    getOneReq.flush(batchDto);
  });
});
