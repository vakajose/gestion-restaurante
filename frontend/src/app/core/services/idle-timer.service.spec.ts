import { TestBed } from '@angular/core/testing';
import { BehaviorSubject, of } from 'rxjs';
import {
  IdleTimerService,
  WARNING_COUNTDOWN_SECONDS,
} from './idle-timer.service';
import { AuthService } from './auth.service';
import { ConfigurationService } from './configuration.service';

describe('IdleTimerService', () => {
  let service: IdleTimerService;
  let timeoutSubject: BehaviorSubject<number | null>;
  let configServiceSpy: {
    sessionInactivityTimeout$: ReturnType<BehaviorSubject<number | null>['asObservable']>;
    loadSessionInactivityTimeout: ReturnType<typeof vi.fn>;
  };
  let authServiceSpy: {
    isAuthenticated: ReturnType<typeof vi.fn>;
    logout: ReturnType<typeof vi.fn>;
    currentUser: ReturnType<typeof vi.fn>;
  };

  beforeEach(() => {
    vi.useFakeTimers();

    timeoutSubject = new BehaviorSubject<number | null>(null);
    configServiceSpy = {
      sessionInactivityTimeout$: timeoutSubject.asObservable(),
      loadSessionInactivityTimeout: vi.fn().mockReturnValue(of(null)),
    };

    authServiceSpy = {
      isAuthenticated: vi.fn().mockReturnValue(true),
      logout: vi.fn(),
      currentUser: vi.fn().mockReturnValue({
        id: 'user-1',
        username: 'admin',
        tenantId: 'tenant-1',
        role: 'ADMIN_TENANT',
      }),
    };

    TestBed.configureTestingModule({
      providers: [
        IdleTimerService,
        { provide: AuthService, useValue: authServiceSpy },
        { provide: ConfigurationService, useValue: configServiceSpy },
      ],
    });

    service = TestBed.inject(IdleTimerService);
  });

  afterEach(() => {
    service.stopWatching();
    vi.useRealTimers();
  });

  it('debe inicializarse con el modal de advertencia cerrado y timeout de 30 minutos', () => {
    expect(service.isWarningModalOpen()).toBe(false);
    expect(service.timeoutMinutes()).toBe(30);
    expect(service.remainingSeconds()).toBe(WARNING_COUNTDOWN_SECONDS);
  });

  it('debe abrir el modal de advertencia al cumplirse el tiempo previo y descontar cada segundo', () => {
    service.setTimeoutMinutes(3); // 180s total -> advertencia a los 60s
    service.startWatching();

    vi.advanceTimersByTime(60 * 1000);
    expect(service.isWarningModalOpen()).toBe(true);
    expect(service.remainingSeconds()).toBe(120);

    vi.advanceTimersByTime(10 * 1000);
    expect(service.remainingSeconds()).toBe(110);
  });

  it('debe cerrar el modal y reiniciar la cuenta regresiva al llamar a continueWorking()', () => {
    service.triggerWarning();
    expect(service.isWarningModalOpen()).toBe(true);

    vi.advanceTimersByTime(15 * 1000);
    expect(service.remainingSeconds()).toBe(105);

    service.continueWorking();
    expect(service.isWarningModalOpen()).toBe(false);
    expect(service.remainingSeconds()).toBe(120);
  });

  it('debe cerrar la sesión automáticamente cuando la cuenta regresiva llega a 0 segundos', () => {
    service.triggerWarning();
    expect(service.isWarningModalOpen()).toBe(true);

    vi.advanceTimersByTime(120 * 1000);

    expect(service.isWarningModalOpen()).toBe(false);
    expect(authServiceSpy.logout).toHaveBeenCalledWith(true);
  });

  it('debe sincronizar timeout dinámico desde ConfigurationService al iniciar vigilancia (startWatching)', () => {
    configServiceSpy.loadSessionInactivityTimeout.mockReturnValue(of(10));

    service.startWatching();

    expect(configServiceSpy.loadSessionInactivityTimeout).toHaveBeenCalledWith('tenant-1');
    expect(service.timeoutMinutes()).toBe(10);

    // 10 min total - 2 min warning = 8 min hasta abrir advertencia
    vi.advanceTimersByTime(8 * 60 * 1000);
    expect(service.isWarningModalOpen()).toBe(true);
  });

  it('debe actualizar timeout automáticamente en caliente cuando cambia el parámetro en Configuración', () => {
    service.startWatching();

    // Emisión reactiva simulando PATCH /api/v1/parameters/security.session_inactivity_timeout_minutes
    timeoutSubject.next(5);

    expect(service.timeoutMinutes()).toBe(5);

    // 5 min - 2 min warning = 3 min (180s) para disparar advertencia
    vi.advanceTimersByTime(180 * 1000);
    expect(service.isWarningModalOpen()).toBe(true);
  });
});
