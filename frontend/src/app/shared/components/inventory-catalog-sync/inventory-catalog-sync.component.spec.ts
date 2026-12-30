import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { vi } from 'vitest';
import { InventoryCatalogSyncComponent } from './inventory-catalog-sync.component';
import { CatalogService } from '../../../core/services/catalog.service';
import { CategoryDto } from '../../../core/models/catalog.models';

describe('InventoryCatalogSyncComponent', () => {
  let fixture: ComponentFixture<InventoryCatalogSyncComponent>;
  let component: InventoryCatalogSyncComponent;
  let catalogServiceSpy: {
    getUnlinkedInventory: ReturnType<typeof vi.fn>;
    getUnlinkedCatalog: ReturnType<typeof vi.fn>;
    publishFromInventory: ReturnType<typeof vi.fn>;
    linkToInventory: ReturnType<typeof vi.fn>;
  };

  const categories: CategoryDto[] = [
    { id: 'cat-b', tenantId: 't1', name: 'Bebidas', icon: 'cup-hot', sortOrder: 1, codePrefix: 'BEB', isActive: true } as CategoryDto,
    { id: 'cat-g', tenantId: 't1', name: 'General', icon: 'tag', sortOrder: 0, codePrefix: 'GEN', isActive: true } as CategoryDto,
  ];

  beforeEach(async () => {
    catalogServiceSpy = {
      getUnlinkedInventory: vi.fn().mockReturnValue(
        of([
          { inventoryItemId: 'i-1', code: 'AGUA-1', name: 'Agua Mineral', unit: 'UNIT', itemNature: 'MERCHANDISE', baseUnitCost: 3, currentStock: 15 },
          { inventoryItemId: 'i-2', code: 'HAR-1', name: 'Harina', unit: 'KG', itemNature: 'RAW_MATERIAL', baseUnitCost: 5, currentStock: 10 },
        ])
      ),
      getUnlinkedCatalog: vi.fn().mockReturnValue(
        of([{ dishId: 'd-1', code: 'PROT-1', name: 'Proteína Barra', categoryId: 'cat-g', basePrice: 12 }])
      ),
      publishFromInventory: vi.fn().mockReturnValue(of({ created: 1, skipped: 0, errors: [] })),
      linkToInventory: vi.fn().mockReturnValue(of({ created: 1, skipped: 0, errors: [] })),
    };

    await TestBed.configureTestingModule({
      imports: [InventoryCatalogSyncComponent],
      providers: [{ provide: CatalogService, useValue: catalogServiceSpy }],
    }).compileComponents();

    fixture = TestBed.createComponent(InventoryCatalogSyncComponent);
    component = fixture.componentInstance;
    fixture.componentRef.setInput('catalogCategories', categories);
    fixture.detectChanges();
  });

  it('filtra por MERCHANDISE por defecto, usa categoría con menor sortOrder y exige precio > 0', () => {
    expect(component.defaultCategoryId()).toBe('cat-g');
    expect(component.filteredInvRows().length).toBe(1);
    expect(component.filteredInvRows()[0].code).toBe('AGUA-1');

    // Cambiar filtro a todas las naturalezas
    component.natureFilter.set('ALL');
    expect(component.filteredInvRows().length).toBe(2);

    // Seleccionar todos y verificar bloqueo sin precio > 0
    component.toggleAllVisibleInv(true);
    expect(component.selectedInvCount()).toBe(2);
    expect(component.invalidSelectedInvCount()).toBe(2);

    // Deseleccionar todos
    component.toggleAllVisibleInv(false);
    expect(component.selectedInvCount()).toBe(0);
  });

  it('publica artículos seleccionados de Inventario a Catálogo y vincula Catálogo a Inventario', () => {
    component.toggleInvRow('i-1', true);
    component.invRows.update((rows) =>
      rows.map((r) => (r.inventoryItemId === 'i-1' ? { ...r, salePrice: 8 } : r))
    );
    component.submit();

    expect(catalogServiceSpy.publishFromInventory).toHaveBeenCalledWith({
      branchId: null,
      items: [{ inventoryItemId: 'i-1', categoryId: 'cat-g', salePrice: 8 }],
    });

    // Cambiar dirección a Catálogo -> Inventario
    component.setDirection('catalog-to-inventory');
    fixture.detectChanges();
    expect(component.filteredCatRows().length).toBe(1);
    component.toggleAllVisibleCat(true);
    component.submit();

    expect(catalogServiceSpy.linkToInventory).toHaveBeenCalledWith({
      branchId: null,
      items: [{ dishId: 'd-1', unit: 'UNIT', initialStock: 0, unitCost: 0 }],
    });
  });
});
