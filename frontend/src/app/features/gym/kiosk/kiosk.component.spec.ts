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
            syncPendingQueue: vi.fn().mockResolvedValue(0),
            checkIn: vi.fn(),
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
            loadParameters: vi.fn().mockReturnValue(
              of([{ key: 'gym.kiosk_auto_reset_seconds', effectiveValue: '5', defaultValue: '5' }])
            ),
          },
        },
        {
          provide: AccessAudioService,
          useValue: {
            playDecision: vi.fn(),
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
});
