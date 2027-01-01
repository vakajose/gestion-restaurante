import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { StoredProductDto, WarehouseDto } from '../../../core/models/warehouse.models';
import { InventoryWarehousesTabComponent } from './inventory-warehouses-tab.component';

const counter: WarehouseDto = {
  id: 'w-counter', branchId: 'b1', name: 'Mostrador', type: 'COUNTER', defaultSalesPoint: true, active: true,
};
const storage: WarehouseDto = {
  id: 'w-storage', branchId: 'b1', name: 'Almacén', type: 'STORAGE', defaultSalesPoint: false, active: true,
};
const water: StoredProductDto = {
  inventoryItemId: 'i-water', itemCode: 'AGU-1', itemName: 'Agua 600 ml', unit: 'UNIT', quantity: 24,
  lots: [{ lotCode: 'L-77', expirationDate: '2027-03-15', quantity: 24 }],
};

describe('InventoryWarehousesTabComponent', () => {
  let fixture: ComponentFixture<InventoryWarehousesTabComponent>;
  let component: InventoryWarehousesTabComponent;
  let http: HttpTestingController;

  const el = () => fixture.nativeElement as HTMLElement;
  const byTestId = <T extends HTMLElement = HTMLElement>(id: string) => el().querySelector<T>(`[data-testid="${id}"]`);
  const click = (id: string) => {
    const host = byTestId(id)!;
    (host.querySelector('button') ?? host).click();
    fixture.detectChanges();
  };
  const type = (id: string, value: string) => {
    const field = byTestId<HTMLInputElement>(id)!;
    field.value = value;
    field.dispatchEvent(new Event(field.tagName === 'SELECT' ? 'change' : 'input'));
    fixture.detectChanges();
  };
  const disabled = (id: string) => byTestId(id)!.querySelector('button')!.disabled;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [InventoryWarehousesTabComponent],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    fixture = TestBed.createComponent(InventoryWarehousesTabComponent);
    component = fixture.componentInstance;
    http = TestBed.inject(HttpTestingController);
    fixture.componentRef.setInput('branchId', 'b1');
    fixture.componentRef.setInput('canTransfer', true);
    fixture.componentRef.setInput('canManage', true);
    fixture.detectChanges();
    http.expectOne('/api/v1/inventory/warehouses?branchId=b1').flush([counter, storage]);
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  function openStorage(): void {
    click('warehouse-open-w-storage');
    http.expectOne('/api/v1/inventory/warehouses/w-storage/stock').flush([water]);
    fixture.detectChanges();
  }

  function openTransferFromStorage(): void {
    openStorage();
    component.openTransfer();
    fixture.detectChanges();
    http.expectOne('/api/v1/inventory/warehouses/w-storage/stock').flush([water]);
    fixture.detectChanges();
  }

  it('lista los lugares y marca de cuál descuentan las ventas', () => {
    const rows = [...el().querySelectorAll('[data-testid="warehouse-row"]')].map((r) => r.textContent ?? '');

    expect(rows).toHaveLength(2);
    expect(rows[0]).toContain('Mostrador');
    expect(rows[0]).toContain('Aquí se vende');
    expect(rows[1]).toContain('Almacén');
    expect(rows[1]).not.toContain('Aquí se vende');
  });

  it('muestra el stock del lugar abierto con su lote y vencimiento', () => {
    openStorage();

    expect(component.openedPlace()?.name).toBe('Almacén');
    const row = byTestId('warehouse-stock-row')!.textContent!;
    expect(row).toContain('Agua 600 ml');
    expect(row).toContain('24');
    expect(row).toContain('L-77');
    expect(row).toContain('15/03/2027');

    component.closePlace();
    fixture.detectChanges();
    expect(byTestId('warehouse-stock-row')).toBeNull();
  });

  it('no deja trasladar más de lo que tiene el origen', () => {
    openTransferFromStorage();
    type('transfer-destination', 'w-counter');
    type('transfer-product-0', 'i-water');

    type('transfer-quantity-0', '25');
    expect(disabled('transfer-confirm')).toBe(true);
    expect(byTestId('transfer-line-error-0')!.textContent).toContain('Solo hay 24');

    type('transfer-quantity-0', '24');
    expect(disabled('transfer-confirm')).toBe(false);
  });

  it('traslada y, al reintentar tras un fallo, repite el mismo identificador', () => {
    openTransferFromStorage();
    type('transfer-destination', 'w-counter');
    type('transfer-product-0', 'i-water');
    type('transfer-quantity-0', '6');

    click('transfer-confirm');
    const first = http.expectOne('/api/v1/inventory/warehouses/transfers');
    expect(first.request.body).toMatchObject({
      sourceWarehouseId: 'w-storage',
      destinationWarehouseId: 'w-counter',
      lines: [{ inventoryItemId: 'i-water', quantity: 6 }],
    });
    first.flush({ detail: 'No hay suficiente' }, { status: 409, statusText: 'Conflict' });
    fixture.detectChanges();
    expect(byTestId('transfer-error')!.textContent).toContain('No hay suficiente');

    click('transfer-confirm');
    const second = http.expectOne('/api/v1/inventory/warehouses/transfers');
    expect(second.request.body.clientTransferId).toBe(first.request.body.clientTransferId);
    second.flush(null);
    http.expectOne('/api/v1/inventory/warehouses/w-storage/stock').flush([{ ...water, quantity: 18 }]);
    fixture.detectChanges();

    expect(byTestId('transfer-confirm')).toBeNull();
    expect(byTestId('warehouse-stock-row')!.textContent).toContain('18');
  });

  it('crea un mostrador', () => {
    component.openCreate();
    fixture.detectChanges();
    type('warehouse-name', 'Mostrador 2');
    type('warehouse-type', 'COUNTER');
    click('warehouse-save');

    const request = http.expectOne('/api/v1/inventory/warehouses?branchId=b1');
    expect(request.request.body).toEqual({ name: 'Mostrador 2', type: 'COUNTER' });
    request.flush({ ...counter, id: 'w-2', name: 'Mostrador 2', defaultSalesPoint: false });
    http.expectOne('/api/v1/inventory/warehouses?branchId=b1').flush([counter, storage]);
  });

  it('no permite desactivar el lugar donde se vende', () => {
    click('warehouse-edit-w-counter');

    expect(byTestId<HTMLInputElement>('warehouse-active')!.disabled).toBe(true);
    expect(el().textContent).toContain('no se puede desactivar');
  });

  it('sin permiso de administrar no ofrece editar', () => {
    fixture.componentRef.setInput('canManage', false);
    fixture.detectChanges();

    expect(byTestId('warehouse-edit-w-storage')).toBeNull();
  });
});
