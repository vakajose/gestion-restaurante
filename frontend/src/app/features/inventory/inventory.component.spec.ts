import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { describe, expect, it, beforeEach, vi } from 'vitest';
import { of } from 'rxjs';
import { InventoryComponent } from './inventory.component';
import { InventoryService } from '../../core/services/inventory.service';
import { AuthService } from '../../core/services/auth.service';
import { BranchContextService } from '../../core/services/branch-context.service';
import {
  InventoryBatchLoadDto,
  InventoryItemDto,
  KardexMovementDto,
  StockBalanceDto,
} from '../../core/models/inventory.models';

describe('InventoryComponent', () => {
  let component: InventoryComponent;
  let fixture: ComponentFixture<InventoryComponent>;
  let inventoryService: InventoryService;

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

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [InventoryComponent],
      providers: [
        InventoryService,
        AuthService,
        BranchContextService,
        provideHttpClient(),
        provideHttpClientTesting(),
      ],
    }).compileComponents();

    inventoryService = TestBed.inject(InventoryService);
    // Mock HTTP loaders
    inventoryService.loadItems = () => {
      inventoryService.inventoryItems.set([]);
      return of([]);
    };
    inventoryService.loadBatchLoads = () => {
      inventoryService.batchLoads.set([]);
      inventoryService.batchLoadsTotal.set(0);
      inventoryService.batchLoadsTotalPages.set(0);
      return of({ content: [], totalElements: 0, totalPages: 0 });
    };
    inventoryService.loadStock = () => {
      inventoryService.stockList.set(mockStock);
      return of(mockStock);
    };
    inventoryService.loadKardex = () => {
      inventoryService.kardexMovements.set(mockKardex);
      return of(mockKardex);
    };

    fixture = TestBed.createComponent(InventoryComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('debe crearse e inicializar datos de stock y kardex', () => {
    expect(component).toBeTruthy();
    expect(component.filteredStock().length).toBe(2);
    expect(component.filteredKardex().length).toBe(1);
  });

  it('debe filtrar insumos por término de búsqueda', () => {
    component.searchQuery.set('Carne');
    expect(component.filteredStock().length).toBe(1);
    expect(component.filteredStock()[0].ingredientName).toContain('Carne');
  });

  it('debe filtrar insumos mostrando solo los de stock bajo', () => {
    component.showOnlyLowStock.set(true);
    expect(component.filteredStock().length).toBe(1);
    expect(component.filteredStock()[0].ingredientName).toContain('Pan');
  });

  it('debe alternar de pestaña a Kardex y mostrar los movimientos', () => {
    component.setTab('kardex');
    expect(component.activeTab()).toBe('kardex');
    expect(component.filteredKardex()[0].movementType).toBe('SALE_OUT');
  });

  it('debe abrir y cerrar modal de ajuste de stock', () => {
    component.openAdjustModal(mockStock[0]);
    expect(component.showAdjustModal()).toBe(true);
    expect(component.adjustingItem()?.ingredientId).toBe('ing-1');

    component.closeAdjustModal();
    expect(component.showAdjustModal()).toBe(false);
  });

  it('debe abrir y cerrar modal de stock inicial', () => {
    component.openInitialStockModal(mockStock[0]);
    expect(component.showInitialStockModal()).toBe(true);
    expect(component.initialIngredientId()).toBe('ing-1');
    expect(component.initialQuantity()).toBe(10);
    expect(component.initialUnitCost()).toBe(28);

    component.closeInitialStockModal();
    expect(component.showInitialStockModal()).toBe(false);
  });

  it('debe registrar stock inicial llamando a inventoryService.registerInitialStock', () => {
    const registerSpy = vi
      .spyOn(inventoryService, 'registerInitialStock')
      .mockReturnValue(of(undefined));

    component.openInitialStockModal(mockStock[0]);
    component.initialQuantity.set(25);
    component.initialUnitCost.set(30);

    component.confirmInitialStock();

    expect(registerSpy).toHaveBeenCalledWith(
      {
        ingredientId: 'ing-1',
        quantity: 25,
        unitCost: 30,
      },
      undefined
    );
    expect(component.showInitialStockModal()).toBe(false);
  });

  describe('Adaptabilidad Móvil con Acordeón y Tarjetas Kardex (TASK-317 / PB-028)', () => {
    it('debe renderizar las tarjetas móviles de stock y alternar el acordeón al tocar la cabecera', () => {
      const mobileContainer = fixture.nativeElement.querySelector(
        '[data-testid="mobile-stock-cards"]'
      );
      expect(mobileContainer).toBeTruthy();

      expect(component.expandedIngredientId()).toBeNull();
      expect(fixture.nativeElement.querySelector('[data-testid="accordion-body-ing-1"]')).toBeFalsy();

      const headerBtn = fixture.nativeElement.querySelector(
        '[data-testid="accordion-header-ing-1"]'
      ) as HTMLButtonElement;
      headerBtn.click();
      fixture.detectChanges();

      expect(component.expandedIngredientId()).toBe('ing-1');
      expect(fixture.nativeElement.querySelector('[data-testid="accordion-body-ing-1"]')).toBeTruthy();

      // Segundo clic colapsa el acordeón
      headerBtn.click();
      fixture.detectChanges();
      expect(component.expandedIngredientId()).toBeNull();
    });

    it('debe devolver la clase de borde semántico adecuada en getStockBorderClass()', () => {
      expect(component.getStockBorderClass(mockStock[0])).toBe('border-l-success');
      expect(component.getStockBorderClass(mockStock[1])).toBe('border-l-warning');
      expect(
        component.getStockBorderClass({
          ...mockStock[0],
          currentQuantity: 0,
        })
      ).toBe('border-l-error');
    });

    it('debe renderizar las tarjetas cronológicas móviles de Kardex cuando la pestaña activa es kardex', () => {
      component.setTab('kardex');
      fixture.detectChanges();

      const mobileKardex = fixture.nativeElement.querySelector(
        '[data-testid="mobile-kardex-cards"]'
      );
      expect(mobileKardex).toBeTruthy();
      expect(
        fixture.nativeElement.querySelector('[data-testid="mobile-kardex-card-mov-1"]')
      ).toBeTruthy();
    });

    it('debe calcular costo unitario automáticamente desde el Valor Total del Lote (TASK-635)', () => {
      component.openInitialStockModal({
        ...mockStock[0],
        currentQuantity: 0,
        averageUnitCost: 0,
      });
      component.initialQuantity.set(5);
      component.onInitialTotalCostChange(200);
      expect(component.initialUnitCost()).toBe(40);

      component.openAdjustModal(mockStock[0]);
      component.newQuantity.set(8);
      component.onAdjustTotalCostChange(160);
      expect(component.newUnitCost()).toBe(20);
    });
  });

  describe('Inventario Desacoplado, Carga Múltiple en Lote y Bitácora (TASK-713)', () => {
    const mockInventoryItems: InventoryItemDto[] = [
      {
        id: 'item-1',
        code: 'ING-0001',
        name: 'Harina 0000',
        unit: 'KG',
        itemType: 'RAW',
        baseUnitCost: 8.5,
        currentStock: 10,
        minStock: 3,
        isActive: true,
        updatedAt: '2026-11-20T15:00:00Z',
      },
      {
        id: 'item-2',
        code: 'PRE-0001',
        name: 'Salsa Demi-Glace',
        unit: 'LITER',
        itemType: 'PRE_ELABORATED',
        baseUnitCost: 22.0,
        currentStock: 1.5,
        minStock: 2,
        isActive: true,
        updatedAt: '2026-11-20T15:30:00Z',
      },
      {
        id: 'item-3',
        code: 'TER-0001',
        name: 'Gaseosa 500ml',
        unit: 'UNIT',
        itemType: 'FINISHED_GOOD',
        baseUnitCost: 4.0,
        currentStock: 24,
        minStock: 6,
        isActive: true,
        updatedAt: '2026-11-20T16:00:00Z',
      },
    ];

    const mockBatchLoads: InventoryBatchLoadDto[] = [
      {
        id: 'batch-101',
        branchId: 'branch-1',
        documentType: 'INVOICE',
        documentNumber: 'FAC-2026-01',
        supplierName: 'Molinos del Sur',
        notes: 'Compra semanal',
        totalAmount: 140.0,
        itemCount: 2,
        createdAt: '2026-11-20T18:30:00Z',
        items: [
          {
            id: 'bli-1',
            inventoryItemId: 'item-1',
            itemCode: 'ING-0001',
            itemName: 'Harina 0000',
            quantity: 10,
            totalCost: 100.0,
            unitCost: 10.0,
            kardexMovementId: 'km-1',
          },
          {
            id: 'bli-2',
            inventoryItemId: 'item-3',
            itemCode: 'TER-0001',
            itemName: 'Gaseosa 500ml',
            quantity: 10,
            totalCost: 40.0,
            unitCost: 4.0,
            kardexMovementId: 'km-2',
          },
        ],
      },
    ];

    beforeEach(() => {
      inventoryService.loadItems = () => {
        inventoryService.inventoryItems.set(mockInventoryItems);
        return of(mockInventoryItems);
      };
      inventoryService.loadBatchLoads = () => {
        inventoryService.batchLoads.set(mockBatchLoads);
        inventoryService.batchLoadsTotal.set(1);
        inventoryService.batchLoadsTotalPages.set(1);
        return of({ content: mockBatchLoads, totalElements: 1, totalPages: 1 });
      };
      component.refresh();
      fixture.detectChanges();
    });

    it('debe renderizar las 4 pestañas operativas de Inventario', () => {
      const tabs = Array.from(fixture.nativeElement.querySelectorAll('[role="tab"]')) as HTMLElement[];
      expect(tabs.length).toBe(4);
      expect(fixture.nativeElement.querySelector('[data-testid="tab-stock"]')).toBeTruthy();
      expect(fixture.nativeElement.querySelector('[data-testid="tab-batch-load"]')).toBeTruthy();
      expect(fixture.nativeElement.querySelector('[data-testid="tab-batch-history"]')).toBeTruthy();
      expect(fixture.nativeElement.querySelector('[data-testid="tab-kardex"]')).toBeTruthy();
    });

    it('debe mostrar ítems agnósticos con SKU, tipo, costo base y filtrar por código/nombre o tipo', () => {
      const table = fixture.nativeElement.querySelector('[data-testid="stock-table"]') as HTMLElement;
      expect(table.textContent).toContain('ING-0001');
      expect(table.textContent).toContain('PRE-0001');
      expect(table.textContent).toContain('Pre-elaborado');
      expect(table.textContent).toContain('Producto terminado');
      expect(table.textContent).toContain('Bs. 22.00');

      component.searchQuery.set('PRE-0001');
      expect(component.filteredInventoryItems().length).toBe(1);
      expect(component.filteredInventoryItems()[0].name).toBe('Salsa Demi-Glace');

      component.searchQuery.set('');
      component.selectedItemTypeFilter.set('FINISHED_GOOD');
      expect(component.filteredInventoryItems().length).toBe(1);
      expect(component.filteredInventoryItems()[0].code).toBe('TER-0001');
    });

    it('debe crear y editar un ítem agnóstico de inventario desde el modal', () => {
      const createSpy = vi
        .spyOn(inventoryService, 'createItem')
        .mockReturnValue(of({ ...mockInventoryItems[1], id: 'item-new', code: 'PRE-0002' }));
      const updateSpy = vi
        .spyOn(inventoryService, 'updateItem')
        .mockReturnValue(of({ ...mockInventoryItems[1], baseUnitCost: 25 }));

      component.openCreateItemModal();
      expect(component.showItemModal()).toBe(true);
      component.itemForm.code = 'PRE-0002';
      component.itemForm.name = 'Fondo Oscuro';
      component.itemForm.unit = 'LITER';
      component.itemForm.itemType = 'PRE_ELABORATED';
      component.itemForm.baseUnitCost = 18;
      component.itemForm.minStock = 2;
      component.saveInventoryItem();

      expect(createSpy).toHaveBeenCalledWith(
        expect.objectContaining({
          code: 'PRE-0002',
          name: 'Fondo Oscuro',
          unit: 'LITER',
          itemType: 'PRE_ELABORATED',
          baseUnitCost: 18,
        })
      );
      expect(component.showItemModal()).toBe(false);

      component.openEditItemModal(mockInventoryItems[1]);
      expect(component.editingItemId()).toBe('item-2');
      component.itemForm.baseUnitCost = 25;
      component.saveInventoryItem();

      expect(updateSpy).toHaveBeenCalledWith(
        'item-2',
        expect.objectContaining({
          code: 'PRE-0001',
          baseUnitCost: 25,
        })
      );
    });

    it('debe recalcular costo unitario/total en Carga Múltiple y enviar payload atómico', () => {
      const batchSpy = vi
        .spyOn(inventoryService, 'createBatchLoad')
        .mockReturnValue(of(mockBatchLoads[0]));

      component.setTab('batch-load');
      fixture.detectChanges();

      component.batchDocumentType.set('INVOICE');
      component.batchDocumentNumber.set('FAC-777');
      component.batchSupplierName.set('Distribuidora Andina');
      component.batchNotes.set('Reposición semanal');

      // Línea 1: entrada por Costo Total (10 KG a 100 Bs -> unitCost = 10)
      const row1Id = component.batchLines()[0].rowId;
      component.onBatchLineSkuInput(row1Id, 'ing-0001');
      expect(component.batchLines()[0].inventoryItemId).toBe('item-1');
      component.onBatchLineQuantityChange(row1Id, 10);
      component.onBatchLineTotalCostChange(row1Id, 100);
      expect(component.batchLines()[0].unitCost).toBe(10);

      // Cambiar cantidad manteniendo Costo Total: 20 KG -> unitCost = 5
      component.onBatchLineQuantityChange(row1Id, 20);
      expect(component.batchLines()[0].unitCost).toBe(5);

      // Línea 2: entrada por Costo Unitario (5 UNIT a 6 Bs -> totalCost = 30)
      component.addBatchLine();
      const row2Id = component.batchLines()[1].rowId;
      component.onBatchLineSelectItem(row2Id, 'item-3');
      component.onBatchLineQuantityChange(row2Id, 5);
      component.onBatchLineUnitCostChange(row2Id, 6);
      expect(component.batchLines()[1].totalCost).toBe(30);

      // Subtotal general = 100 + 30 = 130
      expect(component.batchSubtotal()).toBe(130);

      component.submitBatchLoad();

      expect(batchSpy).toHaveBeenCalledWith(
        {
          branchId: null,
          documentType: 'INVOICE',
          documentNumber: 'FAC-777',
          supplierName: 'Distribuidora Andina',
          notes: 'Reposición semanal',
          items: [
            { inventoryItemId: 'item-1', itemCode: 'ING-0001', quantity: 20, totalCost: 100 },
            { inventoryItemId: 'item-3', itemCode: 'TER-0001', quantity: 5, unitCost: 6 },
          ],
        },
        undefined
      );
      expect(component.batchLines().length).toBe(1);
      expect(component.batchDocumentNumber()).toBe('');
    });

    it('debe validar líneas incompletas en Carga Múltiple antes de enviar al servidor', () => {
      const batchSpy = vi.spyOn(inventoryService, 'createBatchLoad');
      component.setTab('batch-load');
      component.submitBatchLoad();

      expect(batchSpy).not.toHaveBeenCalled();
      expect(component.batchFormError()).toContain('requiere seleccionar un ítem');
    });

    it('debe visualizar la Bitácora de Cargas con formato dd/MM/yyyy HH:mm y abrir el detalle por línea', () => {
      const getByIdSpy = vi
        .spyOn(inventoryService, 'getBatchLoadById')
        .mockReturnValue(of(mockBatchLoads[0]));

      component.setTab('batch-history');
      fixture.detectChanges();

      const historyTable = fixture.nativeElement.querySelector('[data-testid="batch-loads-table"]') as HTMLElement;
      expect(historyTable).toBeTruthy();
      expect(historyTable.textContent).toContain('FAC-2026-01');
      expect(historyTable.textContent).toContain('Molinos del Sur');
      expect(historyTable.textContent).toContain('20/11/2026 14:30');
      expect(historyTable.textContent).toContain('Bs. 140.00');

      const detailBtn = fixture.nativeElement.querySelector(
        '[data-testid="batch-detail-btn-batch-101"] button'
      ) as HTMLButtonElement;
      expect(detailBtn).toBeTruthy();
      detailBtn.click();
      fixture.detectChanges();

      expect(getByIdSpy).toHaveBeenCalledWith('batch-101');
      expect(component.showBatchDetailModal()).toBe(true);
      const detailTable = fixture.nativeElement.querySelector(
        '[data-testid="batch-detail-items-table"]'
      ) as HTMLElement;
      expect(detailTable.textContent).toContain('ING-0001');
      expect(detailTable.textContent).toContain('Harina 0000');
      expect(detailTable.textContent).toContain('TER-0001');
    });

    it('debe enviar catalogTarget=DIRECT_SELLABLE al crear ítem y por línea en Carga Múltiple (TASK-915)', () => {
      const createSpy = vi.spyOn(inventoryService, 'createItem').mockReturnValue(
        of({
          id: 'inv-new-1',
          code: 'PRO-01',
          name: 'Bebida Isotónica',
          unit: 'UNIT',
          itemType: 'FINISHED_GOOD',
          baseUnitCost: 6,
          currentStock: 10,
          minStock: 2,
          isActive: true,
        })
      );
      component.catalogCategories.set([{ id: 'cat-1', name: 'Bebidas', sortOrder: 1 }]);
      component.openCreateItemModal();
      component.itemForm.name = 'Bebida Isotónica';
      component.itemForm.code = 'PRO-01';
      component.itemForm.unit = 'UNIT';
      component.itemForm.catalogTarget = 'DIRECT_SELLABLE';
      component.itemForm.catalogCategoryId = 'cat-1';
      component.itemForm.catalogSalePrice = 12;
      component.saveInventoryItem();

      expect(createSpy).toHaveBeenCalledWith(
        expect.objectContaining({
          name: 'Bebida Isotónica',
          catalogTarget: 'DIRECT_SELLABLE',
          catalogCategoryId: 'cat-1',
          catalogSalePrice: 12,
        })
      );

      const batchSpy = vi.spyOn(inventoryService, 'createBatchLoad').mockReturnValue(of(mockBatchLoads[0]));
      component.setTab('batch-load');
      const rowId = component.batchLines()[0].rowId;
      component.onBatchLineSelectItem(rowId, 'item-1');
      component.onBatchLineQuantityChange(rowId, 5);
      component.onBatchLineTotalCostChange(rowId, 40);
      component.onBatchLineCatalogTargetChange(rowId, 'RAW_MATERIAL');
      component.submitBatchLoad();

      expect(batchSpy).toHaveBeenCalledWith(
        expect.objectContaining({
          items: [
            expect.objectContaining({
              inventoryItemId: 'item-1',
              catalogTarget: 'RAW_MATERIAL',
            }),
          ],
        }),
        undefined
      );
    });

    it('migra los modales de Ítem (2 pasos), Detalle de Lote, Ajuste y Stock Inicial a <app-drawer pageDrawer>', () => {
      component.openCreateItemModal();
      fixture.detectChanges();
      const itemDrawer = fixture.nativeElement.querySelector('app-drawer[data-testid="item-drawer"]');
      expect(itemDrawer).toBeTruthy();
      expect(itemDrawer?.hasAttribute('pageDrawer')).toBe(true);
      expect(fixture.nativeElement.querySelector('[data-testid="item-step-1"]')).toBeTruthy();
      expect(fixture.nativeElement.querySelector('[data-testid="item-step-2"]')).toBeTruthy();
      component.closeItemModal();

      component.openBatchDetail(mockBatchLoads[0]);
      fixture.detectChanges();
      expect(fixture.nativeElement.querySelector('app-drawer[data-testid="batch-detail-drawer"]')).toBeTruthy();
      component.closeBatchDetailModal();

      component.openQuickAdjustForItem(mockInventoryItems[0]);
      fixture.detectChanges();
      expect(fixture.nativeElement.querySelector('app-drawer[data-testid="adjust-drawer"]')).toBeTruthy();
      component.closeAdjustModal();

      component.openInitialStockModal();
      fixture.detectChanges();
      expect(fixture.nativeElement.querySelector('app-drawer[data-testid="initial-stock-drawer"]')).toBeTruthy();
    });

    it('reemplaza el datalist de Código SKU en Carga Múltiple por <app-searchable-select> buscable por SKU parcial', () => {
      component.setTab('batch-load');
      fixture.detectChanges();

      expect(fixture.nativeElement.querySelector('datalist#batch-sku-options')).toBeFalsy();
      const skuSelectHost = fixture.nativeElement.querySelector('[data-testid="batch-line-sku-select-0"]');
      expect(skuSelectHost).toBeTruthy();

      const trigger = fixture.nativeElement.querySelector('[data-testid="batch-line-sku-select-0-trigger"]') as HTMLButtonElement;
      trigger.click();
      fixture.detectChanges();

      const searchInput = fixture.nativeElement.querySelector('[data-testid="batch-line-sku-select-0-search"]') as HTMLInputElement;
      expect(searchInput).toBeTruthy();
      searchInput.value = 'PRE-0001';
      searchInput.dispatchEvent(new Event('input'));
      fixture.detectChanges();

      const preOption = fixture.nativeElement.querySelector('[data-testid="batch-line-sku-select-0-option-item-2"]') as HTMLButtonElement;
      expect(preOption).toBeTruthy();
      preOption.click();
      fixture.detectChanges();

      expect(component.batchLines()[0].inventoryItemId).toBe('item-2');
      expect(component.batchLines()[0].itemCode).toBe('PRE-0001');
    });
  });

  describe('Wave 1 Lifecycle: Pausa, Soft Delete con Impacto y Archivados en Inventario (TASK-1028)', () => {
    const sampleItem: InventoryItemDto = {
      id: 'inv-life-1',
      code: 'INS-50',
      name: 'Tomate Fresco',
      unit: 'KG',
      itemType: 'RAW',
      baseUnitCost: 8,
      currentStock: 5,
      minStock: 2,
      isActive: true,
    };

    it('evalúa impacto previo y ejecuta pausa o eliminación suave del ítem de inventario', () => {
      const impactSpy = vi.spyOn(inventoryService, 'getItemLifecycleImpact').mockReturnValue(
        of({
          entityType: 'INVENTORY_ITEM',
          entityId: 'inv-life-1',
          entityName: 'Tomate Fresco',
          action: 'DELETE',
          canProceed: true,
          blockers: [],
          strictDependents: [],
          compatibleDependents: [],
          warnings: ['Tiene 5.0000 KG en almacén.'],
          availableResolutions: [],
          hasLinkedInventory: false,
        })
      );
      const deleteSpy = vi.spyOn(inventoryService, 'deleteItem').mockReturnValue(of(void 0));

      component.openItemLifecycleAction(sampleItem, 'DELETE');
      expect(impactSpy).toHaveBeenCalledWith('inv-life-1', 'DELETE');
      expect(component.showLifecycleModal()).toBe(true);

      component.onLifecycleConfirm({ resolution: 'KEEP_DEPENDENTS' });
      expect(deleteSpy).toHaveBeenCalledWith('inv-life-1', { resolution: 'KEEP_DEPENDENTS' });
      expect(component.showLifecycleModal()).toBe(false);
    });

    it('pausa/reactiva y consulta/restaura ítems desde Archivados de inventario', () => {
      vi.spyOn(inventoryService, 'getItemLifecycleImpact').mockReturnValue(
        of({
          entityType: 'INVENTORY_ITEM',
          entityId: 'inv-life-1',
          entityName: 'Tomate Fresco',
          action: 'DISABLE',
          canProceed: true,
          blockers: [],
          strictDependents: [],
          compatibleDependents: [],
          warnings: [],
          availableResolutions: [],
          hasLinkedInventory: false,
        })
      );
      const statusSpy = vi
        .spyOn(inventoryService, 'updateItemStatus')
        .mockReturnValue(of({ ...sampleItem, isActive: false }));

      component.openItemLifecycleAction(sampleItem, 'DISABLE');
      component.onLifecycleConfirm({ resolution: 'PAUSE_STRICT_DEPENDENTS' });
      expect(statusSpy).toHaveBeenCalledWith('inv-life-1', {
        isActive: false,
        execution: { resolution: 'PAUSE_STRICT_DEPENDENTS' },
      });

      expect(fixture.nativeElement.querySelector('[data-testid="open-archived-inventory-btn"]')).toBeFalsy();

      const authService = TestBed.inject(AuthService);
      inventoryService.loadItems = () => {
        inventoryService.inventoryItems.set([sampleItem]);
        return of([sampleItem]);
      };
      inventoryService.inventoryItems.set([sampleItem]);
      authService.currentUser.set({
        id: 'u-mgr',
        tenantId: 'tenant-1',
        branchId: 'branch-1',
        username: 'gerente',
        role: 'BRANCH_MANAGER',
        permissions: ['inventory:read', 'inventory:adjust'],
      } as never);
      fixture.detectChanges();

      expect(component.canDeleteInventory()).toBe(false);
      expect(fixture.nativeElement.querySelector('[data-testid^="delete-item-btn-"]')).toBeFalsy();

      authService.currentUser.set({
        id: 'u-mgr-del',
        tenantId: 'tenant-1',
        branchId: 'branch-1',
        username: 'gerente_del',
        role: 'BRANCH_MANAGER',
        permissions: ['inventory:read', 'inventory:adjust', 'inventory:delete'],
      } as never);
      fixture.detectChanges();

      expect(component.canDeleteInventory()).toBe(true);
      expect(fixture.nativeElement.querySelector('[data-testid="delete-item-btn-inv-life-1"]')).toBeTruthy();
    });
  });
});
