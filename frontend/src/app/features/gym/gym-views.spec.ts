import { TestBed } from '@angular/core/testing';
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
    updateStatus: vi.fn(),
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
    replaceTriggers: vi.fn(),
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
    listLogs: vi.fn().mockReturnValue(of({ content: [], totalElements: 0, totalPages: 0, size: 25, number: 0 })),
    refreshPendingCount: vi.fn().mockResolvedValue(0),
    checkInWithOfflineFallback: vi.fn().mockResolvedValue({
      logId: 'log-1',
      decision: 'GRANTED',
      message: 'Bienvenido Mateo Morales',
      customerId: 'cust-1',
      customerName: 'Mateo Morales',
      planName: 'Plan Mensual Full',
      daysRemaining: 25,
      expiringSoon: false,
      checkedInAt: '2026-11-27T14:00:00Z',
    }),
  };

  const authMock = {
    enableKioskKeepAlive: vi.fn(),
    disableKioskKeepAlive: vi.fn(),
    logout: vi.fn(),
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
    await TestBed.configureTestingModule({
      imports: [MembersComponent, PlansComponent, ReceptionComponent, KioskComponent],
      providers: [
        provideRouter([]),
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
          provide: ConfigurationService,
          useValue: {
            loadParameters: vi.fn().mockReturnValue(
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
        branchScope: 'MULTI_BRANCH',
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
    comp.branchScope.set('MULTI_BRANCH');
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
        inventoryStrategy: 'NONE',
        salePrice: 220,
        categoryId: 'cat-srv',
      })
    );
    expect(comp.editableTriggers().some((t) => t.catalogItemId === 'dish-created-1')).toBe(true);

    comp.savePlan();
    expect(subscriptionMock.createPlan).toHaveBeenCalledWith(
      expect.objectContaining({
        branchScope: 'MULTI_BRANCH',
        allowedBranchIds: ['b1', 'b2'],
        allowedDaysMask: 'MON,WED,FRI',
        allowedTimeFrom: '06:00',
        allowedTimeTo: '22:00',
        maxCheckinsPerDay: 2,
      })
    );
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
    expect(resBox.textContent).toContain('GRANTED');
    expect(resBox.textContent).toContain('Mateo Morales');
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
    vi.spyOn(configService, 'loadParameters').mockReturnValue(
      of([
        { key: 'gym.kiosk_auto_reset_seconds', defaultValue: '5', effectiveValue: '4' },
        { key: 'gym.access_audio_mode', defaultValue: 'BEEP_AND_SPEECH', effectiveValue: 'BEEP_AND_SPEECH' },
        { key: 'gym.access_speech_granted_template', defaultValue: 'Bienvenido {nombre}', effectiveValue: 'Hola {nombre}' },
      ]) as unknown as ReturnType<ConfigurationService['loadParameters']>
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
    vi.spyOn(configService, 'loadParameters').mockReturnValue(
      of([
        { key: 'gym.access_audio_mode', defaultValue: 'BEEP_AND_SPEECH', effectiveValue: 'SPEECH_ONLY' },
        { key: 'gym.access_reception_audio_enabled', defaultValue: 'false', effectiveValue: 'true' },
      ]) as unknown as ReturnType<ConfigurationService['loadParameters']>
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
    vi.spyOn(configService, 'loadParameters').mockReturnValue(
      of([
        { key: 'gym.kiosk_input_strategy', defaultValue: 'STANDARD_FOCUS', effectiveValue: 'LOCAL_BRIDGE_WS' },
        { key: 'gym.kiosk_bridge_ws_url', defaultValue: 'ws://127.0.0.1:18765/ws', effectiveValue: 'ws://127.0.0.1:18765/ws' },
      ]) as unknown as ReturnType<ConfigurationService['loadParameters']>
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
});
