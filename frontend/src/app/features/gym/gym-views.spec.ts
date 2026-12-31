import { TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { vi } from 'vitest';
import { MembersComponent } from './members/members.component';
import { PlansComponent } from './plans/plans.component';
import { ReceptionComponent } from './reception/reception.component';
import { KioskComponent } from './kiosk/kiosk.component';
import { CustomerService } from '../../core/services/customer.service';
import { SubscriptionService } from '../../core/services/subscription.service';
import { AccessControlService } from '../../core/services/access-control.service';
import { CatalogService } from '../../core/services/catalog.service';
import { BranchContextService } from '../../core/services/branch-context.service';
import { AuthService } from '../../core/services/auth.service';
import { VerticalProfileService } from '../../core/services/vertical-profile.service';
import { ConfigurationService } from '../../core/services/configuration.service';
import { AccessAudioService } from '../../core/services/access-audio.service';
import { FinanceService } from '../../core/services/finance.service';
import { PosHeldCartsService } from '../../core/services/pos-held-carts.service';
import { AttributionService } from '../../core/services/attribution.service';
import { SchedulingService } from '../../core/services/scheduling.service';
import { Router } from '@angular/router';

describe('Gym Feature Views Suite (N2)', () => {
  const customerMock = {
    listCustomers: vi.fn().mockReturnValue(
      of({
        content: [
          {
            id: 'cust-1',
            tenantId: 't1',
            homeBranchId: 'b1',
            documentType: 'CI',
            documentNumber: '8392012',
            fullName: 'Mateo Morales',
            phone: '+59170000001',
            status: 'ACTIVE',
            fitnessProfile: { emergencyContactName: 'Elena Morales' },
          },
        ],
        totalElements: 1,
        totalPages: 1,
        size: 50,
        number: 0,
      })
    ),
    loadDirectory: vi.fn().mockReturnValue(of([])),
    createCustomer: vi.fn(),
    updateCustomer: vi.fn(),
    updateStatus: vi.fn().mockReturnValue(of({ id: 'cust-1', status: 'INACTIVE' })),
    getCustomerLifecycleImpact: vi.fn().mockReturnValue(
      of({
        entityType: 'CUSTOMER',
        entityId: 'cust-1',
        entityName: 'Mateo Morales',
        action: 'DELETE',
        canProceed: true,
        blockers: [],
        strictDependents: [],
        compatibleDependents: [],
        warnings: ['Se revocarán credenciales activas.'],
        availableResolutions: [],
        hasLinkedInventory: false,
      })
    ),
    deleteCustomer: vi.fn().mockReturnValue(of(void 0)),
    uploadPhoto: vi.fn(),
  };

  const subscriptionMock = {
    listPlans: vi.fn().mockReturnValue(
      of([
        {
          id: 'plan-1',
          tenantId: 't1',
          name: 'Plan Mensual Full',
          planMode: 'DURATION',
          durationDays: 30,
          branchScope: 'ALL_BRANCHES',
          allowedBranchIds: [],
          allowFreeze: true,
          maxFreezeDays: 15,
          selectionPriority: 100,
          isActive: true,
          triggers: [],
        },
      ])
    ),
    createPlan: vi.fn(),
    updatePlan: vi.fn(),
    replaceTriggers: vi.fn(),
    togglePlanStatus: vi.fn().mockReturnValue(of({ id: 'plan-1', isActive: false })),
    getPlanLifecycleImpact: vi.fn().mockReturnValue(
      of({
        entityType: 'MEMBERSHIP_PLAN',
        entityId: 'plan-1',
        entityName: 'Plan Mensual Full',
        action: 'DELETE',
        canProceed: false,
        blockers: [{ code: 'ACTIVE_SUBSCRIPTIONS', message: 'Existen suscripciones vigentes.' }],
        strictDependents: [],
        compatibleDependents: [
          {
            entityType: 'DISH',
            entityId: 'dish-vip',
            entityName: 'Membresía VIP POS',
            severity: 'COMPATIBLE',
            reason: 'Vendible POS asociado.',
          },
        ],
        warnings: [],
        availableResolutions: [],
        hasLinkedInventory: false,
      })
    ),
    deletePlan: vi.fn().mockReturnValue(of(void 0)),
    createManual: vi.fn(),
    createManualSubscription: vi.fn(),
    listSubscriptions: vi.fn().mockReturnValue(of([])),
    getKpis: vi.fn().mockReturnValue(
      of({
        activeCount: 4,
        scheduledCount: 1,
        frozenCount: 1,
        expiringSoonCount: 2,
        expiredCount: 0,
      })
    ),
  };

  const accessMock = {
    pendingSyncCount: () => 0,
    getCustomerCredentials: vi.fn().mockReturnValue(
      of([
        {
          id: 'cred-1',
          customerId: 'cust-1',
          credentialType: 'QR_DIGITAL',
          credentialValue: 'GYM-QR-TEST-001',
          isActive: true,
        },
      ])
    ),
    listLogs: vi.fn().mockReturnValue(
      of({
        content: [
          {
            id: 'log-den-1',
            tenantId: 't1',
            branchId: 'b1',
            customerName: 'Carlos Ruiz',
            credentialType: 'CI',
            credentialTypeLabel: 'Carnet (CI)',
            credentialValueMasked: '8392012',
            decision: 'DENIED',
            decisionLabel: 'Denegado',
            denialReason: 'NO_SUBSCRIPTIONS',
            denialReasonLabel: 'Sin suscripción vigente',
            checkedInAt: '2026-12-17T14:00:00Z',
          },
        ],
        totalElements: 1,
        totalPages: 1,
        size: 25,
        number: 0,
      })
    ),
    refreshPendingCount: vi.fn().mockResolvedValue(0),
    checkInWithOfflineFallback: vi.fn().mockResolvedValue({
      logId: 'log-1',
      decision: 'GRANTED',
      decisionLabel: 'Permitido',
      message: 'Bienvenido Mateo Morales',
      customerId: 'cust-1',
      customerName: 'Mateo Morales',
      planName: 'Plan Mensual Full',
      daysRemaining: 25,
      expiringSoon: false,
      checkedInAt: '2026-11-27T14:00:00Z',
    }),
  };

  const attributionMock = {
    listVisits: vi.fn(),
    getPlanDisciplines: vi.fn(),
    savePlanDisciplines: vi.fn(),
    getSchedules: vi.fn(),
    disciplineWarnings: vi.fn(),
  };

  const schedulingMock = {
    listDisciplines: vi.fn(),
    listSpaces: vi.fn(),
    listTemplates: vi.fn(),
  };

  const authMock = {
    enableKioskKeepAlive: vi.fn(),
    disableKioskKeepAlive: vi.fn(),
    logout: vi.fn(),
    hasPermission: vi.fn().mockReturnValue(true),
    hasRole: vi.fn().mockReturnValue(true),
    currentUser: () => ({ id: 'u1', tenantId: 't1', branchId: 'b1' }),
  };

  const branchContextMock = {
    activeBranchId: () => 'b1',
    activeBranch: () => ({ id: 'b1', name: 'Sucursal Norte', timezone: 'America/La_Paz' }),
    branches: () => [
      { id: 'b1', name: 'Sucursal Norte' },
      { id: 'b2', name: 'Sucursal Sur' },
    ],
    clear: vi.fn(),
  };

  const verticalProfileMock = {
    clear: vi.fn(),
  };

  beforeEach(async () => {
    vi.clearAllMocks();
    localStorage.clear();
    authMock.hasPermission.mockReturnValue(true);
    authMock.hasRole.mockReturnValue(true);
    attributionMock.listVisits.mockReset().mockReturnValue(of([]));
    attributionMock.getPlanDisciplines.mockReset().mockReturnValue(of([]));
    attributionMock.savePlanDisciplines.mockReset().mockReturnValue(of([]));
    attributionMock.getSchedules.mockReset().mockReturnValue(of([]));
    attributionMock.disciplineWarnings.mockReset().mockReturnValue(of([]));
    schedulingMock.listDisciplines.mockReset().mockReturnValue(of([{ id: 'cf', name: 'CrossFit', branchId: null }]));
    schedulingMock.listSpaces.mockReset().mockReturnValue(of([]));
    schedulingMock.listTemplates.mockReset().mockReturnValue(of([]));
    await TestBed.configureTestingModule({
      imports: [MembersComponent, PlansComponent, ReceptionComponent, KioskComponent],
      providers: [
        provideRouter([]),
        { provide: AttributionService, useValue: attributionMock },
        { provide: SchedulingService, useValue: schedulingMock },
        { provide: CustomerService, useValue: customerMock },
        { provide: SubscriptionService, useValue: subscriptionMock },
        { provide: AccessControlService, useValue: accessMock },
        {
          provide: CatalogService,
          useValue: {
            getDishes: vi.fn().mockReturnValue(
              of([
                {
                  dishId: 'dish-1',
                  name: 'Mensualidad 30 Días',
                  itemType: 'SERVICE',
                },
              ])
            ),
            getCombos: vi.fn().mockReturnValue(of([])),
            getCategories: vi.fn().mockReturnValue(
              of([{ id: 'cat-srv', name: 'Membresías y Servicios' }])
            ),
            suggestNextDishCode: vi.fn().mockReturnValue(of({ nextCode: 'SRV-001', code: 'SRV-001' })),
            createDish: vi.fn().mockReturnValue(
              of({
                id: 'dish-created-1',
                categoryId: 'cat-srv',
                code: 'SRV-001',
                name: 'Membresía Funcional 3x',
                salePrice: 220,
                isActive: true,
                itemType: 'SERVICE',
              })
            ),
          },
        },
        { provide: BranchContextService, useValue: branchContextMock },
        { provide: AuthService, useValue: authMock },
        { provide: VerticalProfileService, useValue: verticalProfileMock },
        {
          provide: FinanceService,
          useValue: {
            hasOpenShift: signal<boolean>(true),
            loadCurrentShift: vi.fn().mockReturnValue(of(null)),
            createAuthorization: vi.fn().mockReturnValue(
              of({ id: 'auth-sub-1', status: 'PENDING', requestType: 'SUBSCRIPTION_UNPAID' })
            ),
            getAuthorizationById: vi.fn().mockReturnValue(
              of({ id: 'auth-sub-1', status: 'APPROVED', requestType: 'SUBSCRIPTION_UNPAID', referenceId: 'plan-paid-1' })
            ),
            validateSupervisorPin: vi.fn().mockReturnValue(of({ valid: true })),
          },
        },
        {
          provide: ConfigurationService,
          useValue: {
            loadRuntimeParameters: vi.fn().mockReturnValue(
              of([{ key: 'gym.kiosk_auto_reset_seconds', effectiveValue: '4', defaultValue: '5' }])
            ),
          },
        },
      ],
    }).compileComponents();
  });

  it('MembersComponent abre drawer de socio, muestra QR y tarjeta deshabilitada PB-097', () => {
    const fixture = TestBed.createComponent(MembersComponent);
    fixture.detectChanges();

    const row = fixture.nativeElement.querySelector('[data-testid="member-edit-btn-cust-1"]');
    expect(row).toBeTruthy();
    row.click();
    fixture.detectChanges();

    const qrVal = fixture.nativeElement.querySelector('[data-testid="member-qr-value"]');
    const comingSoon = fixture.nativeElement.querySelector('[data-testid="member-biometrics-coming-soon"]');
    expect(qrVal.textContent).toContain('GYM-QR-TEST-001');
    expect(comingSoon.getAttribute('aria-disabled')).toBe('true');
    expect(comingSoon.textContent).toContain('Próximamente');
  });

  it('PlansComponent carga planes existentes e incluye ítems SERVICE en triggers', () => {
    const fixture = TestBed.createComponent(PlansComponent);
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Plan Mensual Full');
    const newBtnHost = fixture.nativeElement.querySelector('[data-testid="new-plan-btn"]');
    const newBtn = newBtnHost?.querySelector('button') ?? newBtnHost;
    expect(newBtn).toBeTruthy();
    newBtn.click();
    fixture.detectChanges();

    const addTriggerBtn = fixture.nativeElement.querySelector('[data-testid="add-plan-trigger-btn"]');
    addTriggerBtn.click();
    fixture.detectChanges();

    const triggerSelectBtn = fixture.nativeElement.querySelector(
      '[data-testid="plan-trigger-select-0-trigger"]'
    ) as HTMLButtonElement | null;
    if (triggerSelectBtn) {
      triggerSelectBtn.click();
      fixture.detectChanges();
    }

    expect(fixture.nativeElement.textContent).toContain('Mensualidad 30 Días');
  });

  it('PlansComponent expone horarios, tope diario, multisede, Reglas de Asignación y creación inline de servicio (OBS-035/036)', () => {
    subscriptionMock.createPlan.mockReturnValue(
      of({
        id: 'plan-new-1',
        tenantId: 't1',
        name: 'Funcional 3x Semana',
        planMode: 'DURATION',
        durationDays: 30,
        branchScope: 'SELECTED_BRANCHES',
        allowedBranchIds: ['b1', 'b2'],
        allowedDaysMask: 'MON,WED,FRI',
        allowedTimeFrom: '06:00',
        allowedTimeTo: '22:00',
        maxCheckinsPerDay: 2,
        allowFreeze: false,
        maxFreezeDays: 0,
        selectionPriority: 100,
        isActive: true,
        triggers: [],
      })
    );
    subscriptionMock.replaceTriggers.mockReturnValue(of({ id: 'plan-new-1', name: 'Funcional 3x Semana', triggers: [] }));

    const fixture = TestBed.createComponent(PlansComponent);
    fixture.detectChanges();

    const newBtnHost = fixture.nativeElement.querySelector('[data-testid="new-plan-btn"]');
    const newBtn = newBtnHost?.querySelector('button') ?? newBtnHost;
    newBtn.click();
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Reglas de Asignación Automática');
    expect(fixture.nativeElement.textContent).not.toContain('Triggers Automáticos');

    const comp = fixture.componentInstance;
    comp.name.set('Funcional 3x Semana');
    comp.branchScope.set('SELECTED_BRANCHES');
    comp.toggleAllowedBranch('b1', true);
    comp.toggleAllowedBranch('b2', true);
    comp.toggleAllowedDay('MON', true);
    comp.toggleAllowedDay('WED', true);
    comp.toggleAllowedDay('FRI', true);
    comp.allowedTimeFrom.set('06:00');
    comp.allowedTimeTo.set('22:00');
    comp.maxCheckinsPerDay.set(2);

    // Crear servicio equivalente inline y asociarlo
    const openInlineBtn = fixture.nativeElement.querySelector('[data-testid="open-inline-service-btn"]') as HTMLButtonElement;
    expect(openInlineBtn).toBeTruthy();
    openInlineBtn.click();
    fixture.detectChanges();

    comp.newServicePrice.set(220);
    comp.newServiceCategoryId.set('cat-srv');
    const confirmHost = fixture.nativeElement.querySelector('[data-testid="confirm-inline-service-btn"]');
    const confirmInlineBtn = (confirmHost?.querySelector('button') ?? confirmHost) as HTMLButtonElement;
    confirmInlineBtn.click();
    fixture.detectChanges();

    const catalogSpy = TestBed.inject(CatalogService);
    expect(catalogSpy.createDish).toHaveBeenCalledWith(
      expect.objectContaining({
        itemType: 'SERVICE',
        inventoryStrategy: 'COMMERCIAL_NO_INVENTORY',
        salePrice: 220,
        categoryId: 'cat-srv',
      })
    );
    expect(fixture.nativeElement.querySelector('[data-testid="inline-service-created-banner"]')).toBeTruthy();
    expect(fixture.nativeElement.querySelector('[data-testid="plan-rules-actions-row"]')).toBeTruthy();
    expect(comp.editableTriggers().some((t) => t.catalogItemId === 'dish-created-1')).toBe(true);

    comp.savePlan();
    expect(subscriptionMock.createPlan).toHaveBeenCalledWith(
      expect.objectContaining({
        branchScope: 'SELECTED_BRANCHES',
        allowedBranchIds: ['b1', 'b2'],
        allowedDaysMask: 'MON,WED,FRI',
        allowedTimeFrom: '06:00',
        allowedTimeTo: '22:00',
        maxCheckinsPerDay: 2,
      })
    );
  });

  const click = (fixture: { nativeElement: HTMLElement; detectChanges(): void }, testId: string) => {
    const target = fixture.nativeElement.querySelector(`[data-testid="${testId}"]`) as HTMLElement;
    (target.querySelector('button') ?? target).click();
    fixture.detectChanges();
  };

  it('PlansComponent guarda las disciplinas junto con el plan nuevo (TASK-1125)', () => {
    subscriptionMock.createPlan.mockReturnValue(of({ id: 'plan-new-2', name: 'Combo', planMode: 'DURATION', branchScope: 'SINGLE_BRANCH', triggers: [] }));
    subscriptionMock.replaceTriggers.mockReturnValue(of({ id: 'plan-new-2', name: 'Combo', planMode: 'DURATION', branchScope: 'SINGLE_BRANCH', triggers: [] }));
    const fixture = TestBed.createComponent(PlansComponent);
    fixture.detectChanges();
    fixture.componentInstance.openCreateDrawer();
    fixture.componentInstance.name.set('Combo');
    fixture.detectChanges();

    click(fixture, 'add-discipline-btn');
    fixture.componentInstance.savePlan();

    expect(attributionMock.savePlanDisciplines).toHaveBeenCalledWith('plan-new-2', [
      expect.objectContaining({ disciplineId: 'cf', revenueWeightPct: 100 }),
    ]);
  });

  it('PlansComponent guarda un plan de sucursales elegidas con el alcance que admite el sistema (BUG-1113)', async () => {
    subscriptionMock.createPlan.mockReset().mockReturnValue(of({ id: 'plan-sel', name: 'Dos sedes', triggers: [] }));
    subscriptionMock.replaceTriggers.mockReset().mockReturnValue(of({ id: 'plan-sel', name: 'Dos sedes', triggers: [] }));
    const fixture = TestBed.createComponent(PlansComponent);
    fixture.detectChanges();
    fixture.componentInstance.openCreateDrawer();
    fixture.componentInstance.name.set('Dos sedes');
    fixture.detectChanges();
    await fixture.whenStable();

    const select = fixture.nativeElement.querySelector('#plan-scope-select') as HTMLSelectElement;
    const option = Array.from(select.options).find((o) => o.textContent?.includes('Multisucursal Seleccionada'))!;
    select.value = option.value;
    select.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Sucursales Habilitadas');
    fixture.componentInstance.savePlan();

    expect(subscriptionMock.createPlan).toHaveBeenCalledWith(
      expect.objectContaining({ branchScope: 'SELECTED_BRANCHES', allowedBranchIds: expect.arrayContaining(['b1']) })
    );
    expect(fixture.componentInstance.scopeLabel('SELECTED_BRANCHES' as never)).toBe('Multisede');
  });

  describe('PlansComponent al cambiar las disciplinas de un plan existente (TASK-1147)', () => {
    const original = {
      id: 'plan-1',
      tenantId: 't1',
      name: 'Plan Mensual Full',
      planMode: 'DURATION' as const,
      durationDays: 30,
      branchScope: 'SINGLE_BRANCH' as const,
      allowedBranchIds: [],
      allowFreeze: false,
      maxFreezeDays: 0,
      selectionPriority: 100,
      isActive: true,
      triggers: [
        { triggerSource: 'CATALOG_ITEM' as const, catalogItemId: 'dish-1', catalogItemKind: 'DISH' as const, quantityMultiplier: 1, isActive: true },
      ],
    };
    const clone = { ...original, id: 'plan-copy', name: 'Plan Mensual 2', triggers: [] };

    function changeDisciplines() {
      subscriptionMock.createPlan.mockReset().mockReturnValue(of(clone));
      subscriptionMock.updatePlan.mockReset().mockReturnValue(of(original));
      subscriptionMock.replaceTriggers.mockReset().mockReturnValue(of(clone));
      subscriptionMock.togglePlanStatus.mockReset().mockReturnValue(of({ ...original, isActive: false }));
      const fixture = TestBed.createComponent(PlansComponent);
      fixture.detectChanges();
      fixture.componentInstance.openEditDrawer(original as never);
      fixture.detectChanges();
      click(fixture, 'add-discipline-btn');
      fixture.componentInstance.savePlan();
      fixture.detectChanges();
      return fixture;
    }

    const nameClone = (fixture: ReturnType<typeof changeDisciplines>, name: string) => {
      const input = fixture.nativeElement.querySelector('[data-testid="clone-plan-name"]') as HTMLInputElement;
      input.value = name;
      input.dispatchEvent(new Event('input'));
      fixture.detectChanges();
    };

    it('avisa antes de guardar', () => {
      const fixture = changeDisciplines();

      expect(fixture.nativeElement.textContent).toContain('períodos que aún no liquidaste');
      expect(subscriptionMock.updatePlan).not.toHaveBeenCalled();
      expect(attributionMock.savePlanDisciplines).not.toHaveBeenCalled();
    });

    it('crea el plan nuevo con las disciplinas, le pasa las reglas y desactiva el original sin archivarlo', () => {
      const fixture = changeDisciplines();
      nameClone(fixture, 'Plan Mensual 2');
      click(fixture, 'clone-plan-btn');

      expect(subscriptionMock.createPlan).toHaveBeenCalledWith(expect.objectContaining({ name: 'Plan Mensual 2' }));
      expect(attributionMock.savePlanDisciplines).toHaveBeenCalledWith('plan-copy', [
        expect.objectContaining({ disciplineId: 'cf' }),
      ]);
      expect(subscriptionMock.togglePlanStatus).toHaveBeenCalledWith('plan-1', false);
      expect(subscriptionMock.replaceTriggers).toHaveBeenCalledWith('plan-copy', {
        triggers: [expect.objectContaining({ catalogItemId: 'dish-1' })],
      });
      expect(subscriptionMock.updatePlan).not.toHaveBeenCalled();
    });

    it('si el original sigue activo, sus reglas se quedan en él para no activar dos planes por una venta', () => {
      const fixture = changeDisciplines();
      click(fixture, 'clone-plan-deactivate');
      click(fixture, 'clone-plan-btn');

      expect(subscriptionMock.togglePlanStatus).not.toHaveBeenCalled();
      expect(subscriptionMock.replaceTriggers).toHaveBeenCalledWith('plan-copy', { triggers: [] });
    });

    it('permite cambiar el mismo plan después del aviso', () => {
      const fixture = changeDisciplines();
      click(fixture, 'change-same-plan-btn');

      expect(subscriptionMock.updatePlan).toHaveBeenCalledWith('plan-1', expect.anything());
      expect(subscriptionMock.createPlan).not.toHaveBeenCalled();
    });
  });

  it('ReceptionComponent muestra en la bitácora a qué disciplina cuenta cada ingreso y permite ajustarlo (TASK-1125)', () => {
    attributionMock.listVisits.mockReturnValue(
      of([
        {
          attendanceId: 'log-den-1',
          checkedInAt: '2026-12-17T14:00:00Z',
          source: null,
          disciplineIds: [],
          options: [{ disciplineId: 'cf', name: 'CrossFit' }],
          adjustable: true,
        },
      ])
    );
    const fixture = TestBed.createComponent(ReceptionComponent);
    fixture.detectChanges();

    expect(attributionMock.listVisits).toHaveBeenCalledWith('b1', '2026-12-17', '2026-12-17');
    expect(fixture.nativeElement.querySelector('[data-testid="visit-disciplines-log-den-1"]').textContent).toContain(
      'Pendiente de revisión'
    );
    click(fixture, 'adjust-visit-btn-log-den-1');

    expect(fixture.nativeElement.querySelector('[data-testid="adjust-visit-drawer"]').textContent).toContain('CrossFit');
  });

  it('ReceptionComponent muestra KPIs y ejecuta check-in rápido', async () => {
    const fixture = TestBed.createComponent(ReceptionComponent);
    fixture.detectChanges();

    const kpis = fixture.nativeElement.querySelector('[data-testid="reception-kpis"]');
    expect(kpis.textContent).toContain('4');

    fixture.componentInstance.checkInValue.set('8392012');
    await fixture.componentInstance.performCheckIn();
    fixture.detectChanges();

    const resBox = fixture.nativeElement.querySelector('[data-testid="reception-checkin-result"]');
    expect(resBox.textContent).toContain('Permitido');
    expect(resBox.textContent).toContain('Mateo Morales');

    const logsBox = fixture.nativeElement.querySelector('[data-testid="reception-attendance-logs"]');
    expect(logsBox.textContent).toContain('Denegado');
    expect(logsBox.textContent).toContain('Sin suscripción vigente');
    expect(logsBox.textContent).toMatch(/17\/12\/2026 \d{2}:00/);
    expect(logsBox.textContent).toContain('Carnet (CI)');
    expect(logsBox.textContent).toContain('8392012');
  });

  it('KioskComponent digita CI, valida acceso y expone botón discreto de cerrar sesión', async () => {
    const fixture = TestBed.createComponent(KioskComponent);
    fixture.detectChanges();

    const logoutBtn = fixture.nativeElement.querySelector('[data-testid="kiosk-logout-btn"]');
    expect(logoutBtn).toBeTruthy();

    fixture.componentInstance.pressKeypad('8');
    fixture.componentInstance.pressKeypad('3');
    fixture.componentInstance.pressKeypad('9');
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('[data-testid="kiosk-ci-display"]').textContent).toContain('839');

    await fixture.componentInstance.submitCi();
    fixture.detectChanges();

    expect(accessMock.checkInWithOfflineFallback).toHaveBeenCalledWith('CI', '839');
    expect(fixture.nativeElement.querySelector('[data-testid="kiosk-result-decision"]').textContent).toContain(
      'Acceso Permitido'
    );

    logoutBtn.click();
    expect(authMock.disableKioskKeepAlive).toHaveBeenCalled();
    expect(authMock.logout).toHaveBeenCalledWith(true);
  });

  it('MembersComponent se desacopla a modo CRM puro (Clientes) cuando no hay programas de suscripciones', () => {
    const profileService = TestBed.inject(VerticalProfileService) as unknown as {
      hasProgram?: (code: string) => boolean;
    };
    profileService.hasProgram = (code: string) => code === 'CRM_CUSTOMERS';

    const fixture = TestBed.createComponent(MembersComponent);
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Nuevo Cliente');
    const row = fixture.nativeElement.querySelector('[data-testid="member-edit-btn-cust-1"]');
    row.click();
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('[data-testid="member-qr-value"]')).toBeNull();
    expect(fixture.nativeElement.querySelector('[data-testid="member-biometrics-coming-soon"]')).toBeNull();
  });

  it('KioskComponent anuncia en voz y respeta silencio por toggle en check-in (TASK-1003)', async () => {
    const configService = TestBed.inject(ConfigurationService);
    vi.spyOn(configService, 'loadRuntimeParameters').mockReturnValue(
      of([
        { key: 'gym.kiosk_auto_reset_seconds', defaultValue: '5', effectiveValue: '4' },
        { key: 'gym.access_audio_mode', defaultValue: 'BEEP_AND_SPEECH', effectiveValue: 'BEEP_AND_SPEECH' },
        { key: 'gym.access_speech_granted_template', defaultValue: 'Bienvenido {nombre}', effectiveValue: 'Hola {nombre}' },
      ]) as unknown as ReturnType<ConfigurationService['loadRuntimeParameters']>
    );

    const audioService = TestBed.inject(AccessAudioService);
    const announceSpy = vi.spyOn(audioService, 'announce').mockImplementation(() => undefined);

    const fixture = TestBed.createComponent(KioskComponent);
    fixture.detectChanges();

    fixture.componentInstance.pressKeypad('8');
    await fixture.componentInstance.submitCi();

    expect(announceSpy).toHaveBeenCalledTimes(1);
    expect(announceSpy.mock.calls[0]?.[1]?.mode).toBe('BEEP_AND_SPEECH');
    expect(announceSpy.mock.calls[0]?.[1]?.grantedTemplate).toBe('Hola {nombre}');
    expect(announceSpy.mock.calls[0]?.[2]).toEqual({ muted: false });

    const soundBtn = fixture.nativeElement.querySelector('[data-testid="kiosk-sound-toggle-btn"]') as HTMLButtonElement;
    soundBtn.click();
    fixture.detectChanges();

    fixture.componentInstance.resetResult();
    fixture.componentInstance.pressKeypad('9');
    await fixture.componentInstance.submitCi();

    expect(announceSpy).toHaveBeenCalledTimes(2);
    expect(announceSpy.mock.calls[1][2]).toEqual({ muted: true });
  });

  it('ReceptionComponent mantiene audio desactivado por defecto y anuncia cuando gym.access_reception_audio_enabled es true (TASK-1003)', async () => {
    const audioService = TestBed.inject(AccessAudioService);
    const announceSpy = vi.spyOn(audioService, 'announce').mockImplementation(() => undefined);

    // Por defecto (false) no anuncia
    const defaultFixture = TestBed.createComponent(ReceptionComponent);
    defaultFixture.detectChanges();
    defaultFixture.componentInstance.checkInValue.set('8392012');
    await defaultFixture.componentInstance.performCheckIn();
    expect(announceSpy).not.toHaveBeenCalled();

    // Con parámetro habilitado en sucursal (true) sí anuncia y permite toggle manual
    const configService = TestBed.inject(ConfigurationService);
    vi.spyOn(configService, 'loadRuntimeParameters').mockReturnValue(
      of([
        { key: 'gym.access_audio_mode', defaultValue: 'BEEP_AND_SPEECH', effectiveValue: 'SPEECH_ONLY' },
        { key: 'gym.access_reception_audio_enabled', defaultValue: 'false', effectiveValue: 'true' },
      ]) as unknown as ReturnType<ConfigurationService['loadRuntimeParameters']>
    );

    const enabledFixture = TestBed.createComponent(ReceptionComponent);
    enabledFixture.detectChanges();
    const toggleBtn = enabledFixture.nativeElement.querySelector('[data-testid="reception-audio-toggle-btn"]');
    expect(toggleBtn).toBeTruthy();

    enabledFixture.componentInstance.checkInValue.set('8392012');
    await enabledFixture.componentInstance.performCheckIn();

    expect(announceSpy).toHaveBeenCalledTimes(1);
    expect(announceSpy.mock.calls[0]?.[1]?.mode).toBe('SPEECH_ONLY');
  });

  it('KioskComponent activa estrategia LOCAL_BRIDGE_WS, muestra estado y procesa escaneos sin foco en inputs (TASK-1004)', async () => {
    const configService = TestBed.inject(ConfigurationService);
    vi.spyOn(configService, 'loadRuntimeParameters').mockReturnValue(
      of([
        { key: 'gym.kiosk_input_strategy', defaultValue: 'STANDARD_FOCUS', effectiveValue: 'LOCAL_BRIDGE_WS' },
        { key: 'gym.kiosk_bridge_ws_url', defaultValue: 'ws://127.0.0.1:18765/ws', effectiveValue: 'ws://127.0.0.1:18765/ws' },
      ]) as unknown as ReturnType<ConfigurationService['loadRuntimeParameters']>
    );

    const fixture = TestBed.createComponent(KioskComponent);
    fixture.detectChanges();

    const statusPill = fixture.nativeElement.querySelector('[data-testid="kiosk-input-status-pill"]');
    expect(statusPill).toBeTruthy();
    expect(statusPill.textContent).toContain('Agente Local');

    const connectBtn = fixture.nativeElement.querySelector('[data-testid="kiosk-input-connect-btn"]');
    expect(connectBtn).toBeTruthy();

    await fixture.componentInstance.handleExternalInputEvent({
      credentialType: 'QR_CAMERA',
      credentialValue: 'GYM-QR-TEST-777',
      source: 'LOCAL_BRIDGE_WS',
      deviceId: 'HID-2',
    });
    fixture.detectChanges();

    expect(accessMock.checkInWithOfflineFallback).toHaveBeenCalledWith('QR_CAMERA', 'GYM-QR-TEST-777');
    expect(fixture.nativeElement.querySelector('[data-testid="kiosk-result-decision"]').textContent).toContain(
      'Acceso Permitido'
    );
  });

  it('mantiene video montado tras check-in, agranda Siguiente socio, refleja dígitos en vivo e ignora letras como CI', async () => {
    const fixture = TestBed.createComponent(KioskComponent);
    fixture.detectChanges();

    const comp = fixture.componentInstance;
    const videoEl = fixture.nativeElement.querySelector('video') as HTMLVideoElement;
    expect(videoEl).toBeTruthy();

    // Teclas numéricas en vivo actualizan visor y BACKSPACE borra
    await comp.handleExternalInputEvent({
      credentialType: 'CI',
      credentialValue: '4',
      source: 'LOCAL_BRIDGE_WS',
      action: 'KEY_DIGIT',
    });
    await comp.handleExternalInputEvent({
      credentialType: 'CI',
      credentialValue: '8',
      source: 'LOCAL_BRIDGE_WS',
      action: 'KEY_DIGIT',
    });
    await comp.handleExternalInputEvent({
      credentialType: 'CI',
      credentialValue: '',
      source: 'LOCAL_BRIDGE_WS',
      action: 'KEY_BACKSPACE',
    });
    fixture.detectChanges();
    expect(comp.ciInput()).toBe('4');

    // Texto alfabético inválido NO dispara checkInWithOfflineFallback
    await comp.handleExternalInputEvent({
      credentialType: 'CI',
      credentialValue: 'hola',
      source: 'LOCAL_BRIDGE_WS',
    });
    expect(accessMock.checkInWithOfflineFallback).not.toHaveBeenCalled();

    // Check-in numérico válido limpia ciInput, conserva <video> en el DOM y muestra botón táctil grande
    await comp.handleExternalInputEvent({
      credentialType: 'CI',
      credentialValue: '4829103',
      source: 'LOCAL_BRIDGE_WS',
    });
    fixture.detectChanges();

    expect(accessMock.checkInWithOfflineFallback).toHaveBeenCalledWith('CI', '4829103');
    expect(comp.ciInput()).toBe('');
    expect(fixture.nativeElement.querySelector('video')).toBe(videoEl);

    const nextBtn = fixture.nativeElement.querySelector('[data-testid="kiosk-reset-now-btn"]') as HTMLButtonElement;
    expect(nextBtn).toBeTruthy();
    expect(nextBtn.className).toContain('min-h-[52px]');
  });

  it('MembersComponent ofrece plan POS opcional al crear socio, muestra badge trial y abre handoff POS sin activar gratis (OBS-032)', () => {
    const profileService = TestBed.inject(VerticalProfileService) as unknown as {
      hasProgram?: (code: string) => boolean;
    };
    profileService.hasProgram = () => true;

    subscriptionMock.listPlans.mockReturnValue(
      of([
        {
          id: 'plan-trial-free',
          tenantId: 't1',
          name: 'Pase Prueba 1 Día',
          planMode: 'DURATION',
          durationDays: 1,
          branchScope: 'ALL_BRANCHES',
          allowedBranchIds: [],
          allowFreeze: false,
          maxFreezeDays: 0,
          selectionPriority: 50,
          isActive: true,
          triggers: [{ id: 'tr-free', triggerSource: 'CUSTOMER_ONBOARDING', quantityMultiplier: 1, isActive: true }],
        },
        {
          id: 'plan-paid-1',
          tenantId: 't1',
          name: 'Mensualidad Full',
          planMode: 'DURATION',
          durationDays: 30,
          branchScope: 'ALL_BRANCHES',
          allowedBranchIds: [],
          allowFreeze: true,
          maxFreezeDays: 5,
          selectionPriority: 100,
          isActive: true,
          triggers: [
            {
              id: 'tr-pos',
              triggerSource: 'CATALOG_ITEM',
              catalogItemId: 'dish-1',
              catalogItemKind: 'DISH',
              quantityMultiplier: 1,
              isActive: true,
            },
          ],
        },
      ])
    );

    const createdCust = {
      id: 'cust-new-1',
      tenantId: 't1',
      homeBranchId: 'b1',
      documentType: 'CI',
      documentNumber: '99112233',
      fullName: 'Lucía Morales',
      status: 'ACTIVE',
    };
    customerMock.createCustomer.mockReturnValue(of(createdCust));

    const catalogSpy = TestBed.inject(CatalogService);
    catalogSpy.getDishes = vi.fn().mockReturnValue(
      of([{ dishId: 'dish-1', code: 'MEM-30', name: 'Mensualidad 30 Días', effectivePrice: 250, itemType: 'SERVICE' }])
    );

    const heldService = TestBed.inject(PosHeldCartsService);
    const stageSpy = vi.spyOn(heldService, 'stageImmediateCheckout');
    const router = TestBed.inject(Router);
    const navSpy = vi.spyOn(router, 'navigate').mockResolvedValue(true);

    const fixture = TestBed.createComponent(MembersComponent);
    fixture.detectChanges();

    const newHost = fixture.nativeElement.querySelector('[data-testid="new-member-btn"]');
    ((newHost?.querySelector('button') ?? newHost) as HTMLButtonElement).click();
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('[data-testid="member-onboarding-free-badge"]')).toBeTruthy();
    expect(fixture.nativeElement.querySelector('[data-testid="member-initial-plan-select"]')).toBeTruthy();

    const comp = fixture.componentInstance;
    comp.fullName.set('Lucía Morales');
    comp.documentNumber.set('99112233');
    comp.selectedInitialPlanId.set('plan-paid-1');
    comp.saveMember();
    fixture.detectChanges();

    expect(customerMock.createCustomer).toHaveBeenCalled();
    expect(subscriptionMock.createManualSubscription).not.toHaveBeenCalled();
    expect(fixture.nativeElement.querySelector('[data-testid="member-plan-handoff-modal"]')).toBeFalsy();
    expect(fixture.nativeElement.querySelector('[data-testid="member-plan-handoff-card"]')).toBeTruthy();

    const payNowBtn = fixture.nativeElement.querySelector('[data-testid="member-handoff-pay-now-btn"]') as HTMLButtonElement;
    payNowBtn.click();
    fixture.detectChanges();

    expect(stageSpy).toHaveBeenCalledWith(
      expect.objectContaining({
        source: 'CUSTOMERS',
        customer: expect.objectContaining({ id: 'cust-new-1', fullName: 'Lucía Morales' }),
        items: [expect.objectContaining({ dishId: 'dish-1', name: 'Mensualidad 30 Días', unitPrice: 250 })],
      })
    );
    expect(navSpy).toHaveBeenCalledWith(['/pos']);
  });

  it('ReceptionComponent usa SearchableSelect, fecha sugerida post-vigencia, handoff POS y control RBAC/autorización (OBS-032)', () => {
    authMock.hasPermission.mockImplementation((perm: string) => perm !== 'subscriptions:assign_without_payment');
    authMock.hasRole.mockReturnValue(false);

    customerMock.loadDirectory.mockReturnValue(
      of([{ id: 'cust-1', fullName: 'Mateo Morales', documentNumber: '8392012', phone: '+59170000001' }])
    );
    subscriptionMock.listSubscriptions.mockReturnValue(
      of([
        {
          id: 'sub-existing-1',
          tenantId: 't1',
          branchId: 'b1',
          customerId: 'cust-1',
          customerName: 'Mateo Morales',
          planId: 'plan-paid-1',
          planName: 'Mensualidad Full',
          planMode: 'DURATION',
          status: 'ACTIVE',
          startDate: '2026-12-01',
          endDate: '2026-12-30',
          usedCount: 3,
          daysRemaining: 22,
          expiringSoon: false,
          freezes: [],
        },
      ])
    );
    subscriptionMock.listPlans.mockReturnValue(
      of([
        {
          id: 'plan-paid-1',
          tenantId: 't1',
          name: 'Mensualidad Full',
          planMode: 'DURATION',
          durationDays: 30,
          branchScope: 'ALL_BRANCHES',
          allowedBranchIds: [],
          allowFreeze: true,
          maxFreezeDays: 5,
          selectionPriority: 100,
          isActive: true,
          triggers: [
            {
              id: 'tr-pos',
              triggerSource: 'CATALOG_ITEM',
              catalogItemId: 'dish-1',
              catalogItemKind: 'DISH',
              quantityMultiplier: 1,
              isActive: true,
            },
          ],
        },
      ])
    );
    subscriptionMock.createManualSubscription.mockReturnValue(
      of({ id: 'sub-created-auth', status: 'ACTIVE', startDate: '2026-12-31', endDate: '2027-01-29' })
    );

    const catalogSpy = TestBed.inject(CatalogService);
    catalogSpy.getDishes = vi.fn().mockReturnValue(
      of([{ dishId: 'dish-1', code: 'MEM-30', name: 'Mensualidad 30 Días', effectivePrice: 250, itemType: 'SERVICE' }])
    );

    const fixture = TestBed.createComponent(ReceptionComponent);
    fixture.detectChanges();

    const openBtnHost = fixture.nativeElement.querySelector('[data-testid="open-manual-sub-btn"]');
    ((openBtnHost?.querySelector('button') ?? openBtnHost) as HTMLButtonElement).click();
    fixture.detectChanges();

    const drawerEl = fixture.nativeElement.querySelector('app-drawer[data-testid="manual-sub-drawer"]');
    expect(drawerEl?.hasAttribute('pageDrawer')).toBe(true);
    expect(fixture.nativeElement.querySelector('[data-testid="manual-sub-customer-select"]')).toBeTruthy();
    expect(fixture.nativeElement.querySelector('[data-testid="manual-sub-plan-select"]')).toBeTruthy();

    const comp = fixture.componentInstance;
    comp.manualCustomerId.set('cust-1');
    comp.manualPlanId.set('plan-paid-1');
    fixture.detectChanges();

    // Fecha rápida "Al vencer actual" sugiere endDate + 1 día (2026-12-31)
    const afterActiveBtn = fixture.nativeElement.querySelector('[data-testid="manual-sub-date-after-active-btn"]') as HTMLButtonElement;
    expect(afterActiveBtn).toBeTruthy();
    afterActiveBtn.click();
    fixture.detectChanges();
    expect(comp.manualStartDate()).toBe('2026-12-31');

    // Acciones primarias POS presentes porque el plan tiene regla CATALOG_ITEM
    expect(fixture.nativeElement.querySelector('[data-testid="reception-pay-pos-now-btn"]')).toBeTruthy();
    expect(fixture.nativeElement.querySelector('[data-testid="reception-park-cart-btn"]')).toBeTruthy();

    // Usuario sin subscriptions:assign_without_payment NO ve botón directo sin pago; usa flujo de autorización
    expect(fixture.nativeElement.querySelector('[data-testid="confirm-manual-sub-btn"]')).toBeFalsy();
    const requestRemoteBtn = fixture.nativeElement.querySelector('[data-testid="reception-request-remote-auth-btn"]') as HTMLButtonElement;
    expect(requestRemoteBtn).toBeTruthy();

    comp.authJustification.set('Cortesía autorizada');
    fixture.detectChanges();
    requestRemoteBtn.click();
    fixture.detectChanges();

    const financeSpy = TestBed.inject(FinanceService);
    expect(financeSpy.createAuthorization).toHaveBeenCalledWith(
      expect.objectContaining({
        branchId: 'b1',
        requestType: 'SUBSCRIPTION_UNPAID',
        referenceId: 'plan-paid-1',
        amount: 0,
      })
    );

    const verifyBtn = fixture.nativeElement.querySelector('[data-testid="reception-verify-remote-auth-btn"]') as HTMLButtonElement;
    expect(verifyBtn).toBeTruthy();
    verifyBtn.click();
    fixture.detectChanges();

    expect(subscriptionMock.createManualSubscription).toHaveBeenCalledWith(
      expect.objectContaining({
        customerId: 'cust-1',
        planId: 'plan-paid-1',
        startDate: '2026-12-31',
        authorizationRequestId: 'auth-sub-1',
      })
    );
  });

  it('MembersComponent y ReceptionComponent validan turno de caja abierto y deshabilitan acciones POS sin turno (BUG-1008)', () => {
    const profileService = TestBed.inject(VerticalProfileService) as unknown as {
      hasProgram?: (code: string) => boolean;
    };
    profileService.hasProgram = () => true;

    const financeSpy = TestBed.inject(FinanceService) as unknown as {
      hasOpenShift: ReturnType<typeof signal<boolean>>;
    };
    financeSpy.hasOpenShift.set(false);

    subscriptionMock.listPlans.mockReturnValue(
      of([
        {
          id: 'plan-paid-1',
          tenantId: 't1',
          name: 'Mensualidad Full',
          planMode: 'DURATION',
          durationDays: 30,
          branchScope: 'ALL_BRANCHES',
          allowedBranchIds: [],
          allowFreeze: true,
          maxFreezeDays: 5,
          selectionPriority: 100,
          isActive: true,
          triggers: [
            {
              id: 'tr-pos',
              triggerSource: 'CATALOG_ITEM',
              catalogItemId: 'dish-1',
              catalogItemKind: 'DISH',
              quantityMultiplier: 1,
              isActive: true,
            },
          ],
        },
      ])
    );
    customerMock.loadDirectory.mockReturnValue(
      of([{ id: 'cust-1', fullName: 'Mateo Morales', documentNumber: '8392012', phone: '+59170000001' }])
    );
    customerMock.createCustomer.mockReturnValue(
      of({
        id: 'cust-new-2',
        tenantId: 't1',
        homeBranchId: 'b1',
        documentType: 'CI',
        documentNumber: '554433',
        fullName: 'Sofía Vaca',
        status: 'ACTIVE',
      })
    );

    // 1. ReceptionComponent con turno cerrado: alerta en la misma card + botones POS deshabilitados
    const recFixture = TestBed.createComponent(ReceptionComponent);
    recFixture.detectChanges();
    const openRecHost = recFixture.nativeElement.querySelector('[data-testid="open-manual-sub-btn"]');
    ((openRecHost?.querySelector('button') ?? openRecHost) as HTMLButtonElement).click();
    recFixture.detectChanges();

    recFixture.componentInstance.manualCustomerId.set('cust-1');
    recFixture.componentInstance.manualPlanId.set('plan-paid-1');
    recFixture.detectChanges();

    expect(recFixture.nativeElement.querySelector('[data-testid="reception-closed-shift-warning"]')).toBeTruthy();
    const recPayBtn = recFixture.nativeElement.querySelector('[data-testid="reception-pay-pos-now-btn"]') as HTMLButtonElement;
    const recParkBtn = recFixture.nativeElement.querySelector('[data-testid="reception-park-cart-btn"]') as HTMLButtonElement;
    expect(recPayBtn.disabled).toBe(true);
    expect(recParkBtn.disabled).toBe(true);

    // 2. MembersComponent con turno cerrado: tarjeta inline + alerta + botones POS deshabilitados
    const memFixture = TestBed.createComponent(MembersComponent);
    memFixture.detectChanges();
    const openMemHost = memFixture.nativeElement.querySelector('[data-testid="new-member-btn"]');
    ((openMemHost?.querySelector('button') ?? openMemHost) as HTMLButtonElement).click();
    memFixture.detectChanges();

    memFixture.componentInstance.fullName.set('Sofía Vaca');
    memFixture.componentInstance.selectedInitialPlanId.set('plan-paid-1');
    memFixture.componentInstance.saveMember();
    memFixture.detectChanges();

    expect(memFixture.nativeElement.querySelector('[data-testid="member-plan-handoff-card"]')).toBeTruthy();
    expect(memFixture.nativeElement.querySelector('[data-testid="member-closed-shift-warning"]')).toBeTruthy();
    const memPayBtn = memFixture.nativeElement.querySelector('[data-testid="member-handoff-pay-now-btn"]') as HTMLButtonElement;
    const memParkBtn = memFixture.nativeElement.querySelector('[data-testid="member-handoff-park-btn"]') as HTMLButtonElement;
    expect(memPayBtn.disabled).toBe(true);
    expect(memParkBtn.disabled).toBe(true);
  });

  it('PlansComponent usa etiquetas exactas, paginación y pasos colapsables (TASK-1017)', () => {
    const manyPlans = Array.from({ length: 11 }, (_, idx) => ({
      id: `plan-${idx + 1}`,
      tenantId: 't1',
      name: `Plan Nivel ${idx + 1}`,
      planMode: 'DURATION' as const,
      durationDays: 30,
      branchScope: 'ALL_BRANCHES' as const,
      allowedBranchIds: [],
      allowFreeze: true,
      maxFreezeDays: 10,
      selectionPriority: 100,
      isActive: true,
      triggers: [],
    }));
    subscriptionMock.listPlans.mockReturnValue(of(manyPlans));

    const fixture = TestBed.createComponent(PlansComponent);
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('[data-testid="plans-pagination"]')).toBeTruthy();
    expect(fixture.nativeElement.querySelectorAll('[data-testid^="plan-card-"]').length).toBe(9);

    const nextPageBtn = fixture.nativeElement.querySelector('[data-testid="plans-pagination-next"]') as HTMLButtonElement;
    nextPageBtn.click();
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelectorAll('[data-testid^="plan-card-"]').length).toBe(2);

    const newBtnHost = fixture.nativeElement.querySelector('[data-testid="new-plan-btn"]');
    ((newBtnHost?.querySelector('button') ?? newBtnHost) as HTMLButtonElement).click();
    fixture.detectChanges();

    const createSrvBtn = fixture.nativeElement.querySelector('[data-testid="open-inline-service-btn"]') as HTMLButtonElement;
    const addRuleBtn = fixture.nativeElement.querySelector('[data-testid="add-plan-trigger-btn"]') as HTMLButtonElement;
    expect(createSrvBtn.textContent?.trim()).toContain('Crear Servicio y Asociar');
    expect(addRuleBtn.textContent?.trim()).toContain('Añadir Servicio Existente');

    const step1Header = fixture.nativeElement.querySelector('[data-testid="plan-step-1-header"]') as HTMLButtonElement;
    const step2Header = fixture.nativeElement.querySelector('[data-testid="plan-step-2-header"]') as HTMLButtonElement;
    expect(step1Header.getAttribute('aria-expanded')).toBe('true');
    expect(step2Header.getAttribute('aria-expanded')).toBe('false');

    step2Header.click();
    fixture.detectChanges();
    expect(step1Header.getAttribute('aria-expanded')).toBe('false');
    expect(step2Header.getAttribute('aria-expanded')).toBe('true');
  });

  it('MembersComponent pagina en servidor y usa pasos colapsables al crear socio (TASK-1017)', () => {
    customerMock.listCustomers.mockReturnValue(
      of({
        content: [
          {
            id: 'cust-1',
            tenantId: 't1',
            homeBranchId: 'b1',
            documentType: 'CI',
            documentNumber: '8392012',
            fullName: 'Mateo Morales',
            phone: '+59170000001',
            status: 'ACTIVE',
            fitnessProfile: { emergencyContactName: 'Elena Morales' },
          },
        ],
        totalElements: 24,
        totalPages: 3,
        size: 10,
        number: 0,
      })
    );

    const fixture = TestBed.createComponent(MembersComponent);
    fixture.detectChanges();

    expect(customerMock.listCustomers).toHaveBeenCalledWith(
      expect.objectContaining({ page: 0, size: 10 })
    );

    const nextBtn = fixture.nativeElement.querySelector('[data-testid="members-pagination-next"]') as HTMLButtonElement;
    expect(nextBtn).toBeTruthy();
    nextBtn.click();
    fixture.detectChanges();

    expect(customerMock.listCustomers).toHaveBeenCalledWith(
      expect.objectContaining({ page: 1, size: 10 })
    );

    const newHost = fixture.nativeElement.querySelector('[data-testid="new-member-btn"]');
    ((newHost?.querySelector('button') ?? newHost) as HTMLButtonElement).click();
    fixture.detectChanges();

    const step1Header = fixture.nativeElement.querySelector('[data-testid="member-step-1-header"]') as HTMLButtonElement;
    const step2Header = fixture.nativeElement.querySelector('[data-testid="member-step-2-header"]') as HTMLButtonElement;
    expect(step1Header.getAttribute('aria-expanded')).toBe('true');
    step2Header.click();
    fixture.detectChanges();
    expect(step1Header.getAttribute('aria-expanded')).toBe('false');
    expect(step2Header.getAttribute('aria-expanded')).toBe('true');
  });

  it('ReceptionComponent pagina suscripciones y bitácora y colapsa pasos del drawer manual (TASK-1017)', () => {
    const subs = Array.from({ length: 12 }, (_, idx) => ({
      id: `sub-${idx + 1}`,
      tenantId: 't1',
      branchId: 'b1',
      customerId: `cust-${idx + 1}`,
      customerName: `Socio ${idx + 1}`,
      planId: 'plan-1',
      planName: 'Plan Mensual Full',
      planMode: 'DURATION' as const,
      status: 'ACTIVE' as const,
      startDate: '2026-12-01',
      endDate: '2026-12-30',
      usedCount: 1,
      daysRemaining: 20,
      expiringSoon: false,
      freezes: [],
    }));
    subscriptionMock.listSubscriptions.mockReturnValue(of(subs));
    accessMock.listLogs.mockReturnValue(
      of({
        content: [
          {
            id: 'log-1',
            customerName: 'Socio 1',
            planName: 'Plan Mensual Full',
            credentialType: 'CI',
            decision: 'GRANTED',
            checkedInAt: '2026-12-09T10:00:00Z',
          },
        ],
        totalElements: 18,
        totalPages: 3,
        size: 8,
        number: 0,
      })
    );

    const fixture = TestBed.createComponent(ReceptionComponent);
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('[data-testid="reception-subs-pagination"]')).toBeTruthy();
    expect(fixture.nativeElement.querySelector('[data-testid="reception-logs-pagination"]')).toBeTruthy();
    expect(
      fixture.nativeElement.querySelector('[data-testid="reception-subscriptions-table"] tbody')?.querySelectorAll('tr').length
    ).toBe(10);

    const logsNext = fixture.nativeElement.querySelector('[data-testid="reception-logs-pagination-next"]') as HTMLButtonElement;
    logsNext.click();
    fixture.detectChanges();
    expect(accessMock.listLogs).toHaveBeenCalledWith(expect.objectContaining({ page: 1, size: 8 }));

    const openBtnHost = fixture.nativeElement.querySelector('[data-testid="open-manual-sub-btn"]');
    ((openBtnHost?.querySelector('button') ?? openBtnHost) as HTMLButtonElement).click();
    fixture.detectChanges();

    const step1 = fixture.nativeElement.querySelector('[data-testid="reception-step-1-header"]') as HTMLButtonElement;
    const step2 = fixture.nativeElement.querySelector('[data-testid="reception-step-2-header"]') as HTMLButtonElement;
    expect(step1.getAttribute('aria-expanded')).toBe('true');
    step2.click();
    fixture.detectChanges();
    expect(step1.getAttribute('aria-expanded')).toBe('false');
    expect(step2.getAttribute('aria-expanded')).toBe('true');
  });

  it('oculta acciones de archivo sin permiso *:delete y permite pausar plan con fallback ante suscripciones vigentes (TASK-1045)', () => {
    authMock.hasPermission.mockImplementation((perm: string) => perm !== 'subscriptions:delete' && perm !== 'customers:delete');
    const plansNoDelete = TestBed.createComponent(PlansComponent);
    plansNoDelete.detectChanges();
    expect(plansNoDelete.nativeElement.querySelector('[data-testid="archive-plan-btn-plan-1"]')).toBeNull();

    authMock.hasPermission.mockReturnValue(true);
    const plansFixture = TestBed.createComponent(PlansComponent);
    plansFixture.detectChanges();

    const archivePlanBtn = plansFixture.nativeElement.querySelector('[data-testid="archive-plan-btn-plan-1"]') as HTMLButtonElement;
    expect(archivePlanBtn).toBeTruthy();
    archivePlanBtn.click();
    plansFixture.detectChanges();

    expect(subscriptionMock.getPlanLifecycleImpact).toHaveBeenCalledWith('plan-1', 'DELETE');
    expect(plansFixture.componentInstance.lifecycleModalOpen()).toBe(true);

    const pauseInsteadBtn = plansFixture.nativeElement.querySelector('[data-testid="lifecycle-pause-instead-btn"]') as HTMLButtonElement;
    expect(pauseInsteadBtn).toBeTruthy();
    pauseInsteadBtn.click();
    plansFixture.detectChanges();
    expect(subscriptionMock.getPlanLifecycleImpact).toHaveBeenCalledWith('plan-1', 'DISABLE');

    const membersFixture = TestBed.createComponent(MembersComponent);
    membersFixture.detectChanges();
    const archiveMemberBtn = membersFixture.nativeElement.querySelector('[data-testid="archive-member-btn-cust-1"]') as HTMLButtonElement;
    expect(archiveMemberBtn).toBeTruthy();
    archiveMemberBtn.click();
    membersFixture.detectChanges();
    expect(customerMock.getCustomerLifecycleImpact).toHaveBeenCalledWith('cust-1', 'DELETE');
    membersFixture.componentInstance.confirmMemberLifecycle({ resolution: null });
    expect(customerMock.deleteCustomer).toHaveBeenCalledWith('cust-1', { resolution: null });
  });

  it('MembersComponent permite ingresar y editar dirección opcional en ficha de cliente (TASK-1065)', async () => {
    customerMock.createCustomer.mockReturnValue(
      of({
        id: 'cust-addr-1',
        tenantId: 't1',
        homeBranchId: 'b1',
        documentType: 'CI',
        documentNumber: '0066676',
        fullName: 'Carol Reis',
        address: 'Av. Cristo Redentor 450',
        status: 'ACTIVE',
      })
    );

    const fixture = TestBed.createComponent(MembersComponent);
    fixture.detectChanges();
    await fixture.whenStable();

    const newHost = fixture.nativeElement.querySelector('[data-testid="new-member-btn"]');
    ((newHost?.querySelector('button') ?? newHost) as HTMLButtonElement).click();
    fixture.detectChanges();
    await fixture.whenStable();

    const addressInput = fixture.nativeElement.querySelector('[data-testid="member-address-input"]') as HTMLInputElement;
    expect(addressInput).toBeTruthy();

    fixture.componentInstance.fullName.set('Carol Reis');
    fixture.componentInstance.documentNumber.set('0066676');
    addressInput.value = '  Av. Cristo Redentor 450  ';
    addressInput.dispatchEvent(new Event('input'));
    fixture.detectChanges();
    await fixture.whenStable();

    fixture.componentInstance.saveMember();
    expect(customerMock.createCustomer).toHaveBeenCalledWith(
      expect.objectContaining({
        fullName: 'Carol Reis',
        documentNumber: '0066676',
        address: 'Av. Cristo Redentor 450',
      })
    );

    fixture.componentInstance.openEditDrawer({
      id: 'cust-addr-2',
      tenantId: 't1',
      homeBranchId: 'b1',
      documentType: 'CI',
      documentNumber: '123456',
      fullName: 'Socio Con Dirección',
      address: 'Calle Libertad 88',
      status: 'ACTIVE',
    });
    fixture.detectChanges();
    await fixture.whenStable();

    const editAddressInput = fixture.nativeElement.querySelector('[data-testid="member-address-input"]') as HTMLInputElement;
    expect(editAddressInput).toBeTruthy();
    expect(fixture.componentInstance.address()).toBe('Calle Libertad 88');
    expect(editAddressInput.value).toBe('Calle Libertad 88');
  });

  it('MembersComponent enruta foto desde archivo y cámara por cropper WebP 1:1 antes de subir (TASK-1068)', async () => {
    const createdMember = {
      id: 'cust-photo-1',
      tenantId: 't1',
      homeBranchId: 'b1',
      documentType: 'CI' as const,
      documentNumber: '777888',
      fullName: 'Lucía Flores',
      status: 'ACTIVE' as const,
    };
    const updatedMember = { ...createdMember, photoUrl: '/api/v1/media/customers/cust-photo-1.webp' };
    customerMock.createCustomer.mockReturnValue(of(createdMember));
    customerMock.uploadPhoto = vi.fn().mockReturnValue(of(updatedMember));

    const fixture = TestBed.createComponent(MembersComponent);
    const component = fixture.componentInstance;
    fixture.detectChanges();
    await fixture.whenStable();

    // 1. En modo creación muestra botones "Subir archivo" y "Tomar foto"
    component.openCreateDrawer();
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('[data-testid="member-photo-input"]')).toBeTruthy();
    expect(fixture.nativeElement.querySelector('[data-testid="member-camera-btn"]')).toBeTruthy();

    // 2. Seleccionar archivo NO debe llamar a uploadPhoto directo, sino abrir el cropper WebP
    const rawFile = new File(['heavy-bytes'], 'selfie.png', { type: 'image/png' });
    component.onPhotoSelected({ target: { files: [rawFile], value: 'C:\\fakepath\\selfie.png' } } as unknown as Event);
    fixture.detectChanges();
    expect(customerMock.uploadPhoto).not.toHaveBeenCalled();
    expect(component.cropperSourceFile()).toBe(rawFile);
    expect(fixture.nativeElement.querySelector('[data-testid="image-cropper-modal"]')).toBeTruthy();

    // 3. Al confirmar recorte en modo creación, guarda Blob pendiente sin subir aún
    const croppedBlob = new Blob(['webp-bytes'], { type: 'image/webp' });
    component.onMemberPhotoCropped(croppedBlob);
    fixture.detectChanges();
    expect(component.cropperSourceFile()).toBeNull();
    expect(customerMock.uploadPhoto).not.toHaveBeenCalled();
    expect(component.pendingMemberPhotoBlob()).toBe(croppedBlob);

    // 4. Al guardar el nuevo socio, sube automáticamente el WebP recortado
    component.fullName.set('Lucía Flores');
    component.saveMember();
    expect(customerMock.createCustomer).toHaveBeenCalled();
    expect(customerMock.uploadPhoto).toHaveBeenCalledTimes(1);
    const [uploadedId, uploadedFile] = customerMock.uploadPhoto.mock.calls[0] as [string, File];
    expect(uploadedId).toBe('cust-photo-1');
    expect(uploadedFile).toBeInstanceOf(File);
    expect(uploadedFile.type).toBe('image/webp');
    expect(uploadedFile.name).toMatch(/\.webp$/);

    // 5. En modo edición, captura de cámara también pasa por el mismo cropper WebP y sube al confirmar
    customerMock.uploadPhoto.mockClear();
    const camFile = new File(['cam-frame'], 'captura.jpg', { type: 'image/jpeg' });
    component.openCameraModal();
    expect(component.isCameraModalOpen()).toBe(true);
    component.onCameraPhotoCaptured(camFile);
    expect(component.isCameraModalOpen()).toBe(false);
    expect(component.cropperSourceFile()).toBe(camFile);
    expect(customerMock.uploadPhoto).not.toHaveBeenCalled();

    component.onMemberPhotoCropped(new Blob(['cam-webp'], { type: 'image/webp' }));
    expect(customerMock.uploadPhoto).toHaveBeenCalledTimes(1);
    const [, camUploadedFile] = customerMock.uploadPhoto.mock.calls[0] as [string, File];
    expect(camUploadedFile.type).toBe('image/webp');
  });
});
