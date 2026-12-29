import { TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';
import { PosHeldCartsService } from './pos-held-carts.service';
import { AuthService } from './auth.service';
import { BranchContextService } from './branch-context.service';

describe('PosHeldCartsService', () => {
  let service: PosHeldCartsService;
  const mockAuthService = {
    currentUser: signal<{ id: string; tenantId: string; branchId: string } | null>({
      id: 'user-1',
      tenantId: 'tenant-1',
      branchId: 'branch-1',
    }),
  };
  const mockBranchService = {
    activeBranchId: signal<string | null>('branch-1'),
  };

  beforeEach(() => {
    localStorage.clear();
    mockAuthService.currentUser.set({ id: 'user-1', tenantId: 'tenant-1', branchId: 'branch-1' });
    mockBranchService.activeBranchId.set('branch-1');

    TestBed.configureTestingModule({
      providers: [
        PosHeldCartsService,
        { provide: AuthService, useValue: mockAuthService },
        { provide: BranchContextService, useValue: mockBranchService },
      ],
    });
    service = TestBed.inject(PosHeldCartsService);
    service.setContext('tenant-1', 'branch-1', 'user-1');
  });

  afterEach(() => {
    localStorage.clear();
  });

  it('debe almacenar y recuperar carritos en espera aislados por tenant/sucursal/usuario', () => {
    const parked = service.parkCart({
      label: 'Mateo Morales · Plan Mensual',
      source: 'CUSTOMERS',
      customer: { id: 'cust-1', fullName: 'Mateo Morales', documentNumber: '778899' },
      items: [
        { dishId: 'dish-1', code: 'MEM-MES', name: 'Membresía Mensual', unitPrice: 250, quantity: 1 },
      ],
    });

    expect(parked.id).toBeTruthy();
    expect(service.heldCount()).toBe(1);
    expect(service.heldCarts()[0].customer?.fullName).toBe('Mateo Morales');
    expect(localStorage.getItem('pos_held_carts_v1:tenant-1:branch-1:user-1')).toContain('Membresía Mensual');

    // Cambiar de usuario aísla completamente la lista
    service.setContext('tenant-1', 'branch-1', 'user-2');
    expect(service.heldCount()).toBe(0);

    // Volver a user-1 recarga desde localStorage
    service.setContext('tenant-1', 'branch-1', 'user-1');
    expect(service.heldCount()).toBe(1);
  });

  it('debe eliminar un carrito en espera por id', () => {
    const first = service.parkCart({
      label: 'Carrito 1',
      source: 'POS',
      items: [{ dishId: 'd-1', code: 'C1', name: 'Agua', unitPrice: 10, quantity: 1 }],
    });
    const second = service.parkCart({
      label: 'Carrito 2',
      source: 'SUBSCRIPTIONS',
      items: [{ dishId: 'd-2', code: 'C2', name: 'Plan VIP', unitPrice: 300, quantity: 1 }],
    });

    expect(service.heldCount()).toBe(2);
    service.removeCart(first.id);
    expect(service.heldCount()).toBe(1);
    expect(service.heldCarts()[0].id).toBe(second.id);
  });

  it('debe preparar y consumir un handoff inmediato hacia POS', () => {
    service.stageImmediateCheckout({
      label: 'Alta de Socio · Plan Trimestral',
      source: 'CUSTOMERS',
      customer: { id: 'cust-9', fullName: 'Lucía Fernández' },
      items: [{ dishId: 'dish-trim', code: 'TRIM-1', name: 'Plan Trimestral', unitPrice: 650, quantity: 1 }],
    });

    const peeked = service.peekImmediateCheckout();
    expect(peeked?.customer?.id).toBe('cust-9');
    expect(peeked?.items[0].dishId).toBe('dish-trim');

    const consumed = service.consumeImmediateCheckout();
    expect(consumed?.customer?.id).toBe('cust-9');
    expect(service.peekImmediateCheckout()).toBeNull();
  });

  it('debe tolerar JSON corrupto en localStorage sin lanzar excepción', () => {
    localStorage.setItem('pos_held_carts_v1:tenant-1:branch-1:user-1', '{corrupto');
    service.setContext('tenant-1', 'branch-1', 'user-1');
    expect(service.heldCarts()).toEqual([]);
    expect(service.heldCount()).toBe(0);
  });
});
