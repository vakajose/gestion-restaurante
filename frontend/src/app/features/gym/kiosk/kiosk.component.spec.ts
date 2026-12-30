import { TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';
import { of } from 'rxjs';
import { vi } from 'vitest';
import { KioskComponent } from './kiosk.component';
import { AuthService } from '../../../core/services/auth.service';
import { BranchContextService } from '../../../core/services/branch-context.service';
import { VerticalProfileService } from '../../../core/services/vertical-profile.service';
import { AccessControlService } from '../../../core/services/access-control.service';
import { CustomerService } from '../../../core/services/customer.service';
import { ConfigurationService } from '../../../core/services/configuration.service';
import { AccessAudioService } from '../../../core/services/access-audio.service';

describe('KioskComponent UX & Preferences (TASK-1052)', () => {
  const storageKey = 'tecton_kiosk_ui_prefs_v1';

  const setupTestBed = async () => {
    await TestBed.configureTestingModule({
      imports: [KioskComponent],
      providers: [
        {
          provide: AuthService,
          useValue: {
            enableKioskKeepAlive: vi.fn(),
            disableKioskKeepAlive: vi.fn(),
            logout: vi.fn(),
          },
        },
        {
          provide: BranchContextService,
          useValue: {
            activeBranchId: signal<string>('b1'),
            activeBranch: signal({ id: 'b1', name: 'Sede Central' }),
          },
        },
        {
          provide: VerticalProfileService,
          useValue: {
            verticalProfile: signal({ businessName: 'PowerFit Gym', commercialName: 'PowerFit' }),
          },
        },
        {
          provide: AccessControlService,
          useValue: {
            pendingSyncCount: signal<number>(0),
            offlineSnapshotSize: signal<number>(10),
            refreshPendingCount: vi.fn().mockResolvedValue(undefined),
            syncPendingAttendance: vi.fn().mockResolvedValue(0),
            checkInWithOfflineFallback: vi.fn().mockResolvedValue({
              decision: 'GRANTED',
              message: 'Acceso concedido',
              customerName: 'Mateo Morales',
              planName: 'Plan Full',
              daysRemaining: 12,
              expiringSoon: false,
              checkedInAt: '2026-12-17T15:50:00Z',
            }),
          },
        },
        {
          provide: CustomerService,
          useValue: {
            loadDirectory: vi.fn().mockReturnValue(of([])),
          },
        },
        {
          provide: ConfigurationService,
          useValue: {
            loadRuntimeParameters: vi.fn().mockReturnValue(
              of([{ key: 'gym.kiosk_auto_reset_seconds', effectiveValue: '5', defaultValue: '5' }])
            ),
          },
        },
        {
          provide: AccessAudioService,
          useValue: {
            announce: vi.fn(),
          },
        },
      ],
    }).compileComponents();
  };

  beforeEach(async () => {
    localStorage.removeItem(storageKey);
    await setupTestBed();
  });

  afterEach(() => {
    localStorage.removeItem(storageKey);
  });

  it('oculta y restaura tarjeta QR/Cámara deteniendo la cámara y protege la última tarjeta visible', () => {
    const fixture = TestBed.createComponent(KioskComponent);
    const component = fixture.componentInstance;
    fixture.detectChanges();

    const stopCamSpy = vi.spyOn(component, 'stopCamera');

    expect(fixture.nativeElement.querySelector('[data-testid="kiosk-qr-panel"]')).toBeTruthy();
    expect(fixture.nativeElement.querySelector('[data-testid="kiosk-ci-panel"]')).toBeTruthy();

    const hideQrBtn = fixture.nativeElement.querySelector('[data-testid="kiosk-hide-qr-btn"]') as HTMLButtonElement;
    expect(hideQrBtn).toBeTruthy();
    hideQrBtn.click();
    fixture.detectChanges();

    expect(stopCamSpy).toHaveBeenCalled();
    expect(fixture.nativeElement.querySelector('[data-testid="kiosk-qr-panel"]')).toBeNull();
    expect(fixture.nativeElement.querySelector('[data-testid="kiosk-ci-panel"]')).toBeTruthy();

    // No debe permitir ocultar la última tarjeta activa (CI)
    const hideCiBtn = fixture.nativeElement.querySelector('[data-testid="kiosk-hide-ci-btn"]') as HTMLButtonElement;
    expect(hideCiBtn.disabled).toBe(true);
    hideCiBtn.click();
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('[data-testid="kiosk-ci-panel"]')).toBeTruthy();

    // Restaurar tarjeta QR desde barra inferior
    const toggleQrBtn = fixture.nativeElement.querySelector('[data-testid="kiosk-toggle-qr-btn"]') as HTMLButtonElement;
    expect(toggleQrBtn).toBeTruthy();
    toggleQrBtn.click();
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('[data-testid="kiosk-qr-panel"]')).toBeTruthy();
    expect(hideCiBtn.disabled).toBe(false);
  });

  it('oculta y restaura la tarjeta de CI dejando visible y centrada la tarjeta QR', () => {
    const fixture = TestBed.createComponent(KioskComponent);
    fixture.detectChanges();

    const hideCiBtn = fixture.nativeElement.querySelector('[data-testid="kiosk-hide-ci-btn"]') as HTMLButtonElement;
    hideCiBtn.click();
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('[data-testid="kiosk-ci-panel"]')).toBeNull();
    expect(fixture.nativeElement.querySelector('[data-testid="kiosk-qr-panel"]')).toBeTruthy();

    const hideQrBtn = fixture.nativeElement.querySelector('[data-testid="kiosk-hide-qr-btn"]') as HTMLButtonElement;
    expect(hideQrBtn.disabled).toBe(true);

    const toggleCiBtn = fixture.nativeElement.querySelector('[data-testid="kiosk-toggle-ci-btn"]') as HTMLButtonElement;
    toggleCiBtn.click();
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('[data-testid="kiosk-ci-panel"]')).toBeTruthy();
  });

  it('ajusta el zoom +/- de forma sutil y persiste preferencias de tarjetas y zoom en localStorage', () => {
    const fixture = TestBed.createComponent(KioskComponent);
    fixture.detectChanges();

    const zoomStage = fixture.nativeElement.querySelector('[data-testid="kiosk-zoom-stage"]') as HTMLElement;
    const zoomInBtn = fixture.nativeElement.querySelector('[data-testid="kiosk-zoom-in-btn"]') as HTMLButtonElement;
    const zoomOutBtn = fixture.nativeElement.querySelector('[data-testid="kiosk-zoom-out-btn"]') as HTMLButtonElement;
    const zoomResetBtn = fixture.nativeElement.querySelector('[data-testid="kiosk-zoom-reset-btn"]') as HTMLButtonElement;
    const hideQrBtn = fixture.nativeElement.querySelector('[data-testid="kiosk-hide-qr-btn"]') as HTMLButtonElement;

    expect(zoomStage.getAttribute('data-zoom')).toBe('100');
    zoomInBtn.click();
    zoomInBtn.click();
    hideQrBtn.click();
    fixture.detectChanges();

    expect(zoomStage.getAttribute('data-zoom')).toBe('120');
    expect(zoomResetBtn.textContent).toContain('120%');

    const saved = JSON.parse(localStorage.getItem(storageKey) || '{}');
    expect(saved).toEqual({
      showQrPanel: false,
      showCiPanel: true,
      zoomPercent: 120,
    });

    // Nueva instancia debe restaurar ambas preferencias locales
    const fixture2 = TestBed.createComponent(KioskComponent);
    fixture2.detectChanges();

    expect(fixture2.nativeElement.querySelector('[data-testid="kiosk-qr-panel"]')).toBeNull();
    expect(fixture2.nativeElement.querySelector('[data-testid="kiosk-ci-panel"]')).toBeTruthy();
    const zoomStage2 = fixture2.nativeElement.querySelector('[data-testid="kiosk-zoom-stage"]') as HTMLElement;
    expect(zoomStage2.getAttribute('data-zoom')).toBe('120');

    const zoomResetBtn2 = fixture2.nativeElement.querySelector('[data-testid="kiosk-zoom-reset-btn"]') as HTMLButtonElement;
    zoomResetBtn2.click();
    fixture2.detectChanges();
    expect(zoomStage2.getAttribute('data-zoom')).toBe('100');

    zoomOutBtn.click();
    fixture.detectChanges();
    expect(zoomStage.getAttribute('data-zoom')).toBe('110');
  });

  it('vuelve al teclado inmediatamente al presionar Enter desde agente o teclado sin esperar countdown', async () => {
    const fixture = TestBed.createComponent(KioskComponent);
    const component = fixture.componentInstance;
    fixture.detectChanges();

    // 1. KEY_ENTER previo en estado idle no debe limpiar dígitos ni enviar vacío
    await component.handleExternalInputEvent({
      credentialType: 'CI',
      credentialValue: '8',
      source: 'LOCAL_BRIDGE_WS',
      action: 'KEY_DIGIT',
    });
    await component.handleExternalInputEvent({
      credentialType: 'CI',
      credentialValue: '',
      source: 'LOCAL_BRIDGE_WS',
      action: 'KEY_ENTER',
    });
    expect(component.ciInput()).toBe('8');
    expect(component.activeResult()).toBeNull();

    // 2. Validar check-in -> muestra resultado con countdown
    await component.handleExternalInputEvent({
      credentialType: 'CI',
      credentialValue: '8392012',
      source: 'LOCAL_BRIDGE_WS',
      action: 'SUBMIT',
    });
    fixture.detectChanges();
    expect(component.activeResult()).toBeTruthy();
    expect(fixture.nativeElement.querySelector('[data-testid="kiosk-result-card"]')).toBeTruthy();

    // 3. Enter desde agente regresa al teclado inmediatamente
    await component.handleExternalInputEvent({
      credentialType: 'CI',
      credentialValue: '',
      source: 'LOCAL_BRIDGE_WS',
      action: 'KEY_ENTER',
    });
    fixture.detectChanges();
    expect(component.activeResult()).toBeNull();
    expect(fixture.nativeElement.querySelector('[data-testid="kiosk-result-card"]')).toBeNull();

    // 4. Nuevo check-in y Enter físico del navegador también regresa inmediatamente
    await component.handleExternalInputEvent({
      credentialType: 'CI',
      credentialValue: '8392012',
      source: 'LOCAL_BRIDGE_WS',
      action: 'SUBMIT',
    });
    fixture.detectChanges();
    expect(component.activeResult()).toBeTruthy();

    window.dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter', bubbles: true, cancelable: true }));
    fixture.detectChanges();
    expect(component.activeResult()).toBeNull();

    // 5. Si empieza a digitar el siguiente socio durante resultado activo, vuelve y captura dígito
    await component.handleExternalInputEvent({
      credentialType: 'CI',
      credentialValue: '8392012',
      source: 'LOCAL_BRIDGE_WS',
      action: 'SUBMIT',
    });
    fixture.detectChanges();
    expect(component.activeResult()).toBeTruthy();

    await component.handleExternalInputEvent({
      credentialType: 'CI',
      credentialValue: '5',
      source: 'LOCAL_BRIDGE_WS',
      action: 'KEY_DIGIT',
    });
    fixture.detectChanges();
    expect(component.activeResult()).toBeNull();
    expect(component.ciInput()).toBe('5');
  });

  it('muestra hasta 2 planes vigentes ordenados ascendentemente con fecha dd/MM/yyyy y saldo restante (TASK-1067)', async () => {
    const accessService = TestBed.inject(AccessControlService) as unknown as {
      checkInWithOfflineFallback: ReturnType<typeof vi.fn>;
    };
    accessService.checkInWithOfflineFallback.mockResolvedValueOnce({
      decision: 'GRANTED',
      message: 'Bienvenido — acceso concedido',
      customerName: 'Ana Pérez',
      planName: 'Plan A Mensual',
      daysRemaining: 6,
      expiringSoon: true,
      checkedInAt: '2026-12-22T15:50:00Z',
      activePlans: [
        {
          subscriptionId: 's1',
          planName: 'Plan A Mensual',
          endDate: '2026-12-28',
          daysRemaining: 6,
          remainingSessions: null,
          expired: false,
        },
        {
          subscriptionId: 's2',
          planName: 'Plan B Sesiones',
          endDate: '2027-01-15',
          daysRemaining: 25,
          remainingSessions: 8,
          expired: false,
        },
      ],
    });

    const fixture = TestBed.createComponent(KioskComponent);
    const component = fixture.componentInstance;
    fixture.detectChanges();

    await component.handleExternalInputEvent({
      credentialType: 'CI',
      credentialValue: '123456',
      source: 'LOCAL_BRIDGE_WS',
      action: 'SUBMIT',
    });
    fixture.detectChanges();

    const rows = fixture.nativeElement.querySelectorAll('[data-testid="kiosk-plan-expiry-row"]');
    expect(rows.length).toBe(2);
    expect(rows[0].textContent).toContain('Plan A Mensual');
    expect(rows[0].textContent).toContain('Vence el 28/12/2026');
    expect(rows[0].textContent).toContain('6 días');
    expect(rows[1].textContent).toContain('Plan B Sesiones');
    expect(rows[1].textContent).toContain('Vence el 15/01/2027');
    expect(rows[1].textContent).toContain('8 sesiones');
  });

  it('muestra la fecha en que venció el plan y 0 días cuando el acceso es DENIED (TASK-1067)', async () => {
    const accessService = TestBed.inject(AccessControlService) as unknown as {
      checkInWithOfflineFallback: ReturnType<typeof vi.fn>;
    };
    accessService.checkInWithOfflineFallback.mockResolvedValueOnce({
      decision: 'DENIED',
      denialReason: 'SUBSCRIPTION_EXPIRED',
      message: 'Membresía vencida',
      customerName: 'Carlos Ruiz',
      planName: null,
      daysRemaining: 0,
      expiringSoon: false,
      checkedInAt: '2026-12-22T15:50:00Z',
      activePlans: [
        {
          subscriptionId: 's-exp',
          planName: 'Plan Full Vencido',
          endDate: '2026-12-10',
          daysRemaining: 0,
          remainingSessions: null,
          expired: true,
        },
      ],
    });

    const fixture = TestBed.createComponent(KioskComponent);
    const component = fixture.componentInstance;
    fixture.detectChanges();

    await component.handleExternalInputEvent({
      credentialType: 'CI',
      credentialValue: '654321',
      source: 'LOCAL_BRIDGE_WS',
      action: 'SUBMIT',
    });
    fixture.detectChanges();

    const rows = fixture.nativeElement.querySelectorAll('[data-testid="kiosk-plan-expiry-row"]');
    expect(rows.length).toBe(1);
    expect(rows[0].textContent).toContain('Plan Full Vencido');
    expect(rows[0].textContent).toContain('Venció el 10/12/2026');
    expect(rows[0].textContent).toContain('0 días');
  });
});
